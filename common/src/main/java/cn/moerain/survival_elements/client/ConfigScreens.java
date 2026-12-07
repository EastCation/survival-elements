package cn.moerain.survival_elements.client;

import dev.architectury.event.CompoundEventResult;
import dev.architectury.event.events.client.ClientGuiEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

/**
 * Routes the vanilla Options screen through the Survival Elements settings
 * shell. The vanilla sub-screens (video, sound, controls, language, ...) are
 * still the real screens; when the "restyled sub-screens" option is enabled
 * they are hosted inside the SE shell, otherwise they open untouched.
 */
public final class ConfigScreens {
    private static boolean initialized;

    private ConfigScreens() {
    }

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        ClientGuiEvent.SET_SCREEN.register(screen -> {
            if (screen == null || screen.getClass() != OptionsScreen.class) {
                return CompoundEventResult.pass();
            }
            Minecraft minecraft = Minecraft.getInstance();
            Screen lastScreen = ((OptionsScreen) screen).getLastScreen();
            return CompoundEventResult.interruptTrue(
                    new SurvivalConfigScreen(lastScreen, minecraft.options));
        });

        ClientGuiEvent.INIT_POST.register((screen, access) -> {
            if (!(screen instanceof OptionsSubScreen)) {
                return;
            }
            if (!VanillaSettingsShell.enabled()) {
                return;
            }
            Button back = Button.builder(
                            Component.translatable("screen.survival_elements.config.subpage.back"),
                            button -> screen.onClose())
                    .bounds(10, 10, 82, 20)
                    .tooltip(Tooltip.create(
                            Component.translatable("screen.survival_elements.config.subpage.back.tooltip")))
                    .build();
            access.addRenderableWidget(back);
        });
    }
}
