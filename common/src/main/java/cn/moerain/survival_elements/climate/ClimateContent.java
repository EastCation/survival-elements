package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.Survival_elements;
import com.mojang.serialization.Codec;
import dev.architectury.registry.CreativeTabRegistry;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class ClimateContent {
    private static final Identifier HOT_WATER_ID = Survival_elements.id("hot_water");
    private static final Identifier COLD_WATER_ID = Survival_elements.id("cold_water");
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Survival_elements.MOD_ID, Registries.ITEM);
    private static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS =
            DeferredRegister.create(Survival_elements.MOD_ID, Registries.DATA_COMPONENT_TYPE);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Survival_elements.MOD_ID, Registries.RECIPE_SERIALIZER);

    private static final Consumable DRINK = Consumable.builder()
            .consumeSeconds(1.6f)
            .animation(ItemUseAnimation.DRINK)
            .sound(SoundEvents.GENERIC_DRINK)
            .hasConsumeParticles(false)
            .build();

    public static final RegistrySupplier<Item> HOT_WATER = ITEMS.register(HOT_WATER_ID.getPath(),
            () -> new TemperatureDrinkItem(true, drinkProperties(HOT_WATER_ID)));
    public static final RegistrySupplier<Item> COLD_WATER = ITEMS.register(COLD_WATER_ID.getPath(),
            () -> new TemperatureDrinkItem(false, drinkProperties(COLD_WATER_ID)));

    /** 0-100 progress while a water bottle sits in a cold chest or barrel. */
    public static final RegistrySupplier<DataComponentType<Integer>> CHILL_PROGRESS = DATA_COMPONENTS.register("chill_progress",
            () -> DataComponentType.<Integer>builder().persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT).build());

    public static final RegistrySupplier<RecipeSerializer<?>> WATER_HEATING = RECIPE_SERIALIZERS.register("water_heating",
            () -> new RecipeSerializer<CampfireCookingRecipe>(
                    AbstractCookingRecipe.cookingMapCodec(HeatedWaterRecipe::new),
                    AbstractCookingRecipe.cookingStreamCodec(HeatedWaterRecipe::new)));

    private ClimateContent() {
    }

    public static void init() {
        DATA_COMPONENTS.register();
        ITEMS.register();
        RECIPE_SERIALIZERS.register();
        CreativeTabRegistry.appendStack(CreativeTabRegistry.defer(Identifier.withDefaultNamespace("food_and_drinks")),
                () -> new ItemStack(HOT_WATER.get()));
        CreativeTabRegistry.appendStack(CreativeTabRegistry.defer(Identifier.withDefaultNamespace("food_and_drinks")),
                () -> new ItemStack(COLD_WATER.get()));
    }

    private static Item.Properties drinkProperties(Identifier id) {
        return new Item.Properties()
                .stacksTo(1)
                .usingConvertsTo(Items.GLASS_BOTTLE)
                .component(DataComponents.CONSUMABLE, DRINK)
                .setId(ResourceKey.create(Registries.ITEM, id));
    }
}
