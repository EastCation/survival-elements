package cn.moerain.survival_elements.mixin;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.climate.ClimateState;
import cn.moerain.survival_elements.climate.PlayerClimate;
import cn.moerain.survival_elements.sanity.PlayerSanity;
import cn.moerain.survival_elements.sanity.SanityState;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
abstract class PlayerClimateMixin implements PlayerClimate, PlayerSanity {
    @Unique
    private static final String SANITY_KEY = "survival_elements_sanity";
    @Unique
    private @Nullable ClimateState survivalElements$climate;
    @Unique
    private final SanityState survivalElements$sanity = new SanityState();

    @Override
    public SanityState survivalElements$sanity() {
        return survivalElements$sanity;
    }

    @Override
    public @Nullable ClimateState survivalElements$getClimate() {
        return survivalElements$climate;
    }

    @Override
    public void survivalElements$setClimate(ClimateState climate) {
        survivalElements$climate = climate;
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void survivalElements$readAttributes(ValueInput input, CallbackInfo ci) {
        survivalElements$climate = input.read(Survival_elements.MOD_ID, ClimateState.CODEC)
                .orElse(ClimateState.DEFAULT);
        survivalElements$sanity.setValue(input.getFloatOr(SANITY_KEY, SanityState.DEFAULT));
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void survivalElements$writeAttributes(ValueOutput output, CallbackInfo ci) {
        if (survivalElements$climate != null) {
            output.store(Survival_elements.MOD_ID, ClimateState.CODEC, survivalElements$climate);
        }
        output.putFloat(SANITY_KEY, survivalElements$sanity.value());
    }
}
