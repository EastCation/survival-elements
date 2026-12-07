package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.progress.ModProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Detects a sealed room of at least 3x3x3 that contains enough ice or snow to be
 * an ice cellar. Cold light sources keep it working; any other light source makes
 * it fail and slowly melts the stored ice and snow.
 */
public final class IceCellar {
    private static final int MAX_VOLUME = 4096;
    private static final int MIN_SIDE = 3;
    private static final int NOTICE_COOLDOWN = 100;
    private static final int MELT_INTERVAL = 100;
    private static final TagKey<Block> COLD_LIGHTS = TagKey.create(Registries.BLOCK,
            Survival_elements.id("ice_cellar_cold_lights"));
    private static final Map<UUID, Memory> MEMORY = new HashMap<>();

    private IceCellar() {
    }

    public record Scan(boolean valid, boolean failed, BlockPos min, BlockPos max, int volume, int iceCount,
                       List<BlockPos> iceBlocks) {
        public boolean contains(BlockPos pos) {
            return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                    && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                    && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
        }
    }

    private record Memory(BlockPos anchor, boolean valid, long lastNotice) {
    }

    /** Scans the room around the player. Returns null when the player is not inside a candidate room. */
    public static @Nullable Scan scan(ServerPlayer player, ServerLevel level) {
        BlockPos origin = findOrigin(player, level);
        return origin == null ? null : scan(level, origin);
    }

    /** Scans the room that contains {@code origin}. */
    static @Nullable Scan scan(ServerLevel level, BlockPos origin) {
        if (!isInterior(level.getBlockState(origin)) || !level.hasChunksAt(origin, origin)) {
            return null;
        }

        Set<BlockPos> visited = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        visited.add(origin);
        queue.add(origin);

        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (visited.contains(next)) {
                    continue;
                }
                if (next.getY() < level.getMinY() || next.getY() >= level.getMaxY()
                        || !level.hasChunksAt(next, next)) {
                    return null;
                }
                if (!isInterior(level.getBlockState(next))) {
                    continue;
                }
                visited.add(next);
                queue.add(next);
                if (visited.size() > MAX_VOLUME) {
                    return null;
                }
            }
        }

        BlockPos min = origin;
        BlockPos max = origin;
        for (BlockPos pos : visited) {
            min = new BlockPos(Math.min(min.getX(), pos.getX()), Math.min(min.getY(), pos.getY()),
                    Math.min(min.getZ(), pos.getZ()));
            max = new BlockPos(Math.max(max.getX(), pos.getX()), Math.max(max.getY(), pos.getY()),
                    Math.max(max.getZ(), pos.getZ()));
        }

        int width = max.getX() - min.getX() + 1;
        int height = max.getY() - min.getY() + 1;
        int depth = max.getZ() - min.getZ() + 1;
        if (width < MIN_SIDE || height < MIN_SIDE || depth < MIN_SIDE) {
            return null;
        }
        int volume = width * height * depth;
        if (volume > MAX_VOLUME) {
            return null;
        }

        // A non-visited neighbour must seal the room. The flood fill would have
        // entered anything that was not solid, a door, a trapdoor or a fence gate.
        for (BlockPos pos : visited) {
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (!visited.contains(next) && !isSealing(level.getBlockState(next))) {
                    return null;
                }
            }
        }

        // Count ice, snow and light sources in the room itself plus its enclosing
        // shell, because an ice cellar is normally built out of ice and snow.
        // The interior volume stays the denominator so a normal icy floor or a
        // wall of packed ice easily clears the ten percent threshold.
        int iceCount = 0;
        boolean warmLight = false;
        int minX = min.getX() - 1;
        int minY = min.getY() - 1;
        int minZ = min.getZ() - 1;
        int maxX = max.getX() + 1;
        int maxY = max.getY() + 1;
        int maxZ = max.getZ() + 1;
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!level.hasChunksAt(pos, pos)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    if (isIceOrSnow(state)) {
                        iceCount++;
                    }
                    if (state.getLightEmission() > 0 && !state.is(COLD_LIGHTS)) {
                        warmLight = true;
                    }
                }
            }
        }

        if (iceCount * 10 <= volume) {
            return null;
        }

        List<BlockPos> iceBlocks = new ArrayList<>();
        if (warmLight) {
            for (int x = minX; x <= maxX; x++) {
                for (int y = minY; y <= maxY; y++) {
                    for (int z = minZ; z <= maxZ; z++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (isIceOrSnow(level.getBlockState(pos))) {
                            iceBlocks.add(pos.immutable());
                        }
                    }
                }
            }
        }

        return new Scan(!warmLight, warmLight, min.immutable(), max.immutable(), volume, iceCount, iceBlocks);
    }

    public static void maintain(ServerPlayer player, ServerLevel level, Scan scan) {
        long now = level.getGameTime();
        UUID id = player.getUUID();
        Memory previous = MEMORY.get(id);
        boolean changed = previous == null || !previous.anchor().equals(scan.min()) || previous.valid() != scan.valid();

        if (changed) {
            if (scan.valid()) {
                ModProgress.award(player, ModProgress.ICE_CELLAR);
            }
            boolean ready = previous == null || now - previous.lastNotice() >= NOTICE_COOLDOWN;
            if (ready) {
                if (scan.valid()) {
                    ClimateSystem.toast(player,
                            Component.translatable("toast.survival_elements.ice_cellar.title"),
                            Component.translatable("toast.survival_elements.ice_cellar.valid"));
                } else {
                    ClimateSystem.toast(player,
                            Component.translatable("toast.survival_elements.ice_cellar.title"),
                            Component.translatable("toast.survival_elements.ice_cellar.invalid"));
                }
            }
            MEMORY.put(id, new Memory(scan.min(), scan.valid(), ready ? now : previous.lastNotice()));
        }

        if (scan.failed() && !scan.iceBlocks().isEmpty() && now % MELT_INTERVAL == 0) {
            meltOne(level, scan);
        }
    }

    public static void forget(UUID player) {
        MEMORY.remove(player);
    }

    private static void meltOne(ServerLevel level, Scan scan) {
        BlockPos pos = scan.iceBlocks().get(level.getRandom().nextInt(scan.iceBlocks().size()));
        BlockState state = level.getBlockState(pos);
        if (state.is(BlockTags.ICE)) {
            level.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
        } else if (state.is(BlockTags.SNOW)) {
            level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
        }
    }

    private static @Nullable BlockPos findOrigin(ServerPlayer player, ServerLevel level) {
        BlockPos feet = BlockPos.containing(player.getX(), player.getY() + 0.1, player.getZ());
        if (isInterior(level.getBlockState(feet))) {
            return feet;
        }
        BlockPos head = BlockPos.containing(player.getEyePosition());
        if (isInterior(level.getBlockState(head))) {
            return head;
        }
        return null;
    }

    private static boolean isInterior(BlockState state) {
        return !isSealing(state);
    }

    private static boolean isSealing(BlockState state) {
        return state.isSolid() || state.is(BlockTags.DOORS) || state.is(BlockTags.TRAPDOORS)
                || state.is(BlockTags.FENCE_GATES);
    }

    private static boolean isIceOrSnow(BlockState state) {
        return state.is(BlockTags.ICE) || state.is(BlockTags.SNOW);
    }
}
