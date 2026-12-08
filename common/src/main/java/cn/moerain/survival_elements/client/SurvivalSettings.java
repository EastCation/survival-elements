package cn.moerain.survival_elements.client;

import cn.moerain.celestia.setting.CelestiaSettingScreen;
import cn.moerain.celestia.setting.api.SettingsContent;
import cn.moerain.celestia.setting.api.SettingsRegistry;
import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.addon.AddonLoader;
import cn.moerain.survival_elements.client.store.StoreScreen;
import cn.moerain.survival_elements.config.MechanicsConfig;
import cn.moerain.survival_elements.tree.FallingTreesConfig;
import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.util.List;

/**
 * Registers Survival Elements' own pages in the shared Celestia settings
 * screen. The vanilla options and advanced graphics pages are provided by
 * Celestia itself.
 */
public final class SurvivalSettings {
    private SurvivalSettings() {
    }

    public static void register() {
        CelestiaSettingScreen.initClient();
        SettingsRegistry registry = SettingsRegistry.get();

        registry.register(category("appearance", 10, SurvivalSettings::buildAppearance));
        registry.register(category("gameplay", 20, SurvivalSettings::buildGameplay));
        registry.register(category("other", 50, SurvivalSettings::buildOther));

        if (System.getenv("SE_STORE_DEBUG") != null
                || Boolean.getBoolean("survival_elements.debugStore")) {
            String mode = System.getenv().getOrDefault("SE_STORE_DEBUG", "");
            boolean[] opened = {false};
            dev.architectury.event.events.client.ClientTickEvent.CLIENT_POST.register(client -> {
                if (opened[0]
                        || !(client.gui.screen() instanceof net.minecraft.client.gui.screens.TitleScreen)) {
                    return;
                }
                cn.moerain.survival_elements.client.store.StoreModel.Index cached =
                        cn.moerain.survival_elements.client.store.StoreClient.cachedIndex();
                if (cached == null || cached.packages().isEmpty()) {
                    return;
                }
                opened[0] = true;
                if ("detail".equals(mode)) {
                    client.gui.setScreen(new cn.moerain.survival_elements.client.store.StoreDetailScreen(
                            null, cached.packages().get(0), cached));
                } else {
                    client.gui.setScreen(StoreScreen.open(null));
                }
            });
        }
    }

    private static cn.moerain.celestia.setting.api.SettingsCategory category(
            String id, int order,
            java.util.function.Consumer<SettingsContent> content) {
        String key = "screen.survival_elements.config.category." + id;
        return cn.moerain.celestia.setting.api.SettingsCategory.builder(
                        "survival_elements:" + id)
                .title(key)
                .tooltip(key + ".tooltip")
                .order(order)
                .content(content)
                .build();
    }

    private static void buildAppearance(SettingsContent content) {
        content.section("screen.survival_elements.config.section.hud");

        content.cycle("screen.survival_elements.config.hud_mode", new Boolean[]{false, true},
                HudConfig.compatibilityMode(),
                value -> Component.translatable(value
                        ? "screen.survival_elements.config.hud_mode.compatible"
                        : "screen.survival_elements.config.hud_mode.full"),
                HudConfig::setCompatibilityMode);
        content.cycle("screen.survival_elements.config.position", HudConfig.Position.values(),
                HudConfig.position(), value -> Component.translatable(
                        "screen.survival_elements.config.position." + value.name().toLowerCase()),
                HudConfig::setPosition);
        content.cycle("screen.survival_elements.config.layout", HudConfig.Layout.values(),
                HudConfig.layout(), value -> Component.translatable(
                        "screen.survival_elements.config.layout." + value.name().toLowerCase()),
                HudConfig::setLayout);
        content.cycle("screen.survival_elements.config.columns", new Integer[]{1, 2, 3, 4},
                HudConfig.columns(), value -> Component.literal(Integer.toString(value)),
                HudConfig::setColumns);
        content.toggle("screen.survival_elements.config.hunger_blink", HudConfig.hungerBlink(),
                HudConfig::setHungerBlink);

        content.custom(58, SurvivalSettings::drawPreview);

        content.section("screen.survival_elements.config.section.effects");
        content.toggle("screen.survival_elements.config.sanity_effects", HudConfig.sanityEffects(),
                HudConfig::setSanityEffects);
        content.toggle("screen.survival_elements.config.cellar_wind", HudConfig.cellarWind(),
                HudConfig::setCellarWind);
        content.toggle("screen.survival_elements.config.freezing_effect", HudConfig.freezingEffect(),
                HudConfig::setFreezingEffect);
        content.toggle("screen.survival_elements.config.heat_effect", HudConfig.heatEffect(),
                HudConfig::setHeatEffect);

        content.section("screen.survival_elements.config.section.visual");
        content.toggle("screen.survival_elements.config.show_temperature", HudConfig.showTemperature(),
                HudConfig::setShowTemperature);
        content.toggle("screen.survival_elements.config.show_humidity", HudConfig.showHumidity(),
                HudConfig::setShowHumidity);
        content.toggle("screen.survival_elements.config.show_sanity", HudConfig.showSanity(),
                HudConfig::setShowSanity);
        content.toggle("screen.survival_elements.config.show_luck", HudConfig.showLuck(),
                HudConfig::setShowLuck);
    }

