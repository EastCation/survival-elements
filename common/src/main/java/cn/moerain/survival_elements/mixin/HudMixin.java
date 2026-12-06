package cn.moerain.survival_elements.mixin;

import cn.moerain.survival_elements.client.ClimateHud;
import net.minecraft.client.gui.Hud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The vanilla status icons sit at the same position as the SE bars. Hide the
 * four icons SE replaces, but keep running the surrounding status block so both
 * loaders can still reserve the correct height for the HUD rows.
 */
@Mixin(Hud.class)
abstract class HudMixin {
    @Inject(method = "extractHearts", at = @At("HEAD"), cancellable = true)
    private void survivalElements$hideHearts(CallbackInfo ci) {
        if (ClimateHud.replacesVanillaStats()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractArmor", at = @At("HEAD"), cancellable = true)
    private static void survivalElements$hideArmor(CallbackInfo ci) {
        if (ClimateHud.replacesVanillaStats()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractFood", at = @At("HEAD"), cancellable = true)
    private void survivalElements$hideFood(CallbackInfo ci) {
        if (ClimateHud.replacesVanillaStats()) {
            ci.cancel();
        }
    }

    @Inject(method = "extractAirBubbles", at = @At("HEAD"), cancellable = true)
    private void survivalElements$hideAir(CallbackInfo ci) {
        if (ClimateHud.replacesVanillaStats()) {
            ci.cancel();
        }
    }
}
