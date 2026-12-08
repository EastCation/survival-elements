package cn.moerain.survival_elements.fabric.client;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.client.ClimateHud;
import cn.moerain.survival_elements.client.ClimateToasts;
import cn.moerain.survival_elements.client.ClientToastHook;
import cn.moerain.survival_elements.client.SurvivalSettings;
import cn.moerain.survival_elements.client.FoodFreshnessTooltip;
import cn.moerain.survival_elements.client.SanityEffects;
import cn.moerain.survival_elements.client.SoulEnchantingScreen;
import cn.moerain.survival_elements.client.StructurePromptScreen;
import cn.moerain.survival_elements.climate.StructureDraftHook;
import cn.moerain.survival_elements.climate.StructurePromptHook;
import cn.moerain.survival_elements.enchanting.SurvivalContent;
import dev.architectury.event.events.client.ClientTickEvent;
import dev.architectury.registry.client.gui.MenuScreenRegistry;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudStatusBarHeightRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.StatusBarHeightProvider;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;

public final class Survival_elementsFabricClient implements ClientModInitializer {
    private static final Identifier CLIMATE = Identifier.fromNamespaceAndPath(Survival_elements.MOD_ID, "climate");
    private static final Identifier SANITY_EFFECTS = Survival_elements.id("sanity_effects");

    @Override
    public void onInitializeClient() {
        ClientToastHook.set(ClimateToasts::show);
        StructurePromptHook.set(StructurePromptScreen::open);
        StructureDraftHook.set(SanityEffects::draft);
        ClientTickEvent.CLIENT_POST.register(client -> StructurePromptScreen.tickQueue());
        MenuScreenRegistry.registerScreenFactory(SurvivalContent.SOUL_MENU.get(), SoulEnchantingScreen::new);
        SurvivalSettings.register();
        FoodFreshnessTooltip.init();
        SanityEffects.init();
        HudElementRegistry.attachElementBefore(VanillaHudElements.HELD_ITEM_TOOLTIP, SANITY_EFFECTS,
                (graphics, delta) -> SanityEffects.extract(graphics));
        HudElementRegistry.attachElementBefore(VanillaHudElements.HELD_ITEM_TOOLTIP, CLIMATE,
                (graphics, delta) -> ClimateHud.extract(graphics,
                        graphics.guiHeight() - HudStatusBarHeightRegistry.getHeight(CLIMATE)));

        StatusBarHeightProvider height = player -> ClimateHud.height();
        HudStatusBarHeightRegistry.addLeft(CLIMATE, height);
        HudStatusBarHeightRegistry.addRight(CLIMATE, height);
    }
}
