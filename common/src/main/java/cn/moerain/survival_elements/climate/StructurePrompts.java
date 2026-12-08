package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.config.MechanicsConfig;
import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Detects candidate rooms around players, asks whether to register them once,
 * and applies the confirmation/decline to {@link StructureRegistry}.
 */
public final class StructurePrompts {
    private static final int EXPIRY_TICKS = 20 * 60;
    private static final Map<UUID, Pending> PENDING = new HashMap<>();

    private record Pending(String key, StructureKind kind, BlockPos min, BlockPos max, long expires) {
    }

    private StructurePrompts() {
    }

    public static void init() {
        NetworkManager.registerS2C(StructurePrompt.TYPE, StructurePrompt.CODEC,
                (payload, context) -> context.queue(() -> StructurePromptHook.show(payload)));
        NetworkManager.registerS2C(StructureDraft.TYPE, StructureDraft.CODEC,
                (payload, context) -> context.queue(StructureDraftHook::show));
        NetworkManager.registerC2S(StructureResponse.TYPE, StructureResponse.CODEC,
                (payload, context) -> context.queue(() -> {
                    if (context.getPlayer() instanceof ServerPlayer player) {
                        respond(player, payload);
                    }
                }));
        TickEvent.PLAYER_POST.register(StructurePrompts::tick);
        // Singleplayer reuses this JVM for every world. Drop unanswered prompts
        // when a world closes, otherwise a pending key from one save would block
        // prompts in the next world until its game time caught up.
        LifecycleEvent.SERVER_STOPPING.register(server -> PENDING.clear());
    }

    private static void tick(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.connection == null
                || !player.isAlive() || player.isSpectator() || player.tickCount % 20 != 0) {
            return;
        }

        ServerLevel level = serverPlayer.level();
        long now = level.getGameTime();
        UUID id = player.getUUID();
        Pending pending = PENDING.get(id);
        if (pending != null) {
            if (now < pending.expires()) {
                return;
            }
            PENDING.remove(id);
        }
        StructureRegistry.ensureLoaded(level.getServer());

        Greenhouse.Scan greenhouse = MechanicsConfig.greenhouse() ? Greenhouse.scan(serverPlayer, level) : null;
        if (greenhouse != null) {
            // A room already registered under the other climate type keeps that
            // type; do not offer to register it twice.
            if (StructureRegistry.inside(level, greenhouse.min(), StructureKind.ICE_CELLAR) == null) {
                prompt(serverPlayer, StructureKind.GREENHOUSE, greenhouse.min(), greenhouse.max(), now);
            }
            return;
        }

        IceCellar.Scan cellar = MechanicsConfig.iceCellar() ? IceCellar.scan(serverPlayer, level) : null;
        if (cellar != null && StructureRegistry.inside(level, cellar.min(), StructureKind.GREENHOUSE) == null) {
            prompt(serverPlayer, StructureKind.ICE_CELLAR, cellar.min(), cellar.max(), now);
        }
    }

    private static void prompt(ServerPlayer player, StructureKind kind, BlockPos min, BlockPos max, long now) {
        ServerLevel level = player.level();
        StructureRegistry.ensureLoaded(level.getServer());
        var dimension = level.dimension().identifier();
        String key = StructureRegistry.key(kind, dimension, min);
        if (StructureRegistry.isRegistered(kind, dimension, min)
                || StructureRegistry.declined(player.getUUID(), key)
                || StructureRegistry.ownerCount(player.getUUID(), kind) >= StructureRegistry.LIMIT
                || !NetworkManager.canPlayerReceive(player, StructurePrompt.TYPE)) {
            return;
        }
        PENDING.put(player.getUUID(), new Pending(key, kind, min, max, now + EXPIRY_TICKS));
        NetworkManager.sendToPlayer(player, new StructurePrompt(key, kind.ordinal()));
    }

    private static void respond(ServerPlayer player, StructureResponse response) {
        Pending pending = PENDING.get(player.getUUID());
        if (pending == null || !pending.key().equals(response.key())) {
            return;
        }
        PENDING.remove(player.getUUID());
        if (!response.accept()) {
            StructureRegistry.decline(player.getUUID(), pending.key());
            return;
        }
        if (!StructureRegistry.register(player.getUUID(), player.level().dimension().identifier(),
                pending.kind(), pending.min(), pending.max())) {
            ClimateSystem.toast(player,
                    Component.translatable("toast.survival_elements.structure.title"),
                    Component.translatable("toast.survival_elements.structure.limit", StructureRegistry.LIMIT));
            return;
        }
        String prefix = pending.kind() == StructureKind.GREENHOUSE
                ? "toast.survival_elements.greenhouse" : "toast.survival_elements.ice_cellar";
        ClimateSystem.toast(player,
                Component.translatable(prefix + ".title"),
                Component.translatable(prefix + ".registered"));
        Survival_elements.LOGGER.debug("Registered {} at {} for {}",
                pending.kind().id(), pending.min(), player.getName().getString());
    }
}
