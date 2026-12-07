package cn.moerain.survival_elements.sanity;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.addon.AddonRegistry;
import cn.moerain.survival_elements.config.MechanicsConfig;
import cn.moerain.survival_elements.luck.LuckSystem;
import dev.architectury.event.events.common.EntityEvent;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.networking.NetworkManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;

public final class SanitySystem {
    private static final int TICKS_PER_SECOND = 20;
    private static final int DARK_GRACE_SECONDS = 15;
    private static final int ISOLATION_GRACE_SECONDS = 180;

    private SanitySystem() {
    }

    public static void init() {
        NetworkManager.registerS2C(SanitySync.TYPE, SanitySync.CODEC, (payload, context) -> context.queue(() -> {
            if (context.getPlayer() instanceof PlayerSanity player) {
                player.survivalElements$sanity().receive(payload.value());
            }
        }));
        TickEvent.PLAYER_POST.register(SanitySystem::tickPlayer);
        PlayerEvent.PLAYER_CLONE.register((previous, replacement, survived) ->
                state(replacement).setValue(survived ? state(previous).value() : SanityState.DEFAULT));
        EntityEvent.LIVING_DAMAGE_POST.register((entity, source, original, applied, blocked) -> {
            if (entity instanceof ServerPlayer player && isSurvivalPlayer(player) && applied > 0.0f) {
                addSanity(player, -Math.clamp(applied * 0.16f, 0.25f, 1.25f));
            }
        });
    }

    public static SanityState state(Player player) {
        return ((PlayerSanity) player).survivalElements$sanity();
    }

    public static float addSanity(ServerPlayer player, float change) {
        if (!MechanicsConfig.sanity()) {
            return state(player).value();
        }
        if (!Float.isFinite(change)) {
            throw new IllegalArgumentException("Sanity change must be finite");
        }
        SanityState state = state(player);
        state.setValue(state.value() + Math.clamp(change, -SanityState.MAX, SanityState.MAX));
        return state.value();
    }

    public static void sync(ServerPlayer player) {
        if (player.connection != null && NetworkManager.canPlayerReceive(player, SanitySync.TYPE)) {
            NetworkManager.sendToPlayer(player, new SanitySync(state(player).value()));
        }
    }

    public static void finishSleeping(ServerPlayer player) {
        if (isSurvivalPlayer(player) && player.isSleepingLongEnough()) {
            SanityState state = state(player);
            state.darkSeconds = 0;
            addSanity(player, 18.0f);
            sync(player);
        }
    }

    public static int soulSpeedLevel(ServerPlayer player) {
        return player.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.SOUL_SPEED)
                .map(enchantment -> EnchantmentHelper.getItemEnchantmentLevel(enchantment,
                        player.getItemBySlot(EquipmentSlot.FEET)))
                .orElse(0);
    }

    private static boolean isSurvivalPlayer(Player player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator();
    }

    private static void tickPlayer(Player player) {
        if (!MechanicsConfig.sanity()) {
            return;
        }
        if (!(player instanceof ServerPlayer serverPlayer) || serverPlayer.connection == null || !player.isAlive()) {
            return;
        }

        SanityState state = state(player);
        boolean walking = state.sampleWalking(serverPlayer);
        if (isSurvivalPlayer(player) && walking && state.value() < SanityState.MAX) {
            restoreOnSoulBlocks(serverPlayer);
        }
        if (player.tickCount % TICKS_PER_SECOND != 0) {
            return;
        }

        if (isSurvivalPlayer(player) && !player.isSleeping()) {
            updateExposure(serverPlayer, state);
            if (state.walkedThisSecond) {
                LuckSystem.checkExploration(serverPlayer);
                AddonRegistry.playerMoved(serverPlayer);
            }
        }
        state.walkedThisSecond = false;
        sync(serverPlayer);
    }

    private static void updateExposure(ServerPlayer player, SanityState state) {
        ServerLevel level = player.level();
        BlockPos head = BlockPos.containing(player.getEyePosition());
        boolean outdoors = level.canSeeSky(head);
        int blockLight = level.getBrightness(LightLayer.BLOCK, head);
        boolean dark = level.getMaxLocalRawBrightness(head) <= 4;
        boolean company = level.players().stream().anyMatch(other -> other != player && isSurvivalPlayer(other)
                && player.distanceToSqr(other) <= 16 * 16 && player.hasLineOfSight(other));
        boolean danger = !level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(9),
                mob -> mob.isAlive() && mob.getType().getCategory() == MobCategory.MONSTER
                        && player.distanceToSqr(mob) <= 9 * 9
                        && (mob.getTarget() == player || player.hasLineOfSight(mob))).isEmpty();

        state.darkSeconds = dark ? Math.min(state.darkSeconds + 1, DARK_GRACE_SECONDS + 60) : 0;
        state.aloneSeconds = company ? 0 : Math.min(state.aloneSeconds + 1, ISOLATION_GRACE_SECONDS);
        float change = company ? 0.12f : 0.0f;
        if (danger) {
            change -= 0.24f;
        } else if (!outdoors && blockLight >= 9) {
            change += 0.20f;
        } else if (outdoors && level.isBrightOutside()) {
            change += 0.08f;
        }
        if (outdoors && level.isDarkOutside() && blockLight < 9) {
            change -= 0.08f;
        }
        if (state.darkSeconds > DARK_GRACE_SECONDS) {
            change -= 0.06f + (state.darkSeconds - DARK_GRACE_SECONDS) * 0.002f;
        }
        if (state.aloneSeconds >= ISOLATION_GRACE_SECONDS) {
            change -= 0.04f;
        }
        addSanity(player, change);
    }

    private static void restoreOnSoulBlocks(ServerPlayer player) {
        ServerLevel level = player.level();
        var ground = level.getBlockState(player.getOnPos());
        if (!ground.is(Blocks.SOUL_SAND) && !ground.is(Blocks.SOUL_SOIL)) {
            return;
        }
        int speed = Math.min(soulSpeedLevel(player), 3);
        if (speed == 0) {
            return;
        }

        float sanity = addSanity(player, speed * 0.5f / TICKS_PER_SECOND);
        if (player.tickCount % 6 == 0) {
            int count = sanity < 40.0f ? 4 : 2;
            level.sendParticles(ParticleTypes.SOUL, player.getX(), player.getY() + 0.12, player.getZ(),
                    count, 0.23, 0.04, 0.23, 0.012);
        }
        if (player.tickCount % 40 == 0) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SOUL_ESCAPE.value(),
                    SoundSource.PLAYERS, 0.25f, 1.1f);
        }
    }

    public record SanitySync(float value) implements CustomPacketPayload {
        private static final Type<SanitySync> TYPE = new Type<>(Survival_elements.id("sanity_sync"));
        private static final StreamCodec<RegistryFriendlyByteBuf, SanitySync> CODEC =
                ByteBufCodecs.FLOAT.map(SanitySync::new, SanitySync::value).cast();

        @Override
        public Type<SanitySync> type() {
            return TYPE;
        }
    }
}
