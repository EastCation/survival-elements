package cn.moerain.survival_elements.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Set;

/** An immutable description of a validated natural tree. */
public record TreeShape(BlockPos base, BlockState baseState, TreeType type,
                        Set<BlockPos> logs, Set<BlockPos> leaves,
                        int height, int trunkHeight, Vec3 pivot, Vec3 lean, boolean giant) {
    public TreeShape {
        logs = Set.copyOf(logs);
        leaves = Set.copyOf(leaves);
    }

    public int logCount() {
        return logs.size();
    }

    public int leafCount() {
        return leaves.size();
    }
}
