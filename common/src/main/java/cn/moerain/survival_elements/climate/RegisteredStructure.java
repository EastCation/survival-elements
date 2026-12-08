package cn.moerain.survival_elements.climate;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * A structure a player has confirmed as an ice cellar or greenhouse. The
 * bounds describe the interior volume. Registrations are stored in the world
 * save so they keep working after a restart and while their chunks unload.
 */
public record RegisteredStructure(StructureKind kind, Identifier dimension,
                                  BlockPos min, BlockPos max, UUID owner) {
    public boolean contains(BlockPos pos) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    /** True when the block lies in the shell directly around the interior. */
    public boolean touches(BlockPos pos) {
        return pos.getX() >= min.getX() - 1 && pos.getX() <= max.getX() + 1
                && pos.getY() >= min.getY() - 1 && pos.getY() <= max.getY() + 1
                && pos.getZ() >= min.getZ() - 1 && pos.getZ() <= max.getZ() + 1;
    }

    public Vec3 center() {
        return new Vec3((min.getX() + max.getX() + 1) * 0.5,
                (min.getY() + max.getY() + 1) * 0.5,
                (min.getZ() + max.getZ() + 1) * 0.5);
    }
}
