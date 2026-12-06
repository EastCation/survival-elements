package cn.moerain.survival_elements.mixin;

import com.mojang.math.Transformation;
import net.minecraft.world.entity.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/**
 * 26.3 exposes the Display transformation only through private setters. Falling
 * trees drives a rigid body every tick, so it needs the same entry point the
 * /summon command uses internally.
 */
@Mixin(Display.class)
public interface DisplayInvoker {
    @Invoker("setTransformation")
    void survivalElements$setTransformation(Transformation transformation);

    @Invoker("setTransformationInterpolationDuration")
    void survivalElements$setTransformationInterpolationDuration(int ticks);
}
