package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.addon.AddonLoader;
import cn.moerain.survival_elements.addon.AddonLoader.AddonInfo;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.util.List;

/** Add-on list shown from the “manage add-ons” entry. */
public final class AddonConfigScreen extends OptionsSubScreen {
    public AddonConfigScreen(Screen lastScreen, Options options) {
        super(lastScreen, options, Component.translatable("screen.survival_elements.addons.title"));
    }

    @Override
    protected void addOptions() {
        list.addHeader(Component.translatable("config.survival_elements.addons"));
        List<AddonInfo> addons = AddonLoader.addons();
        if (addons.isEmpty()) {
            Button empty = Button.builder(Component.translatable("config.survival_elements.no_addons"), button -> {
            }).tooltip(Tooltip.create(Component.translatable("config.survival_elements.addon_hint"))).build();
            empty.active = false;
            list.addBig(empty);
        } else {
            for (AddonInfo addon : addons) {
                boolean[] enabled = {addon.enabled()};
                Button button = Button.builder(label(addon, enabled[0]), pressed -> {
                    enabled[0] = !enabled[0];
                    AddonLoader.setAddonEnabled(addon.id(), enabled[0]);
                    pressed.setMessage(label(addon, enabled[0]));
                }).tooltip(Tooltip.create(Component.translatable("config.survival_elements.addon_restart"))).build();
                list.addBig(button);
            }
        }

        list.addBig(Button.builder(Component.translatable("screen.survival_elements.addons.open_folder"),
                        button -> openFolder())
                .tooltip(Tooltip.create(Component.translatable("screen.survival_elements.addons.open_folder.tooltip")))
                .build());
        list.addBig(Button.builder(Component.translatable("screen.survival_elements.addons.docs"),
                        button -> clickUrlAction(minecraft, this,
                                URI.create("https://docs.moerain.cn/survival-elements/addons.html")))
                .tooltip(Tooltip.create(Component.translatable("screen.survival_elements.addons.docs.tooltip")))
                .build());
    }

    private static Component label(AddonInfo addon, boolean enabled) {
        Component status = Component.translatable(enabled
                ? "config.survival_elements.enabled"
                : "config.survival_elements.disabled");
        return Component.translatable("config.survival_elements.addon_button",
                addon.name(), addon.version(), status);
    }

    private static void openFolder() {
        try {
            Desktop.getDesktop().open(AddonLoader.directory().toFile());
        } catch (IOException | UnsupportedOperationException error) {
            Survival_elements.LOGGER.warn("Could not open the SE add-on folder", error);
        }
    }
}
