package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.client.ClientToastHook;
import cn.moerain.survival_elements.config.MechanicsConfig;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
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
    public static final int DRINK_HOLD_TICKS = 45 * 20;
    public static final float DRINK_DELTA = 5.0f;
    public static final float WARM_DRINK_FLOOR = 34.0f;
    public static final float WARM_DRINK_CAP = 37.0f;
    public static final float COOL_DRINK_FLOOR = 35.0f;
    public static final float COOL_DRINK_CAP = 38.0f;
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
        NetworkManager.registerS2C(ClimateNotice.TYPE, ClimateNotice.CODEC, (payload, context) ->
                context.queue(() -> ClientToastHook.show(payload)));
        TickEvent.PLAYER_POST.register(ClimateSystem::tickPlayer);
        PlayerEvent.PLAYER_CLONE.register((previous, replacement, survived) -> {
            ClimateState state = survived ? currentState(previous) : ClimateState.DEFAULT;
            ((PlayerClimate) replacement).survivalElements$setClimate(state);
        });
        PlayerEvent.PLAYER_QUIT.register(player -> IceCellar.forget(player.getUUID()));
    }

    private static void tickPlayer(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.connection == null || !player.isAlive()
                || player.isCreative() || player.isSpectator() || player.tickCount % UPDATE_INTERVAL != 0) {
            return;
        }

        ServerLevel level = serverPlayer.level();
        IceCellar.Scan cellar = MechanicsConfig.iceCellar() ? IceCellar.scan(serverPlayer, level) : null;
        boolean registeredCellar = MechanicsConfig.iceCellar() && StructureRegistry.inside(level,
                BlockPos.containing(serverPlayer.getEyePosition()), StructureKind.ICE_CELLAR) != null;
        ClimateState state = currentState(player);
        if (MechanicsConfig.temperature()) {
            state = state.step(
                    ClimateEnvironment.sample(serverPlayer, level, registeredCellar || (cellar != null && cellar.valid())),
                    ArmorProtection.wornBy(player), UPDATE_INTERVAL);
            setAndSync(serverPlayer, state);
        }

        if (cellar != null) {
            IceCellar.maintain(serverPlayer, level, cellar);
        }
        if (MechanicsConfig.temperature() && player.tickCount % DAMAGE_INTERVAL == 0) {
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
        if (!MechanicsConfig.temperature() || !Float.isFinite(degrees) || degrees <= 0.0f) {
            return;
        }
        ClimateState state = currentState(player);
        if (state.hasHold() || state.temperature() >= ClimateState.NORMAL_TEMPERATURE) {
            return;
        }
        ClimateState next = new ClimateState(
                Math.min(ClimateState.NORMAL_TEMPERATURE, state.temperature() + degrees), state.humidity());
        setAndSync(player, next);
    }

    /**
     * Drinks hot or cold water. Hot water warms a cold body up to a comfortable
     * fixed temperature; cold water cools an overheated body down to one. The
     * temperature stays fixed for the configured duration and then the normal
     * environment simulation resumes.
     */
    public static void drink(ServerPlayer player, boolean warm) {
        if (!MechanicsConfig.temperature()) {
            return;
        }
        ClimateState state = currentState(player);
        float target;
        if (warm) {
            if (state.temperature() > WARM_DRINK_CAP) {
                return;
            }
            target = Math.clamp(state.temperature() + DRINK_DELTA, WARM_DRINK_FLOOR, WARM_DRINK_CAP);
        } else {
            if (state.temperature() < COOL_DRINK_FLOOR) {
                return;
            }
            target = Math.clamp(state.temperature() - DRINK_DELTA, COOL_DRINK_FLOOR, COOL_DRINK_CAP);
        }
        setAndSync(player, state.withHold(target, DRINK_HOLD_TICKS, warm));
    }

    public static void toast(ServerPlayer player, Component title, Component message) {
        if (player.connection != null && NetworkManager.canPlayerReceive(player, ClimateNotice.TYPE)) {
            NetworkManager.sendToPlayer(player, new ClimateNotice(title, message));
        }
    }

    private static void setAndSync(ServerPlayer player, ClimateState state) {
        ((PlayerClimate) player).survivalElements$setClimate(state);
        if (player.connection != null && NetworkManager.canPlayerReceive(player, ClimateSync.TYPE)) {
            NetworkManager.sendToPlayer(player, new ClimateSync(state));
        }
    }

    public record ClimateSync(ClimateState state) implements CustomPacketPayload {
        private static final Type<ClimateSync> TYPE = new Type<>(
                Identifier.fromNamespaceAndPath(Survival_elements.MOD_ID, "climate_sync"));
        private static final StreamCodec<RegistryFriendlyByteBuf, ClimateSync> CODEC = StreamCodec.composite(
                ByteBufCodecs.FLOAT, payload -> payload.state().temperature(),
                ByteBufCodecs.FLOAT, payload -> payload.state().humidity(),
                ByteBufCodecs.FLOAT, payload -> payload.state().holdTemperature(),
                ByteBufCodecs.INT, payload -> payload.state().holdTicks(),
                ByteBufCodecs.BOOL, payload -> payload.state().warmHold(),
                (temperature, humidity, holdTemperature, holdTicks, warmHold) -> new ClimateSync(
                        new ClimateState(temperature, humidity, holdTemperature, holdTicks, warmHold))
        );

        @Override
        public Type<ClimateSync> type() {
            return TYPE;
        }
    }
}
