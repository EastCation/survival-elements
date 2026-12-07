package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.config.MechanicsConfig;
import dev.architectury.event.events.common.TickEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.HashSet;
import java.util.Set;

/**
 * Slowly turns water bottles into cold water while they sit in a chest or
 * barrel in a cold biome, or next to enough ice and snow to act as an ice box.
 */
public final class ColdStorage {
    private static final int INTERVAL = 100;
    private static final int CHILL_PER_SCAN = 25;
    private static final int ICE_SEARCH_RADIUS = 2;
    private static final int ICE_NEEDED = 4;
    private static int counter;

    private ColdStorage() {
    }

    public static void init() {
        TickEvent.SERVER_POST.register(ColdStorage::tick);
    }

    private static void tick(MinecraftServer server) {
        if (!MechanicsConfig.coldStorage()) {
            return;
        }
        if (++counter < INTERVAL) {
            return;
        }
        counter = 0;
        for (ServerLevel level : server.getAllLevels()) {
            tickLevel(level);
        }
    }

    private static void tickLevel(ServerLevel level) {
        Set<Long> visitedChunks = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            int centerX = SectionPos.blockToSectionCoord(player.getBlockX());
            int centerZ = SectionPos.blockToSectionCoord(player.getBlockZ());
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int chunkX = centerX + dx;
                    int chunkZ = centerZ + dz;
                    long key = ChunkPos.pack(chunkX, chunkZ);
                    if (!visitedChunks.add(key)) {
                        continue;
                    }
                    LevelChunk chunk = level.getChunkSource().getChunkNow(chunkX, chunkZ);
                    if (chunk == null) {
                        continue;
                    }
                    chillBlockEntities(level, chunk);
                }
            }
        }
    }

    private static void chillBlockEntities(ServerLevel level, LevelChunk chunk) {
        for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
            if (!(blockEntity instanceof ChestBlockEntity) && !(blockEntity instanceof BarrelBlockEntity)) {
                continue;
            }
            if (!(blockEntity instanceof Container container)) {
                continue;
            }
            if (!isColdStorage(level, blockEntity.getBlockPos())) {
                continue;
            }
            chill(container);
        }
    }

    static void chill(Container container) {
        boolean changed = false;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (!isWaterBottle(stack)) {
                continue;
            }
            int progress = stack.getOrDefault(ClimateContent.CHILL_PROGRESS.get(), 0) + CHILL_PER_SCAN;
            if (progress >= 100) {
                container.setItem(slot, new ItemStack(ClimateContent.COLD_WATER.get(), stack.getCount()));
            } else {
                stack.set(ClimateContent.CHILL_PROGRESS.get(), progress);
                container.setItem(slot, stack);
            }
            changed = true;
        }
        if (changed) {
            container.setChanged();
        }
    }

    private static boolean isWaterBottle(ItemStack stack) {
        if (!stack.is(Items.POTION)) {
            return false;
        }
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents != null && contents.is(Potions.WATER);
    }

    /** True in a cold biome or next to enough ice and snow to act as an ice box. */
    public static boolean isColdStorage(ServerLevel level, BlockPos pos) {
        if (!MechanicsConfig.coldStorage()) {
            return false;
        }
        if (level.getBiome(pos).value().getBaseTemperature() <= 0.3f) {
            return true;
        }
        int ice = 0;
        for (BlockPos candidate : BlockPos.betweenClosed(pos.offset(-ICE_SEARCH_RADIUS, -1, -ICE_SEARCH_RADIUS),
                pos.offset(ICE_SEARCH_RADIUS, ICE_SEARCH_RADIUS, ICE_SEARCH_RADIUS))) {
            if (!level.hasChunksAt(candidate, candidate)) {
                continue;
            }
            if (level.getBlockState(candidate).is(BlockTags.ICE)
                    || level.getBlockState(candidate).is(BlockTags.SNOW)) {
                if (++ice >= ICE_NEEDED) {
                    return true;
                }
            }
        }
        return false;
    }
}
