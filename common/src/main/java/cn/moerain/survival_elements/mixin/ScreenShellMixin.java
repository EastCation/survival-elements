package cn.moerain.survival_elements.mixin;

import cn.moerain.survival_elements.client.VanillaSettingsShell;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Adds the SE sidebar chrome on top of the vanilla option sub-screen
 * background. The vanilla screen keeps ownership of its own widgets.
 */
@Mixin(Screen.class)
abstract class ScreenShellMixin {
    @Inject(method = "extractBackground", at = @At("TAIL"))
    private void survivalElements$drawShellBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY,
                                                      float partialTick, CallbackInfo ci) {
        if ((Object) this instanceof OptionsSubScreen sub) {
            VanillaSettingsShell.drawBackground(sub, graphics);
        }
    }
}
