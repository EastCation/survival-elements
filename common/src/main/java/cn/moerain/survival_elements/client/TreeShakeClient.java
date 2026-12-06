package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.tree.TreeShake;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;

/**
 * Client-only camera shake. The module does not schedule a tick task: the
 * remaining time is derived from the wall clock, so the offsets stay smooth on
 * frames that run faster than 20 Hz.
 */
public final class TreeShakeClient {
    private static long endMillis;
    private static long startMillis;
    private static long spanMillis;
    private static float strength;

    private TreeShakeClient() {
    }

    public static void accept(float intensity, int durationTicks) {
        if (intensity <= 0.0f || durationTicks <= 0) {
            return;
        }
        startMillis = Util.getMillis();
        spanMillis = durationTicks * 50L;
        endMillis = startMillis + spanMillis;
        // Two impacts close together should not make the second one weaker.
        strength = Math.max(strength * remainingFade(), intensity);
    }

    private static float remainingFade() {
        long left = endMillis - Util.getMillis();
        return spanMillis <= 0L || left <= 0L ? 0.0f : left / (float) spanMillis;
    }

    public static float yawOffset() {
        float fade = remainingFade();
        if (fade <= 0.0f) {
            return 0.0f;
        }
        float amplitude = strength * fade * fade;
        return Mth.sin(Util.getMillis() * 0.055f) * amplitude;
    }

    public static float pitchOffset() {
        float fade = remainingFade();
        if (fade <= 0.0f) {
            return 0.0f;
        }
        float amplitude = strength * fade * fade * 0.7f;
        return Mth.cos(Util.getMillis() * 0.073f) * amplitude;
    }
}
