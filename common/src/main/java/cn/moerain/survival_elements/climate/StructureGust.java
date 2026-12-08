package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.config.MechanicsConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import dev.architectury.networking.NetworkManager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The cold draft that rolls through the door of a registered ice cellar or
 * greenhouse: it pushes the player about two blocks, plays a wind burst and
 * spawns a short particle trail.
 */
public final class StructureGust {
    private static final int COOLDOWN = 20;
    private static final Map<UUID, Long> LAST = new HashMap<>();

    private StructureGust() {
    }

    /** Called after a wooden door toggles, both halves report the same state. */
    public static void onDoorOpened(ServerLevel level, BlockPos pos, BlockState state,
                                    @Nullable Player player) {
        if (!(state.getBlock() instanceof DoorBlock) || !state.getValue(DoorBlock.OPEN)) {
            return;
        }
        BlockPos lower = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
        if (player == null) {
            return;
        }
        long now = level.getGameTime();
        Long last = LAST.get(player.getUUID());
        if (last != null && now - last < COOLDOWN) {
            return;
        }

        StructureKind kind = null;
        RegisteredStructure structure = null;
        Vec3 direction = null;
        BlockPos feet = player.blockPosition();

        RegisteredStructure greenhouse = StructureRegistry.touching(level, lower, StructureKind.GREENHOUSE);
        if (greenhouse != null && greenhouse.contains(feet)) {
            kind = StructureKind.GREENHOUSE;
            structure = greenhouse;
            direction = greenhouse.center().subtract(Vec3.atCenterOf(lower));
        } else {
            RegisteredStructure cellar = StructureRegistry.touching(level, lower, StructureKind.ICE_CELLAR);
            if (cellar != null && !cellar.contains(feet)) {
                kind = StructureKind.ICE_CELLAR;
                structure = cellar;
                direction = player.position().subtract(cellar.center());
            }
        }
        if (kind == null || structure == null || direction == null) {
            return;
        }
        if (kind == StructureKind.ICE_CELLAR ? !MechanicsConfig.iceCellar() : !MechanicsConfig.greenhouse()) {
            return;
        }

        Vec3 horizontal = new Vec3(direction.x, 0.0, direction.z);
        if (horizontal.lengthSqr() < 1.0E-6) {
            return;
        }
        horizontal = horizontal.normalize();

        if (LAST.size() > 4096) {
            LAST.clear();
        }
        LAST.put(player.getUUID(), now);
        player.setDeltaMovement(horizontal.x * 0.8, 0.1, horizontal.z * 0.8);
        // Entities normally only sync their motion to other clients. This flag
        // makes the server send the new velocity to the pushed player as well.
        player.syncVelocity = true;

        Vec3 door = Vec3.atCenterOf(lower);
        level.playSound(null, door.x, door.y, door.z,
                SoundEvents.BREEZE_WIND_CHARGE_BURST.value(), SoundSource.BLOCKS, 0.9f, 0.64f);
        level.sendParticles(ParticleTypes.GUST, door.x, door.y + 0.3, door.z,
                10, 0.35, 0.35, 0.35, 0.02);
        level.sendParticles(kind == StructureKind.ICE_CELLAR
                        ? ParticleTypes.SNOWFLAKE : ParticleTypes.CLOUD,
                door.x, door.y + 0.2, door.z, 12,
                0.45, 0.4, 0.45, 0.03);
        for (ServerPlayer nearby : level.players()) {
            if (nearby.distanceToSqr(door) <= 256.0
                    && NetworkManager.canPlayerReceive(nearby, StructureDraft.TYPE)) {
                NetworkManager.sendToPlayer(nearby, new StructureDraft());
            }
        }
    }
}
