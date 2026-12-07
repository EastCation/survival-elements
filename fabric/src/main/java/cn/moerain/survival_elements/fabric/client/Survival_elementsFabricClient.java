package cn.moerain.survival_elements.fabric.client;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudSide;
import cn.moerain.survival_elements.client.ClimateHud;
import cn.moerain.survival_elements.client.ClimateToasts;
import cn.moerain.survival_elements.client.ClientToastHook;
import cn.moerain.survival_elements.client.ConfigScreens;
import cn.moerain.survival_elements.client.FoodFreshnessTooltip;
import cn.moerain.survival_elements.client.SanityEffects;
import cn.moerain.survival_elements.client.SoulEnchantingScreen;
import cn.moerain.survival_elements.enchanting.SurvivalContent;
import dev.architectury.registry.client.gui.MenuScreenRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.StatusBarHeightProvider;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class Survival_elementsFabricClient implements ClientModInitializer {
    private static final Identifier TEMPERATURE = Identifier.fromNamespaceAndPath(Survival_elements.MOD_ID, "temperature");
    private static final Identifier HUMIDITY = Identifier.fromNamespaceAndPath(Survival_elements.MOD_ID, "humidity");
    private static final Identifier SANITY_EFFECTS = Survival_elements.id("sanity_effects");

    @Override
    public void onInitializeClient() {
        ClientToastHook.set(ClimateToasts::show);
        MenuScreenRegistry.registerScreenFactory(SurvivalContent.SOUL_MENU.get(), SoulEnchantingScreen::new);
        ConfigScreens.init();
        FoodFreshnessTooltip.init();
        SanityEffects.init();
        HudElementRegistry.attachElementBefore(VanillaHudElements.HELD_ITEM_TOOLTIP, SANITY_EFFECTS,
                (graphics, delta) -> SanityEffects.extract(graphics));
        HudElementRegistry.attachElementBefore(VanillaHudElements.HELD_ITEM_TOOLTIP, TEMPERATURE,
                (graphics, delta) -> ClimateHud.extract(graphics, rowY(graphics), HudSide.LEFT));
        HudElementRegistry.attachElementBefore(VanillaHudElements.HELD_ITEM_TOOLTIP, HUMIDITY,
                (graphics, delta) -> ClimateHud.extract(graphics, rowY(graphics), HudSide.RIGHT));

        StatusBarHeightProvider height = player -> ClimateHud.height();
        HudStatusBarHeightRegistry.addLeft(TEMPERATURE, height);
        HudStatusBarHeightRegistry.addRight(HUMIDITY, height);
    }

    private static int rowY(GuiGraphicsExtractor graphics) {
        return graphics.guiHeight() - Math.max(HudStatusBarHeightRegistry.getHeight(TEMPERATURE),
                HudStatusBarHeightRegistry.getHeight(HUMIDITY)) + ClimateHud.height() - ClimateHud.ROW_HEIGHT;
    }
}
