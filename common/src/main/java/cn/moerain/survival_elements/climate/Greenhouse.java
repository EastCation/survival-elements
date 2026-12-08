package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.config.MechanicsConfig;
import dev.architectury.event.events.common.TickEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/**
 * A sealed room with a farmland floor and a warm light source. Registered
 * greenhouses make crops inside grow noticeably faster.
 */
public final class Greenhouse {
    private static final int MAX_VOLUME = 4096;
    private static final int MIN_SIDE = 3;
    private static final int MIN_HEIGHT = 2;
    private static final int MIN_FARMLAND = 3;
    private static final int GROW_INTERVAL = 40;
    private static final TagKey<Block> COLD_LIGHTS = TagKey.create(Registries.BLOCK,
            Survival_elements.id("ice_cellar_cold_lights"));

    private static int growCounter;

    private Greenhouse() {
    }

    public static void init() {
        TickEvent.SERVER_POST.register(server -> {
            if (++growCounter < GROW_INTERVAL) {
                return;
            }
            growCounter = 0;
            if (MechanicsConfig.greenhouse()) {
                grow(server);
            }
        });
    }

    public record Scan(BlockPos min, BlockPos max, int volume, int farmland) {
        public boolean contains(BlockPos pos) {
            return pos.getX() >= min.getX() && pos.getX() <= max.getX()
                    && pos.getY() >= min.getY() && pos.getY() <= max.getY()
                    && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
        }
    }

    public static @Nullable Scan scan(ServerPlayer player, ServerLevel level) {
        BlockPos origin = findOrigin(player, level);
        return origin == null ? null : scan(level, origin);
    }

    static @Nullable Scan scan(ServerLevel level, BlockPos origin) {
        if (!RoomChecks.isInterior(level.getBlockState(origin)) || !level.hasChunksAt(origin, origin)
                || !RoomChecks.isCovered(level, origin)) {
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
                if (!RoomChecks.isInterior(level.getBlockState(next))) {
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
        if (width < MIN_SIDE || height < MIN_HEIGHT || depth < MIN_SIDE) {
            return null;
        }
        int volume = width * height * depth;
        if (volume > MAX_VOLUME) {
            return null;
        }

        for (BlockPos pos : visited) {
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (!visited.contains(next) && !RoomChecks.isSealing(level.getBlockState(next))) {
                    return null;
                }
            }
        }

        int farmland = 0;
        int warmLights = 0;
        for (int x = min.getX() - 1; x <= max.getX() + 1; x++) {
            for (int y = min.getY() - 1; y <= max.getY() + 1; y++) {
                for (int z = min.getZ() - 1; z <= max.getZ() + 1; z++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!level.hasChunksAt(pos, pos)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    // Farmland is solid, so it is never part of the air volume
                    // discovered by the flood fill. Count the floor directly
                    // below (and any farmland inside the interior bounds).
                    if (state.is(Blocks.FARMLAND)
                            && y >= min.getY() - 1 && y <= max.getY()
                            && x >= min.getX() && x <= max.getX()
                            && z >= min.getZ() && z <= max.getZ()) {
                        farmland++;
                    }
                    if (state.getLightEmission() > 0 && !state.is(COLD_LIGHTS)) {
                        warmLights++;
                    }
                }
            }
        }

        if (farmland < MIN_FARMLAND || warmLights == 0) {
            return null;
        }
        return new Scan(min.immutable(), max.immutable(), volume, farmland);
    }

    /** Grows crops one stage at a time inside every registered greenhouse. */
    public static void grow(MinecraftServer server) {
        StructureRegistry.ensureLoaded(server);
        for (RegisteredStructure structure : StructureRegistry.structures(StructureKind.GREENHOUSE)) {
            ServerLevel level = level(server, structure.dimension());
            if (level == null || !level.isLoaded(structure.min()) || !level.isLoaded(structure.max())) {
                continue;
            }
            for (BlockPos pos : BlockPos.betweenClosed(structure.min(), structure.max())) {
                if (!level.isLoaded(pos)) {
                    continue;
                }
                BlockState state = level.getBlockState(pos);
                if (state.getBlock() instanceof CropBlock crop) {
                    int age = crop.getAge(state);
                    if (age < crop.getMaxAge() && level.getRandom().nextInt(3) == 0) {
                        level.setBlock(pos, crop.getStateForAge(age + 1), 2);
                    }
                } else if (state.getBlock() instanceof NetherWartBlock) {
                    int age = state.getValue(NetherWartBlock.AGE);
                    if (age < NetherWartBlock.MAX_AGE && level.getRandom().nextInt(3) == 0) {
                        level.setBlock(pos, state.setValue(NetherWartBlock.AGE, age + 1), 2);
                    }
                } else if (state.getBlock() instanceof StemBlock) {
                    int age = state.getValue(StemBlock.AGE);
                    if (age < StemBlock.MAX_AGE && level.getRandom().nextInt(3) == 0) {
                        level.setBlock(pos, state.setValue(StemBlock.AGE, age + 1), 2);
                    }
                } else if (state.getBlock() instanceof SweetBerryBushBlock) {
                    int age = state.getValue(SweetBerryBushBlock.AGE);
                    if (age < SweetBerryBushBlock.MAX_AGE && level.getRandom().nextInt(3) == 0) {
                        level.setBlock(pos, state.setValue(SweetBerryBushBlock.AGE, age + 1), 2);
                    }
                } else if (state.getBlock() instanceof CocoaBlock) {
                    int age = state.getValue(CocoaBlock.AGE);
                    if (age < CocoaBlock.MAX_AGE && level.getRandom().nextInt(3) == 0) {
                        level.setBlock(pos, state.setValue(CocoaBlock.AGE, age + 1), 2);
                    }
                }
            }
        }
    }

    private static @Nullable ServerLevel level(MinecraftServer server, Identifier dimension) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.dimension().identifier().equals(dimension)) {
                return level;
            }
        }
        return null;
    }

    private static @Nullable BlockPos findOrigin(ServerPlayer player, ServerLevel level) {
        BlockPos feet = BlockPos.containing(player.getX(), player.getY() + 0.1, player.getZ());
        if (RoomChecks.isInterior(level.getBlockState(feet))) {
            return feet;
        }
        BlockPos head = BlockPos.containing(player.getEyePosition());
        if (RoomChecks.isInterior(level.getBlockState(head))) {
            return head;
        }
        return null;
    }
}
