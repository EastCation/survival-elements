package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.addon.AddonLoader;
import cn.moerain.survival_elements.addon.AddonLoader.AddonInfo;
import cn.moerain.survival_elements.tree.FallingTreesConfig;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Vanilla-styled settings page shared by Mod Menu, NeoForge's mod list and any
 * other mod that opens a config screen. Extending {@link OptionsSubScreen} keeps
 * the header, scrollable option list and Done button identical to vanilla.
 */
public final class SurvivalConfigScreen extends OptionsSubScreen {
    public SurvivalConfigScreen(Screen lastScreen, Options options) {
        super(lastScreen, options, Component.translatable("screen.survival_elements.config"));
    }

    @Override
    protected void addOptions() {
        list.addHeader(Component.translatable("config.survival_elements.hud"));
        list.addBig(OptionInstance.createBoolean("config.survival_elements.compatibility_mode",
                OptionInstance.cachedConstantTooltip(
                        Component.translatable("config.survival_elements.compatibility_mode.tooltip")),
                HudConfig.compatibilityMode(), HudConfig::setCompatibilityMode));
        list.addBig(toggle("config.survival_elements.show_temperature",
                HudConfig.showTemperature(), HudConfig::setShowTemperature));
        list.addBig(toggle("config.survival_elements.show_humidity",
                HudConfig.showHumidity(), HudConfig::setShowHumidity));
        list.addBig(toggle("config.survival_elements.show_sanity",
                HudConfig.showSanity(), HudConfig::setShowSanity));
        list.addBig(toggle("config.survival_elements.show_luck",
                HudConfig.showLuck(), HudConfig::setShowLuck));

        list.addHeader(Component.translatable("config.survival_elements.falling_trees"));
        list.addBig(toggle("config.survival_elements.falling_trees.enabled",
                FallingTreesConfig.enabled(), FallingTreesConfig::setEnabled));
        list.addBig(toggle("config.survival_elements.falling_trees.crush_damage",
                FallingTreesConfig.crushDamage(), FallingTreesConfig::setCrushDamage));
        list.addBig(toggle("config.survival_elements.falling_trees.chain_reactions",
                FallingTreesConfig.chainReactions(), FallingTreesConfig::setChainReactions));
        list.addBig(toggle("config.survival_elements.falling_trees.sneak_disables",
                FallingTreesConfig.sneakDisables(), FallingTreesConfig::setSneakDisables));
        list.addBig(toggle("config.survival_elements.falling_trees.wet_wood",
                FallingTreesConfig.wetWood(), FallingTreesConfig::setWetWood));

        list.addHeader(Component.translatable("config.survival_elements.addons"));
        List<AddonInfo> addons = AddonLoader.addons();
        if (addons.isEmpty()) {
            Button empty = Button.builder(Component.translatable("config.survival_elements.no_addons"), button -> {
            }).tooltip(Tooltip.create(Component.translatable("config.survival_elements.addon_hint"))).build();
            empty.active = false;
            list.addBig(empty);
            return;
        }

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

    private static OptionInstance<Boolean> toggle(String key, boolean initial,
                                                  OptionInstance.ValueUpdateListener<Boolean> listener) {
        return OptionInstance.createBoolean(key, initial, listener);
    }

    private static Component label(AddonInfo addon, boolean enabled) {
        Component status = Component.translatable(enabled
                ? "config.survival_elements.enabled"
                : "config.survival_elements.disabled");
        return Component.translatable("config.survival_elements.addon_button",
                addon.name(), addon.version(), status);
    }
}
