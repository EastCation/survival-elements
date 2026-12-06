package cn.moerain.survival_elements.tree;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Validates that a broken log belongs to a natural tree. The checks are
 * intentionally conservative: a false negative only means no cool animation,
 * while a false positive would tear down somebody's log cabin.
 */
final class TreeDetector {
    private static final int MAX_LOGS = 240;
    private static final int MAX_LEAVES = 720;
    private static final int MAX_HEIGHT = 56;
    private static final int MAX_RADIUS = 6;
    private static final int LEAF_REACH = 6;

    private TreeDetector() {
    }

    static @Nullable TreeShape detect(ServerLevel level, BlockPos base, BlockState baseState) {
        if (!isNaturalLog(baseState)) {
            return null;
        }
        // The player must have chopped the bottom of the trunk. Breaking a log in
        // the middle of a tree is handled by vanilla so buildings are safe.
        if (isNaturalLog(level.getBlockState(base.below()))) {
            return null;
        }
        if (!isNaturalGround(level.getBlockState(base.below()))) {
            return null;
        }

        Set<BlockPos> logs = floodLogs(level, base, baseState);
        if (logs.size() < 4) {
            return null;
        }

        String path = BuiltInRegistries.BLOCK.getKey(baseState.getBlock()).getPath();
        TreeType type = TreeType.of(path);
        int height = logs.stream().mapToInt(BlockPos::getY).max().orElse(base.getY()) - base.getY() + 1;
        if (height < 4) {
            return null;
        }

        int trunkRadius = type.leans() ? 3 : 2;
        int trunkHeight = 0;
        for (int y = base.getY(); y < base.getY() + MAX_HEIGHT; y++) {
            final int yLevel = y;
            boolean found = logs.stream().anyMatch(pos -> pos.getY() == yLevel
                    && Math.abs(pos.getX() - base.getX()) <= trunkRadius
                    && Math.abs(pos.getZ() - base.getZ()) <= trunkRadius);
            if (!found) {
                break;
            }
            trunkHeight++;
        }
        if (trunkHeight < 4) {
            return null;
        }

        Set<BlockPos> leaves = collectLeaves(level, base, logs);
        // Natural canopies have substantially more leaf blocks than logs. A log
        // cabin with a leaf roof normally fails this check, as does a stripped
        // tree that a player is taking apart block by block.
        if (leaves.size() < 12 || leaves.size() < logs.size()) {
            return null;
        }
        if (nextToBuilding(level, logs, leaves)) {
            return null;
        }

        Vec3 pivot = baseCenter(logs, base);
        Vec3 lean = lean(logs, base, trunkRadius);
        boolean giant = type == TreeType.JUNGLE || type == TreeType.DARK_OAK && logs.size() >= 24
                || logs.size() >= 32 || height >= 22;
        return new TreeShape(base, baseState, type, logs, leaves, height, trunkHeight, pivot, lean, giant);
    }

