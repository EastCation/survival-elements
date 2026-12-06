package cn.moerain.survival_elements.tree;

import cn.moerain.survival_elements.Survival_elements;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import dev.architectury.platform.Platform;
import net.minecraft.util.GsonHelper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * World-side settings for the Falling Trees module. Like the HUD settings this
 * file is shared by the integrated server and can also be edited on a dedicated
 * server, where it applies to every player.
 */
public final class FallingTreesConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().setStrictness(Strictness.STRICT).create();
    private static final Path FILE = Platform.getConfigFolder().resolve("survival-elements/falling_trees.json");

    private static boolean loaded;
    private static boolean enabled = true;
    private static boolean crushDamage = true;
    private static boolean chainReactions = true;
    private static boolean sneakDisables = true;
    private static boolean wetWood = true;

    private FallingTreesConfig() {
    }

    public static synchronized boolean enabled() {
        load();
        return enabled;
    }

    public static synchronized void setEnabled(boolean value) {
        load();
        if (enabled != value) {
            enabled = value;
            save();
        }
    }

    public static synchronized boolean crushDamage() {
        load();
        return crushDamage;
    }

    public static synchronized void setCrushDamage(boolean value) {
        load();
        if (crushDamage != value) {
            crushDamage = value;
            save();
        }
    }

    public static synchronized boolean chainReactions() {
        load();
        return chainReactions;
    }

    public static synchronized void setChainReactions(boolean value) {
        load();
        if (chainReactions != value) {
            chainReactions = value;
            save();
        }
    }

    public static synchronized boolean sneakDisables() {
        load();
        return sneakDisables;
    }

    public static synchronized void setSneakDisables(boolean value) {
        load();
        if (sneakDisables != value) {
            sneakDisables = value;
            save();
        }
    }

    public static synchronized boolean wetWood() {
        load();
        return wetWood;
    }

    public static synchronized void setWetWood(boolean value) {
        load();
        if (wetWood != value) {
            wetWood = value;
            save();
        }
    }

    private static void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        try {
            if (Files.notExists(FILE)) {
                save();
                return;
            }
            JsonObject root = GSON.fromJson(Files.readString(FILE), JsonObject.class);
            if (root == null) {
                return;
            }
            enabled = GsonHelper.getAsBoolean(root, "enabled", enabled);
            crushDamage = GsonHelper.getAsBoolean(root, "crush_damage", crushDamage);
            chainReactions = GsonHelper.getAsBoolean(root, "chain_reactions", chainReactions);
            sneakDisables = GsonHelper.getAsBoolean(root, "sneak_disables", sneakDisables);
            wetWood = GsonHelper.getAsBoolean(root, "wet_wood", wetWood);
        } catch (IOException | RuntimeException error) {
            Survival_elements.LOGGER.warn("Could not read Falling Trees settings {}, using defaults", FILE, error);
        }
    }

    private static void save() {
        try {
            JsonObject root = new JsonObject();
            root.addProperty("enabled", enabled);
            root.addProperty("crush_damage", crushDamage);
            root.addProperty("chain_reactions", chainReactions);
            root.addProperty("sneak_disables", sneakDisables);
            root.addProperty("wet_wood", wetWood);
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root) + "\n");
        } catch (IOException error) {
            Survival_elements.LOGGER.warn("Could not save Falling Trees settings {}", FILE, error);
        }
    }
}
