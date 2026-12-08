package cn.moerain.survival_elements.climate;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shared helpers for the sealed-room scans used by ice cellars and greenhouses.
 */
final class RoomChecks {
    /** How far above the player a sealing block must appear to count as a roof. */
    private static final int MAX_ROOF_PROBE = 64;

    private RoomChecks() {
    }

    static boolean isInterior(BlockState state) {
        return !isSealing(state);
    }

    static boolean isSealing(BlockState state) {
        return state.isSolid() || state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.FENCE_GATES);
    }

    /**
     * Cheap pre-check before a flood fill. {@link ServerLevel#canSeeSky} is not
     * usable here because glass and other transparent roofs let skylight
     * through, so a glass greenhouse would be rejected. Instead look for any
     * sealing block above the origin, which keeps outdoors scans short without
     * rejecting rooms that merely have a glass ceiling.
     */
    static boolean isCovered(ServerLevel level, BlockPos origin) {
        int limit = Math.min(level.getMaxY() - 1, origin.getY() + MAX_ROOF_PROBE);
        for (int y = origin.getY() + 1; y <= limit; y++) {
            if (isSealing(level.getBlockState(new BlockPos(origin.getX(), y, origin.getZ())))) {
                return true;
            }
        }
        return false;
    }
}
