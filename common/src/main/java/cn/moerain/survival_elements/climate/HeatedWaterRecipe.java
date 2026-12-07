package cn.moerain.survival_elements.climate;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.Level;

/**
 * A campfire recipe that only accepts an actual water bottle. Vanilla
 * ingredients cannot match data components, so the recipe narrows the match
 * here instead of accepting every potion.
 */
public final class HeatedWaterRecipe extends CampfireCookingRecipe {
    public HeatedWaterRecipe(Recipe.CommonInfo commonInfo, AbstractCookingRecipe.CookingBookInfo bookInfo,
                             Ingredient ingredient, ItemStackTemplate result, float experience, int cookingTime) {
        super(commonInfo, bookInfo, ingredient, result, experience, cookingTime);
    }

    @Override
    public boolean matches(SingleRecipeInput input, Level level) {
        if (!super.matches(input, level)) {
            return false;
        }
        ItemStack stack = input.getItem(0);
        if (!stack.is(Items.POTION)) {
            return false;
        }
        PotionContents contents = stack.get(DataComponents.POTION_CONTENTS);
        return contents != null && contents.is(Potions.WATER);
    }

    @Override
    @SuppressWarnings("unchecked")
    public RecipeSerializer<CampfireCookingRecipe> getSerializer() {
        return (RecipeSerializer<CampfireCookingRecipe>) (RecipeSerializer<?>) ClimateContent.WATER_HEATING.get();
    }
}
