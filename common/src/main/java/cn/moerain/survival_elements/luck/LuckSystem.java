package cn.moerain.survival_elements.luck;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.config.MechanicsConfig;
import cn.moerain.survival_elements.enchanting.SurvivalContent;
import dev.architectury.event.events.common.LootEvent;
import net.minecraft.advancements.predicates.entity.EntityPredicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.EmptyLootItem;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.SetPotionFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemEntityPropertyCondition;
import net.minecraft.world.level.storage.loot.predicates.LootItemKilledByPlayerCondition;

import java.util.Map;
import java.util.WeakHashMap;

public final class LuckSystem {
    private static final TagKey<Block> REWARD_ORES = TagKey.create(Registries.BLOCK, Survival_elements.id("luck_reward_ores"));
    private static final int EXPLORATION_INTERVAL = 20 * 60;
    private static final Map<ServerPlayer, Trail> TRAILS = new WeakHashMap<>();

    private LuckSystem() {
    }

    public static float score(Player player) {
        return Math.clamp(50.0f + 10.0f * player.getLuck(), 0.0f, 100.0f);
    }

    public static void init() {
        // Vanilla passes player Luck to chest and mob loot, and already uses it for open-water fishing.
        LootEvent.MODIFY_LOOT_TABLE.register((registries, key, context, builtin) -> {
            if (!MechanicsConfig.luck()) {
                return;
            }
            var id = key.identifier();
            String path = id.getPath();
            if (path.startsWith("chests/")) {
                var player = EntityPredicate.Builder.entity().of(registries.lookupOrThrow(Registries.ENTITY_TYPE), EntityTypes.PLAYER);
                context.addPool(LootPool.lootPool()
                        .when(LootItemEntityPropertyCondition.hasProperties(LootContext.EntityTarget.THIS, player))
                        .add(EmptyLootItem.emptyItem().setWeight(245))
                        .add(LootItem.lootTableItem(Items.POTION).setWeight(4).setQuality(5)
                                .apply(SetPotionFunction.setPotion(Potions.LUCK)))
                        .add(LootItem.lootTableItem(SurvivalContent.LUCKY_CHARM.get()).setWeight(1).setQuality(2)));
            } else if (path.startsWith("entities/") && path.length() > "entities/".length()
                    && BuiltInRegistries.ENTITY_TYPE.getOptional(id.withPath(path.substring("entities/".length())))
                    .filter(type -> type.getCategory() == MobCategory.MONSTER).isPresent()) {
                context.addPool(LootPool.lootPool().when(LootItemKilledByPlayerCondition.killedByPlayer())
                        .add(EmptyLootItem.emptyItem().setWeight(795))
                        .add(LootItem.lootTableItem(Items.EMERALD).setWeight(4).setQuality(3))
                        .add(LootItem.lootTableItem(SurvivalContent.LUCKY_CHARM.get()).setWeight(1).setQuality(2)));
            }
        });
    }

    public static void miningReward(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state, ItemStack tool) {
        if (!MechanicsConfig.luck()) {
            return;
        }
        if (!state.is(REWARD_ORES) || !level.getGameRules().get(GameRules.BLOCK_DROPS)
                || level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).get(Enchantments.SILK_TOUCH)
                .filter(enchantment -> EnchantmentHelper.getItemEnchantmentLevel(enchantment, tool) > 0).isPresent()) {
            return;
        }
        if (roll(player, 0.012f)) {
            Block.popResource(level, pos, new ItemStack(Items.AMETHYST_SHARD));
        }
    }

    public static void checkExploration(ServerPlayer player) {
        if (!MechanicsConfig.luck()) {
            return;
        }
        ServerLevel level = player.level();
        if (!level.canSeeSky(player.blockPosition().above())) {
            return;
        }
        BlockPos position = player.blockPosition();
        synchronized (TRAILS) {
            Trail trail = TRAILS.get(player);
            if (trail == null || trail.dimension() != level.dimension()) {
                TRAILS.put(player, new Trail(level.dimension(), position, level.getGameTime()));
                return;
            }
            double x = (double) position.getX() - trail.origin().getX();
            double z = (double) position.getZ() - trail.origin().getZ();
            if (level.getGameTime() - trail.time() < EXPLORATION_INTERVAL || x * x + z * z < 64 * 64) {
                return;
            }
            TRAILS.put(player, new Trail(level.dimension(), position, level.getGameTime()));
        }
        if (roll(player, 0.035f)) {
            player.getInventory().placeItemBackInInventory(PotionContents.createItemStack(Items.POTION, Potions.LUCK),
                    Prediction.SERVER_ONLY);
            player.sendOverlayMessage(Component.translatable("event.survival_elements.lucky_find"));
        }
    }

    private static boolean roll(ServerPlayer player, float baseChance) {
        return player.getRandom().nextFloat() < baseChance * (score(player) / 50.0f);
    }

    private record Trail(ResourceKey<Level> dimension, BlockPos origin, long time) {
    }
}
