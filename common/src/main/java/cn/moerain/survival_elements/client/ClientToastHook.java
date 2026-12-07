package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.climate.ClimateNotice;

import java.util.function.Consumer;

/**
 * Keeps the shared network handler free of client-only classes. The client
 * initializer installs the real toast renderer before any notice is received.
 */
public final class ClientToastHook {
    private static Consumer<ClimateNotice> handler = notice -> {
    };

    private ClientToastHook() {
    }

    public static void set(Consumer<ClimateNotice> consumer) {
        handler = consumer;
    }

    public static void show(ClimateNotice notice) {
        handler.accept(notice);
    }
}
