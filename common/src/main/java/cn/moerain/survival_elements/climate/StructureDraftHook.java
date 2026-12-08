package cn.moerain.survival_elements.climate;

/** Keeps the shared network handler independent from client rendering. */
public final class StructureDraftHook {
    private static Runnable handler = () -> {
    };

    private StructureDraftHook() {
    }

    public static void set(Runnable runnable) {
        handler = runnable;
    }

    public static void show() {
        handler.run();
    }
}
