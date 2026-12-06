package cn.moerain.survival_elements.climate;

import org.jspecify.annotations.Nullable;

public interface PlayerClimate {
    @Nullable ClimateState survivalElements$getClimate();

    void survivalElements$setClimate(ClimateState climate);
}
