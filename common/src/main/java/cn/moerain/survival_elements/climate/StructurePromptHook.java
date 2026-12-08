package cn.moerain.survival_elements.climate;

import java.util.function.Consumer;

/**
 * Keeps the shared network handler free of client-only screen classes, just
 * like {@code ClientToastHook} does for notices.
 */
public final class StructurePromptHook {
    private static Consumer<StructurePrompt> handler = prompt -> {
    };

    private StructurePromptHook() {
    }

    public static void set(Consumer<StructurePrompt> consumer) {
        handler = consumer;
    }

    public static void show(StructurePrompt prompt) {
        handler.accept(prompt);
    }
}
