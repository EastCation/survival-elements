package cn.moerain.survival_elements;

import cn.moerain.survival_elements.addon.AddonLoader;
import cn.moerain.survival_elements.climate.ClimateContent;
import cn.moerain.survival_elements.climate.ClimateSystem;
import cn.moerain.survival_elements.climate.ColdStorage;
import cn.moerain.survival_elements.climate.Greenhouse;
import cn.moerain.survival_elements.climate.StructurePrompts;
import cn.moerain.survival_elements.climate.StructureRegistry;
import cn.moerain.survival_elements.enchanting.SurvivalContent;
import cn.moerain.survival_elements.food.FoodSpoilageSystem;
import cn.moerain.survival_elements.food.SpoilageContent;
import cn.moerain.survival_elements.luck.LuckSystem;
import cn.moerain.survival_elements.sanity.SanitySystem;
import cn.moerain.survival_elements.tree.FallingTrees;
import cn.moerain.survival_elements.tree.TreeContent;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;

public final class Survival_elements {
    public static final String MOD_ID = "survival_elements";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    public static void init() {
        SurvivalContent.init();
        ClimateContent.init();
        SpoilageContent.init();
        AddonLoader.init();
        ClimateSystem.init();
        ColdStorage.init();
        StructureRegistry.init();
        StructurePrompts.init();
        Greenhouse.init();
        FoodSpoilageSystem.init();
        SanitySystem.init();
        LuckSystem.init();
        TreeContent.init();
        FallingTrees.init();
    }
}
