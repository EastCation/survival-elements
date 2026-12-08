package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.Survival_elements;
import dev.architectury.platform.Platform;
import net.minecraft.client.gui.screens.Screen;
import org.jspecify.annotations.Nullable;

/**
 * Optional bridge to Iris. Iris is not a required dependency, so its screen is
 * constructed reflectively. Both the Fabric and NeoForge builds use the same
 * {@code net.irisshaders.iris.gui.screen.ShaderPackScreen} class.
 */
final class IrisCompat {
    private static final String SHADER_PACK_SCREEN =
            "net.irisshaders.iris.gui.screen.ShaderPackScreen";
    private static Boolean available;

    private IrisCompat() {
    }

    static boolean available() {
        if (available == null) {
            available = Platform.isModLoaded("iris") && hasClass(SHADER_PACK_SCREEN);
        }
        return available;
    }

    @Nullable
    static Screen shaderPackScreen(Screen parent) {
        if (!available()) {
            return null;
        }
        try {
            Class<?> type = Class.forName(SHADER_PACK_SCREEN);
            return (Screen) type.getConstructor(Screen.class).newInstance(parent);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            Survival_elements.LOGGER.warn("Could not open Iris' shader pack screen", error);
            return null;
        }
    }

    private static boolean hasClass(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ReflectiveOperationException | LinkageError error) {
            return false;
        }
    }
}
