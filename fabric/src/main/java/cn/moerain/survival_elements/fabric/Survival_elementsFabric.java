package cn.moerain.survival_elements.fabric;

import cn.moerain.survival_elements.Survival_elements;
import net.fabricmc.api.ModInitializer;

public final class Survival_elementsFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        // This code runs as soon as Minecraft is in a mod-load-ready state.
        // However, some things (like resources) may still be uninitialized.
        // Proceed with mild caution.

        // Run our common setup.
        Survival_elements.init();
    }
}
