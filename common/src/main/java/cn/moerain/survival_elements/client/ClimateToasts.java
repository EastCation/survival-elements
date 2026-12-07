package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.climate.ClimateNotice;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;

public final class ClimateToasts {
    private static final SystemToast.SystemToastId ID = new SystemToast.SystemToastId(5_000L);

    private ClimateToasts() {
    }

    public static void show(ClimateNotice notice) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui == null) {
            return;
        }
        SystemToast.add(minecraft.gui.toastManager(), ID, notice.title(), notice.message());
    }
}
