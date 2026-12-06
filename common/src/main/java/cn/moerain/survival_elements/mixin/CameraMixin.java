package cn.moerain.survival_elements.mixin;

import cn.moerain.survival_elements.client.TreeShakeClient;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Applies the Falling Trees impact shake to the camera rotation. */
@Mixin(Camera.class)
abstract class CameraMixin {
    @ModifyVariable(method = "setRotation", at = @At("HEAD"), ordinal = 0, argsOnly = true)
    private float survivalElements$shakeYaw(float yaw) {
        return yaw + TreeShakeClient.yawOffset();
    }

    @ModifyVariable(method = "setRotation", at = @At("HEAD"), ordinal = 1, argsOnly = true)
    private float survivalElements$shakePitch(float pitch) {
        return Mth.clamp(pitch + TreeShakeClient.pitchOffset(), -90.0f, 90.0f);
    }
}
