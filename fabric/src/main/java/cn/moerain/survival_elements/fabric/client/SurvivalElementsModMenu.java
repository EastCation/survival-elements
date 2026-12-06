package cn.moerain.survival_elements.fabric.client;

import cn.moerain.survival_elements.client.SurvivalConfigScreen;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;
import net.minecraft.client.Minecraft;

/**
 * Optional Mod Menu bridge. Fabric Loader only creates this class when Mod Menu
 * requests the {@code modmenu} entrypoint, so Mod Menu is not a hard dependency.
 */
public final class SurvivalElementsModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return parent -> new SurvivalConfigScreen(parent, Minecraft.getInstance().options);
    }
}
