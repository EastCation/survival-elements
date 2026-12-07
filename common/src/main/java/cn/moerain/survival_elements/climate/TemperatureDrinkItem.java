package cn.moerain.survival_elements.climate;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** Hot or cold water. Both are drunk like a potion and return the glass bottle. */
public final class TemperatureDrinkItem extends Item {
    private final boolean warm;

    public TemperatureDrinkItem(boolean warm, Properties properties) {
        super(properties);
        this.warm = warm;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        if (entity instanceof ServerPlayer player) {
            ClimateSystem.drink(player, warm);
        }
        return super.finishUsingItem(stack, level, entity);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display,
                                Consumer<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, tooltip, flag);
        tooltip.accept(Component.translatable(warm
                ? "item.survival_elements.hot_water.desc"
                : "item.survival_elements.cold_water.desc"));
    }
}
