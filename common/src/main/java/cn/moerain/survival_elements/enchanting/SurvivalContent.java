package cn.moerain.survival_elements.enchanting;

import cn.moerain.survival_elements.Survival_elements;
import dev.architectury.registry.CreativeTabRegistry;
import dev.architectury.registry.menu.MenuRegistry;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.level.block.Block;

public final class SurvivalContent {
    private static final Identifier SOUL_TABLE_ID = Survival_elements.id("soul_enchanting_table");
    private static final Identifier LUCKY_CHARM_ID = Survival_elements.id("lucky_charm");
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Survival_elements.MOD_ID, Registries.BLOCK);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Survival_elements.MOD_ID, Registries.ITEM);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Survival_elements.MOD_ID, Registries.MENU);

    public static final RegistrySupplier<Block> SOUL_TABLE = BLOCKS.register(SOUL_TABLE_ID,
            () -> new SoulEnchantingTableBlock(Block.Properties.of().strength(5.0f, 1200.0f).requiresCorrectToolForDrops()
                    .lightLevel(state -> 6).noOcclusion().setId(ResourceKey.create(Registries.BLOCK, SOUL_TABLE_ID))));
    private static final RegistrySupplier<Item> SOUL_TABLE_ITEM = ITEMS.register(SOUL_TABLE_ID,
            () -> new BlockItem(SOUL_TABLE.get(), new Item.Properties().useBlockDescriptionPrefix()
                    .setId(ResourceKey.create(Registries.ITEM, SOUL_TABLE_ID))));
    public static final RegistrySupplier<Item> LUCKY_CHARM = ITEMS.register(LUCKY_CHARM_ID,
            () -> new Item(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)
                    .setId(ResourceKey.create(Registries.ITEM, LUCKY_CHARM_ID))
                    .attributes(ItemAttributeModifiers.builder().add(Attributes.LUCK,
                            new AttributeModifier(LUCKY_CHARM_ID, 2.0, AttributeModifier.Operation.ADD_VALUE),
                            EquipmentSlotGroup.OFFHAND).build())));
    public static final RegistrySupplier<MenuType<SoulEnchantingMenu>> SOUL_MENU = MENUS.register(SOUL_TABLE_ID,
            () -> MenuRegistry.ofExtended(SoulEnchantingMenu::new, SoulEnchantingMenu.OFFER_CODEC));

    private SurvivalContent() {
    }

    public static void init() {
        BLOCKS.register();
        ITEMS.register();
        MENUS.register();
        CreativeTabRegistry.appendStack(CreativeTabRegistry.defer(Identifier.withDefaultNamespace("functional_blocks")),
                () -> new ItemStack(SOUL_TABLE_ITEM.get()));
        CreativeTabRegistry.appendStack(CreativeTabRegistry.defer(Identifier.withDefaultNamespace("tools_and_utilities")),
                () -> new ItemStack(LUCKY_CHARM.get()));
    }
}