    private static void buildGameplay(SettingsContent content) {
        content.section("screen.survival_elements.config.section.mechanics");
        content.toggle("screen.survival_elements.config.mechanic.food_spoilage",
                MechanicsConfig.foodSpoilage(), MechanicsConfig::setFoodSpoilage);
        content.toggle("screen.survival_elements.config.mechanic.temperature",
                MechanicsConfig.temperature(), MechanicsConfig::setTemperature);
        content.toggle("screen.survival_elements.config.mechanic.ice_cellar",
                MechanicsConfig.iceCellar(), MechanicsConfig::setIceCellar);
        content.toggle("screen.survival_elements.config.mechanic.cold_storage",
                MechanicsConfig.coldStorage(), MechanicsConfig::setColdStorage);
        content.toggle("screen.survival_elements.config.mechanic.sanity",
                MechanicsConfig.sanity(), MechanicsConfig::setSanity);
        content.toggle("screen.survival_elements.config.mechanic.luck",
                MechanicsConfig.luck(), MechanicsConfig::setLuck);

        content.section("screen.survival_elements.config.section.falling_trees");
        content.toggle("config.survival_elements.falling_trees.enabled",
                FallingTreesConfig.enabled(), FallingTreesConfig::setEnabled);
        content.toggle("config.survival_elements.falling_trees.crush_damage",
                FallingTreesConfig.crushDamage(), FallingTreesConfig::setCrushDamage);
        content.toggle("config.survival_elements.falling_trees.chain_reactions",
                FallingTreesConfig.chainReactions(), FallingTreesConfig::setChainReactions);
        content.toggle("config.survival_elements.falling_trees.sneak_disables",
                FallingTreesConfig.sneakDisables(), FallingTreesConfig::setSneakDisables);
        content.toggle("config.survival_elements.falling_trees.wet_wood",
                FallingTreesConfig.wetWood(), FallingTreesConfig::setWetWood);
    }

    private static void buildOther(SettingsContent content) {
        content.section("screen.survival_elements.config.section.addons");
        content.action("screen.survival_elements.config.manage_addons",
                () -> content.open(new AddonConfigScreen(content.screen(), content.options())));
        content.action("screen.survival_elements.config.market",
                () -> content.open(StoreScreen.open(content.screen())));
        content.disabledAction("screen.survival_elements.config.modpack");
        content.action("screen.survival_elements.config.open_addons", SurvivalSettings::openAddonFolder);
        content.action("screen.survival_elements.config.addon_docs",
                () -> openUrl("https://docs.moerain.cn/survival-elements/addons.html"));

        content.newLine();
        content.section("screen.survival_elements.config.section.about");
        content.line(Component.translatable("screen.survival_elements.config.version",
                Platform.getMod(Survival_elements.MOD_ID).getVersion()), 0xFFC5CFE0);
        content.line(Component.literal("Minecraft 26.3 \u00B7 Fabric / NeoForge"), 0xFF8B98AA);
        content.newLine();
        content.action("screen.survival_elements.config.check_updates",
                () -> openUrl("https://github.com/EastCation/survival-elements/releases/latest"));
    }

    private static void drawPreview(GuiGraphicsExtractor graphics, int x, int y, int width) {
        int previewWidth = Math.min(224, width);
        graphics.fill(x - 4, y - 3, x + previewWidth + 4, y + 53, 0x55101820);
        graphics.fill(x - 4, y - 3, x + previewWidth + 4, y - 2, 0x556E7F96);
        int barWidth = Math.min(132, previewWidth - 26);
        int cursor = y + 5;
        Minecraft minecraft = Minecraft.getInstance();
        graphics.text(minecraft.font, Component.translatable("screen.survival_elements.config.preview"),
                x + 4, y - 14, 0xFF9FE7DF, false);
        if (HudConfig.showTemperature()) {
            drawMiniBar(graphics, x + 4, cursor, barWidth, 0.72f, 0xFF487854, "A");
            cursor += 12;
        }
        if (HudConfig.showSanity()) {
            drawMiniBar(graphics, x + 4, cursor, barWidth, 0.58f, 0xFF6E8E6A, "B");
            cursor += 12;
        }
        if (HudConfig.showHumidity()) {
            drawMiniBar(graphics, x + 4, cursor, barWidth, 0.44f, 0xFF306EAE, "C");
            cursor += 12;
        }
        if (!HudConfig.compatibilityMode()) {
            graphics.text(minecraft.font, Component.literal("\u2665\u2665\u2665\u2665\u2665\u2665\u2665\u2665\u2665\u2665"),
                    x + 6, cursor + 1, 0xFFC0392B, false);
        } else {
            graphics.text(minecraft.font, Component.literal("\u2026"),
                    x + 6, cursor + 1, 0xFF8B98AA, false);
        }
    }

    private static void drawMiniBar(GuiGraphicsExtractor graphics, int x, int y, int width, float fill,
                                    int color, String label) {
        graphics.text(Minecraft.getInstance().font, label, x, y, 0xFFC5CFE0, false);
        int start = x + 12;
        graphics.fill(start, y, start + width, y + 7, 0xCC181818);
        graphics.fill(start + 1, y + 1, start + 1 + Math.round((width - 2) * fill), y + 6, color);
    }

    private static void openAddonFolder() {
        try {
            Desktop.getDesktop().open(AddonLoader.directory().toFile());
        } catch (IOException | UnsupportedOperationException error) {
            Survival_elements.LOGGER.warn("Could not open the SE add-on folder", error);
        }
    }

    private static void openUrl(String url) {
        try {
            Desktop.getDesktop().browse(URI.create(url));
        } catch (IOException | UnsupportedOperationException error) {
            Survival_elements.LOGGER.warn("Could not open {}", url, error);
        }
    }
}
