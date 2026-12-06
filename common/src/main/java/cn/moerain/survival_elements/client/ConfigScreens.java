package cn.moerain.survival_elements.client;

import dev.architectury.event.events.client.ClientGuiEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;

/**
 * Adds a small entry point to the vanilla Options screen so the settings page is
 * reachable without Mod Menu or a mod-list UI. Mod Menu and NeoForge expose the
 * same screen through their own config hooks.
 */
public final class ConfigScreens {
    private ConfigScreens() {
    }

    public static void init() {
        ClientGuiEvent.INIT_POST.register((screen, access) -> {
            if (!(screen instanceof OptionsScreen) || screen.width < 240) {
                return;
            }
            Button button = Button.builder(Component.translatable("config.survival_elements.open"), pressed ->
                            Minecraft.getInstance().gui.setScreen(
                                    new SurvivalConfigScreen(screen, Minecraft.getInstance().options)))
                    .bounds(4, 4, 126, 20)
                    .build();
            access.addRenderableWidget(button);
        });
    }
}
