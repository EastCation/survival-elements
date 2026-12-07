package cn.moerain.survival_elements.mixin;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.UseRemainder;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Restores the "use remainder" (the empty glass bottle left after drinking, honey, ...) when the
 * stack returned by {@link ItemStack#finishUsingItem} is thrown away by another mod.
 *
 * <p>Vanilla replaces the held stack with the value returned by {@code finishUsingItem} whenever
 * it is not the same instance as the used stack. CreativeCore 2.14.x wraps that call and returns
 * the used stack (already emptied by the consumption) instead of the remainder, so the bottle
 * silently disappears while the drink itself is still applied. This guard re-applies the
 * remainder in exactly that situation and does nothing when the vanilla path already worked.</p>
 */
@Mixin(LivingEntity.class)
abstract class UseRemainderMixin {
    @Unique
    private ItemStack survivalElements$usedStack = ItemStack.EMPTY;
    @Unique
    private InteractionHand survivalElements$usedHand = InteractionHand.MAIN_HAND;
    @Unique
    private @Nullable UseRemainder survivalElements$useRemainder;

    @Inject(method = "completeUsingItem", at = @At("HEAD"))
    private void survivalElements$captureUseRemainder(CallbackInfo ci) {
        survivalElements$useRemainder = null;
        survivalElements$usedStack = ItemStack.EMPTY;
        LivingEntity self = (LivingEntity) (Object) this;
        if (!self.isUsingItem()) {
            return;
        }
        ItemStack used = self.getUseItem();
        UseRemainder remainder = used.get(DataComponents.USE_REMAINDER);
        if (remainder == null) {
            return;
        }
        survivalElements$useRemainder = remainder;
        survivalElements$usedStack = used;
        survivalElements$usedHand = self.getUsedItemHand();
    }

    @Inject(method = "completeUsingItem", at = @At("RETURN"))
    private void survivalElements$restoreUseRemainder(CallbackInfo ci) {
        UseRemainder remainder = survivalElements$useRemainder;
        ItemStack used = survivalElements$usedStack;
        InteractionHand hand = survivalElements$usedHand;
        survivalElements$useRemainder = null;
        survivalElements$usedStack = ItemStack.EMPTY;
        if (remainder == null) {
            return;
        }
        LivingEntity self = (LivingEntity) (Object) this;
        // Only when the item really was consumed and nothing else was put back in the hand.
        if (!used.isEmpty() || self.hasInfiniteMaterials() || !self.getItemInHand(hand).isEmpty()) {
            return;
        }
        ItemStack restored = remainder.convertInto().create();
        if (!restored.isEmpty()) {
            self.setItemInHand(hand, restored);
        }
    }
}
