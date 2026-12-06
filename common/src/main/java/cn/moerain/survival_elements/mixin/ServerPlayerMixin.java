package cn.moerain.survival_elements.mixin;

import cn.moerain.survival_elements.sanity.SanitySystem;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    @Inject(method = "stopSleepInBed", at = @At("HEAD"))
    private void survivalElements$finishSleeping(boolean resetSleepCounter, boolean updateSleepers, CallbackInfo ci) {
        SanitySystem.finishSleeping((ServerPlayer) (Object) this);
    }
}
