package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.addon.AddonRegistry;
import cn.moerain.survival_elements.api.SurvivalElementsApi.FoodSpoilage;
import cn.moerain.survival_elements.food.SpoilageContent;
import dev.architectury.event.events.client.ClientTooltipEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * Adds a freshness line to food tooltips. The age component is synced from the
 * server; the percentages use the client-side add-on rules when available and
 * the default three-day rules otherwise.
 */
public final class FoodFreshnessTooltip {
    private FoodFreshnessTooltip() {
    }

    public static void init() {
        ClientTooltipEvent.ITEM.register(FoodFreshnessTooltip::append);
    }

    private static void append(ItemStack stack, List<Component> lines, Item.TooltipContext context, TooltipFlag flag) {
        if (stack.isEmpty() || stack.get(DataComponents.FOOD) == null) {
            return;
        }
        int age = stack.getOrDefault(SpoilageContent.SPOIL_AGE.get(), 0);
        if (age <= 0) {
            return;
        }
        FoodSpoilage rules = AddonRegistry.foodSpoilage();
        if (rules == null) {
            rules = FoodSpoilage.defaults();
        }
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        int lifetime = rules.lifetimeFor(id);
        long percent = Math.max(0L, Math.min(100L, (long) (lifetime - age) * 100L / lifetime));
        ChatFormatting style = percent > 50 ? ChatFormatting.GREEN
                : percent > 20 ? ChatFormatting.YELLOW : ChatFormatting.RED;
        lines.add(Component.translatable("tooltip.survival_elements.freshness", percent).withStyle(style));
    }
}
