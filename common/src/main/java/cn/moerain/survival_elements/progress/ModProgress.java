package cn.moerain.survival_elements.progress;

import cn.moerain.survival_elements.Survival_elements;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * Awards the code-driven Survival Elements advancements. Most entries use
 * vanilla triggers, but the ice cellar, falling trees and soul enchanting are
 * gameplay events without a matching vanilla criterion.
 */
public final class ModProgress {
    public static final String ICE_CELLAR = "ice_cellar";
    public static final String FALLING_TREE = "falling_tree";
    public static final String SOUL_ENCHANT = "soul_enchant";

    private ModProgress() {
    }

    public static void award(ServerPlayer player, String name) {
        MinecraftServer server = player.level().getServer();
        if (server == null) {
            return;
        }
        AdvancementHolder advancement = server.getAdvancements()
                .get(Survival_elements.id("progress/" + name));
        if (advancement != null) {
            // Every code-driven advancement exposes a single "code" criterion
            // backed by minecraft:impossible in its JSON file.
            player.getAdvancements().award(advancement, "code");
        }
    }
}