    /**
     * Logs are connected with a 26-neighbour flood fill because large oak and
     * jungle branches can step diagonally. The scan is bounded so a player
     * cannot turn an entire forest, or a large building, into one falling body.
     */
    private static Set<BlockPos> floodLogs(ServerLevel level, BlockPos base, BlockState baseState) {
        Set<BlockPos> logs = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        logs.add(base);
        queue.add(base);

        int minX = base.getX() - MAX_RADIUS;
        int maxX = base.getX() + MAX_RADIUS;
        int minZ = base.getZ() - MAX_RADIUS;
        int maxZ = base.getZ() + MAX_RADIUS;
        int maxY = base.getY() + MAX_HEIGHT;

        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) {
                            continue;
                        }
                        BlockPos next = new BlockPos(current.getX() + dx, current.getY() + dy, current.getZ() + dz);
                        if (next.getX() < minX || next.getX() > maxX || next.getZ() < minZ || next.getZ() > maxZ
                                || next.getY() < base.getY() || next.getY() > maxY || logs.contains(next)) {
                            continue;
                        }
                        BlockState state = next.equals(base) ? baseState : level.getBlockState(next);
                        if (isNaturalLog(state)) {
                            logs.add(next);
                            if (logs.size() > MAX_LOGS) {
                                return Set.of();
                            }
                            queue.add(next);
                        }
                    }
                }
            }
        }
        return logs;
    }

    private static Set<BlockPos> collectLeaves(ServerLevel level, BlockPos base, Set<BlockPos> logs) {
        Set<BlockPos> leaves = new HashSet<>();
        Map<BlockPos, Integer> depth = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();

        for (BlockPos log : logs) {
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = log.relative(direction);
                if (!withinLeafBounds(base, neighbor) || leaves.contains(neighbor)
                        || !level.getBlockState(neighbor).is(BlockTags.LEAVES)) {
                    continue;
                }
                leaves.add(neighbor);
                depth.put(neighbor, 0);
                queue.add(neighbor);
            }
        }

        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            int currentDepth = depth.getOrDefault(current, 0);
            if (currentDepth >= LEAF_REACH) {
                continue;
            }
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = current.relative(direction);
                if (!withinLeafBounds(base, neighbor) || leaves.contains(neighbor)
                        || !level.getBlockState(neighbor).is(BlockTags.LEAVES)) {
                    continue;
                }
                leaves.add(neighbor);
                depth.put(neighbor, currentDepth + 1);
                queue.add(neighbor);
                if (leaves.size() >= MAX_LEAVES) {
                    return leaves;
                }
            }
        }
        return leaves;
    }

    private static boolean withinLeafBounds(BlockPos base, BlockPos pos) {
        return Math.abs(pos.getX() - base.getX()) <= 8
                && Math.abs(pos.getZ() - base.getZ()) <= 8
                && pos.getY() >= base.getY() && pos.getY() <= base.getY() + MAX_HEIGHT;
    }

    private static boolean nextToBuilding(ServerLevel level, Set<BlockPos> logs, Set<BlockPos> leaves) {
        for (BlockPos log : logs) {
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = log.relative(direction);
                if (logs.contains(neighbor) || leaves.contains(neighbor)) {
                    continue;
                }
                if (isManufactured(level.getBlockState(neighbor))) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isManufactured(BlockState state) {
        if (state.is(BlockTags.PLANKS) || state.is(BlockTags.WOODEN_STAIRS) || state.is(BlockTags.WOODEN_SLABS)
                || state.is(BlockTags.WOODEN_FENCES) || state.is(BlockTags.WOODEN_DOORS)
                || state.is(BlockTags.WOODEN_TRAPDOORS) || state.is(BlockTags.WOODEN_BUTTONS)
                || state.is(BlockTags.WOODEN_PRESSURE_PLATES) || state.is(BlockTags.WOODEN_SHELVES)) {
            return true;
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.contains("glass") || path.contains("_planks") || path.contains("_wool");
    }

    static boolean isNaturalLog(BlockState state) {
        if (!state.is(BlockTags.LOGS)) {
            return false;
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (path.startsWith("stripped_")) {
            return false;
        }
        // Logs and nether stems occur in generated trees. Wood/hyphae are bark
        // blocks crafted by players and must never start a collapse.
        return path.endsWith("_log") || path.endsWith("_stem");
    }

    static boolean isNaturalGround(BlockState state) {
        return state.is(BlockTags.DIRT) || state.is(BlockTags.MUD) || state.is(BlockTags.SAND)
                || state.is(Blocks.CLAY) || state.is(Blocks.MOSS_BLOCK)
                || state.is(Blocks.NETHERRACK) || state.is(Blocks.CRIMSON_NYLIUM)
                || state.is(Blocks.WARPED_NYLIUM) || state.is(Blocks.SOUL_SOIL) || state.is(Blocks.SOUL_SAND);
    }

    private static Vec3 baseCenter(Set<BlockPos> logs, BlockPos base) {
        double x = 0.0;
        double z = 0.0;
        int count = 0;
        for (BlockPos pos : logs) {
            if (pos.getY() == base.getY()) {
                x += pos.getX() + 0.5;
                z += pos.getZ() + 0.5;
                count++;
            }
        }
        if (count == 0) {
            return Vec3.atCenterOf(base);
        }
        return new Vec3(x / count, base.getY() + 0.5, z / count);
    }

    private static Vec3 lean(Set<BlockPos> logs, BlockPos base, int trunkRadius) {
        BlockPos top = null;
        for (BlockPos pos : logs) {
            if (Math.abs(pos.getX() - base.getX()) > trunkRadius || Math.abs(pos.getZ() - base.getZ()) > trunkRadius) {
                continue;
            }
            if (top == null || pos.getY() > top.getY()) {
                top = pos;
            }
        }
        if (top == null) {
            return Vec3.ZERO;
        }
        Vec3 offset = new Vec3(top.getX() - base.getX(), 0.0, top.getZ() - base.getZ());
        return offset.lengthSqr() < 0.25 ? Vec3.ZERO : offset.normalize();
    }
}
