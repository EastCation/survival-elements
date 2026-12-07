package cn.moerain.survival_elements.neoforge.client;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudSide;
import cn.moerain.survival_elements.client.ClimateHud;
import cn.moerain.survival_elements.client.ClimateToasts;
import cn.moerain.survival_elements.client.ClientToastHook;
import cn.moerain.survival_elements.client.ConfigScreens;
import cn.moerain.survival_elements.client.FoodFreshnessTooltip;
import cn.moerain.survival_elements.client.SanityEffects;
import cn.moerain.survival_elements.client.SoulEnchantingScreen;
import cn.moerain.survival_elements.client.SurvivalConfigScreen;
import cn.moerain.survival_elements.enchanting.SurvivalContent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

@Mod(value = Survival_elements.MOD_ID, dist = Dist.CLIENT)
public final class Survival_elementsNeoForgeClient {
    public Survival_elementsNeoForgeClient(IEventBus modBus, ModContainer container) {
        ClientToastHook.set(ClimateToasts::show);
        modBus.addListener(this::registerHud);
        modBus.addListener(this::registerScreens);
        IConfigScreenFactory config = (modContainer, parent) ->
                new SurvivalConfigScreen(parent, Minecraft.getInstance().options);
        container.registerExtensionPoint(IConfigScreenFactory.class, config);
        ConfigScreens.init();
        FoodFreshnessTooltip.init();
        SanityEffects.init();
    }

    private void registerScreens(RegisterMenuScreensEvent event) {
        event.register(SurvivalContent.SOUL_MENU.get(), SoulEnchantingScreen::new);
    }

    private void registerHud(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, Identifier.fromNamespaceAndPath(Survival_elements.MOD_ID, "climate"),
                (graphics, delta) -> extractClimate(graphics));
    }

    private static void extractClimate(GuiGraphicsExtractor graphics) {
        SanityEffects.extract(graphics);
        int rowHeight = ClimateHud.height();
        if (rowHeight == 0) {
            return;
        }

        Hud hud = Minecraft.getInstance().gui.hud;
        int height = Math.max(hud.leftHeight, hud.rightHeight) + rowHeight;
        int y = graphics.guiHeight() - height + 10 + rowHeight - ClimateHud.ROW_HEIGHT;
        ClimateHud.extract(graphics, y, HudSide.LEFT);
        ClimateHud.extract(graphics, y, HudSide.RIGHT);
        hud.leftHeight = height;
        hud.rightHeight = height;
    }
}
