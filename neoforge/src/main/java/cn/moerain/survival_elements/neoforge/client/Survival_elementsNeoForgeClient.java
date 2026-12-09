package cn.moerain.survival_elements.neoforge.client;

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
import cn.moerain.celestia.setting.client.CelestiaSettingsScreen;
import cn.moerain.survival_elements.enchanting.SoulEnchantingMenu;
import cn.moerain.survival_elements.enchanting.SurvivalContent;
import dev.architectury.event.events.client.ClientTickEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.Hud;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.registries.DeferredClientRegister;

@Mod(value = Survival_elements.MOD_ID, dist = Dist.CLIENT)
public final class Survival_elementsNeoForgeClient {
    public Survival_elementsNeoForgeClient(IEventBus modBus, ModContainer container) {
        ClientToastHook.set(ClimateToasts::show);
        StructurePromptHook.set(StructurePromptScreen::open);
        StructureDraftHook.set(SanityEffects::draft);
        ClientTickEvent.CLIENT_POST.register(client -> StructurePromptScreen.tickQueue());
        modBus.addListener(this::registerHud);
        registerScreens(modBus);
        IConfigScreenFactory config = (modContainer, parent) ->
                CelestiaSettingsScreen.createScreen(parent);
        container.registerExtensionPoint(IConfigScreenFactory.class, config);
        SurvivalSettings.register();
        FoodFreshnessTooltip.init();
        SanityEffects.init();
    }

    private void registerScreens(IEventBus modBus) {
        DeferredClientRegister.MenuScreen menuScreens =
                new DeferredClientRegister.MenuScreen(Survival_elements.MOD_ID);
        // Architectury's deferred holders are only bound once the registry is
        // frozen, which happens after mod construction. Build the holder from
        // the registry key instead so registering the screen does not need the
        // menu type instance yet.
        Holder<MenuType<?>> menu = net.neoforged.neoforge.registries.DeferredHolder.create(
                Registries.MENU, SurvivalContent.SOUL_MENU.getId());
        MenuScreens.ScreenConstructor<SoulEnchantingMenu, SoulEnchantingScreen> constructor =
                SoulEnchantingScreen::new;
        menuScreens.register(menu, () -> constructor);
        menuScreens.register(modBus);
    }

    private void registerHud(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.AIR_LEVEL, Identifier.fromNamespaceAndPath(Survival_elements.MOD_ID, "climate"),
                graphics -> extractClimate(graphics));
    }

    private static void extractClimate(GuiGraphicsExtractor graphics) {
        SanityEffects.extract(graphics);
        Hud hud = Minecraft.getInstance().gui.hud;
        int rowHeight = ClimateHud.height();
        int bottomTop = graphics.guiHeight() - Math.max(hud.leftHeight, hud.rightHeight);
        ClimateHud.extract(graphics, bottomTop);
        if (rowHeight == 0) {
            return;
        }
        int height = Math.max(hud.leftHeight, hud.rightHeight) + rowHeight;
        hud.leftHeight = height;
        hud.rightHeight = height;
    }
}
