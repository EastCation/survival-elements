package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.Survival_elements;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.player.Player;

import java.util.Objects;

public final class ClimateSystem {
    private static final int UPDATE_INTERVAL = 20;
    private static final int DAMAGE_INTERVAL = UPDATE_INTERVAL * 2;
    private static final ResourceKey<DamageType> HEATSTROKE = ResourceKey.create(Registries.DAMAGE_TYPE,
            Identifier.fromNamespaceAndPath(Survival_elements.MOD_ID, "heatstroke"));

    private ClimateSystem() {
    }

    public static void init() {
        NetworkManager.registerS2C(ClimateSync.TYPE, ClimateSync.CODEC, (payload, context) ->
                context.queue(() -> {
                    if (context.getPlayer() instanceof PlayerClimate climate) {
                        climate.survivalElements$setClimate(payload.state());
                    }
                }));
        TickEvent.PLAYER_POST.register(ClimateSystem::tickPlayer);
        PlayerEvent.PLAYER_CLONE.register((previous, replacement, survived) -> {
            ClimateState state = survived ? currentState(previous) : ClimateState.DEFAULT;
            ((PlayerClimate) replacement).survivalElements$setClimate(state);
        });
    }

    private static void tickPlayer(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.connection == null || !player.isAlive()
                || player.isCreative() || player.isSpectator() || player.tickCount % UPDATE_INTERVAL != 0) {
            return;
        }

        ServerLevel level = serverPlayer.level();
        ClimateState state = currentState(player).step(ClimateEnvironment.sample(serverPlayer, level),
                ArmorProtection.wornBy(player));
        ((PlayerClimate) player).survivalElements$setClimate(state);

        if (NetworkManager.canPlayerReceive(serverPlayer, ClimateSync.TYPE)) {
            NetworkManager.sendToPlayer(serverPlayer, new ClimateSync(state));
        }
        if (player.tickCount % DAMAGE_INTERVAL == 0) {
            if (state.isFreezing()) {
                serverPlayer.hurtServer(level, level.damageSources().freeze(), 1.0f);
            } else if (state.hasHeatstroke()) {
                DamageSource source = new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE)
                        .getOrThrow(HEATSTROKE));
                serverPlayer.hurtServer(level, source, 1.0f);
            }
        }
    }

    private static ClimateState currentState(Player player) {
        return Objects.requireNonNullElse(((PlayerClimate) player).survivalElements$getClimate(), ClimateState.DEFAULT);
    }

    /**
     * Raises body temperature towards normal, never above it. Used by the
     * Falling Trees module when a tree is felled in a cold biome: the effort of
     * the collapse and the fresh wood warm the player a little.
     */
    public static void warm(ServerPlayer player, float degrees) {
        if (!Float.isFinite(degrees) || degrees <= 0.0f) {
            return;
        }
        ClimateState state = currentState(player);
        if (state.temperature() >= ClimateState.NORMAL_TEMPERATURE) {
            return;
        }
        ClimateState next = new ClimateState(
                Math.min(ClimateState.NORMAL_TEMPERATURE, state.temperature() + degrees), state.humidity());
        ((PlayerClimate) player).survivalElements$setClimate(next);
        if (player.connection != null && NetworkManager.canPlayerReceive(player, ClimateSync.TYPE)) {
            NetworkManager.sendToPlayer(player, new ClimateSync(next));
        }
    }

    public record ClimateSync(ClimateState state) implements CustomPacketPayload {
        private static final Type<ClimateSync> TYPE = new Type<>(
                Identifier.fromNamespaceAndPath(Survival_elements.MOD_ID, "climate_sync"));
        private static final StreamCodec<RegistryFriendlyByteBuf, ClimateSync> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, payload -> payload.state().temperature(),
                ByteBufCodecs.FLOAT, payload -> payload.state().humidity(),
                (temperature, humidity) -> new ClimateSync(new ClimateState(temperature, humidity))
        );

        @Override
        public Type<ClimateSync> type() {
            return TYPE;
        }
    }
}
