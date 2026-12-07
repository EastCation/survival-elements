package cn.moerain.survival_elements.food;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.addon.AddonRegistry;
import cn.moerain.survival_elements.api.SurvivalElementsApi.FoodSpoilage;
import cn.moerain.survival_elements.climate.ColdStorage;
import cn.moerain.survival_elements.config.MechanicsConfig;
import dev.architectury.event.events.common.TickEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

/**
 * Ages food in player inventories and in nearby chests, barrels and shulker boxes.
 * The rules and the resulting items come from an SE add-on; without one the
 * system does nothing.
 */
public final class FoodSpoilageSystem {
    private static final int INTERVAL = 100;
    private static final Set<Identifier> WARNED = new HashSet<>();
    private static int counter;

    private FoodSpoilageSystem() {
    }

    public static void init() {
        TickEvent.SERVER_POST.register(FoodSpoilageSystem::tick);
    }

    private static void tick(MinecraftServer server) {
        if (!MechanicsConfig.foodSpoilage()) {
            return;
        }
        FoodSpoilage rules = AddonRegistry.foodSpoilage();
        if (rules == null || ++counter < INTERVAL) {
            return;
        }
        counter = 0;
        for (ServerLevel level : server.getAllLevels()) {
            tickLevel(level, rules);
        }
    }

    private static void tickLevel(ServerLevel level, FoodSpoilage rules) {
        Set<BlockPos> visited = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            if (ageContainer(player.getInventory(), rules, false)) {
                player.getInventory().setChanged();
            }
            int centerX = SectionPos.blockToSectionCoord(player.getBlockX());
            int centerZ = SectionPos.blockToSectionCoord(player.getBlockZ());
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(centerX + dx, centerZ + dz);
                    if (chunk == null) {
                        continue;
                    }
                    for (BlockEntity blockEntity : chunk.getBlockEntities().values()) {
                        if (!isStorage(blockEntity) || !(blockEntity instanceof Container container)) {
                            continue;
                        }
                        if (!visited.add(blockEntity.getBlockPos())) {
                            continue;
                        }
                        boolean cold = ColdStorage.isColdStorage(level, blockEntity.getBlockPos());
                        if (ageContainer(container, rules, cold)) {
                            container.setChanged();
                        }
                    }
                }
            }
        }
    }

    private static boolean isStorage(BlockEntity blockEntity) {
        return blockEntity instanceof ChestBlockEntity
                || blockEntity instanceof BarrelBlockEntity
                || blockEntity instanceof ShulkerBoxBlockEntity;
    }

    static boolean ageContainer(Container container, FoodSpoilage rules, boolean cold) {
        int amount = cold ? Math.max(1, INTERVAL * rules.coldPercent() / 100) : INTERVAL;
        boolean changed = false;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (ageSlot(container, slot, rules, amount)) {
                changed = true;
            }
        }
        return changed;
    }

    static boolean ageSlot(Container container, int slot, FoodSpoilage rules, int amount) {
        ItemStack stack = container.getItem(slot);
        if (!isSpoilable(stack, rules)) {
            return false;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        int lifetime = rules.lifetimeFor(id);
        int previous = Math.max(0, stack.getOrDefault(SpoilageContent.SPOIL_AGE.get(), 0));
        int age = (int) Math.min((long) previous + amount, Integer.MAX_VALUE);
        if (age >= lifetime) {
            Item result = result(rules, id, stack);
            if (result == null || result == stack.getItem() || result == Items.AIR) {
                if (previous != lifetime) {
                    stack.set(SpoilageContent.SPOIL_AGE.get(), lifetime);
                    container.setItem(slot, stack);
                    return true;
                }
                return false;
            }
            container.setItem(slot, new ItemStack(result, stack.getCount()));
            return true;
        }
        stack.set(SpoilageContent.SPOIL_AGE.get(), age);
        container.setItem(slot, stack);
        return true;
    }

    private static boolean isSpoilable(ItemStack stack, FoodSpoilage rules) {
        if (stack.isEmpty() || stack.get(DataComponents.FOOD) == null) {
            return false;
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (rules.exemptItems().contains(id)) {
            return false;
        }
        return !stack.typeHolder().is(ItemTags.VILLAGER_PLANTABLE_SEEDS);
    }

    private static @Nullable Item result(FoodSpoilage rules, Identifier id, ItemStack stack) {
        boolean meat = stack.typeHolder().is(ItemTags.MEAT)
                || stack.typeHolder().is(ItemTags.FISHES)
                || rules.meatItems().contains(id);
        Identifier resultId = meat ? rules.meatResult() : rules.vegetableResult();
        if (!BuiltInRegistries.ITEM.containsKey(resultId)) {
            if (WARNED.add(resultId)) {
                Survival_elements.LOGGER.warn("Food spoilage result {} is not a registered item", resultId);
            }
            return null;
        }
        return BuiltInRegistries.ITEM.getValue(resultId);
    }
}
