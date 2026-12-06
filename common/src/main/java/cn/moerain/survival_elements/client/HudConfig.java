package cn.moerain.survival_elements.client;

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
 * Client HUD preferences. The file lives next to the add-on settings so a single
 * survival-elements folder contains everything a player may want to edit.
 */
public final class HudConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().setStrictness(Strictness.STRICT).create();
    private static final Path FILE = Platform.getConfigFolder().resolve("survival-elements/config.json");

    private static boolean loaded;
    private static boolean compatibilityMode;
    private static boolean showTemperature = true;
    private static boolean showHumidity = true;
    private static boolean showSanity = true;
    private static boolean showLuck = true;

    private HudConfig() {
    }

    /**
     * When enabled, SE leaves health, hunger, armor and oxygen to the vanilla HUD
     * (and to any mods that change it) instead of drawing its own rows.
     */
    public static synchronized boolean compatibilityMode() {
        load();
        return compatibilityMode;
    }

    public static synchronized void setCompatibilityMode(boolean value) {
        load();
        if (compatibilityMode != value) {
            compatibilityMode = value;
            save();
        }
    }

    public static synchronized boolean showTemperature() {
        load();
        return showTemperature;
    }

    public static synchronized void setShowTemperature(boolean value) {
        load();
        if (showTemperature != value) {
            showTemperature = value;
            save();
        }
    }

    public static synchronized boolean showHumidity() {
        load();
        return showHumidity;
    }

    public static synchronized void setShowHumidity(boolean value) {
        load();
        if (showHumidity != value) {
            showHumidity = value;
            save();
        }
    }

    public static synchronized boolean showSanity() {
        load();
        return showSanity;
    }

    public static synchronized void setShowSanity(boolean value) {
        load();
        if (showSanity != value) {
            showSanity = value;
            save();
        }
    }

    public static synchronized boolean showLuck() {
        load();
        return showLuck;
    }

    public static synchronized void setShowLuck(boolean value) {
        load();
        if (showLuck != value) {
            showLuck = value;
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
            compatibilityMode = GsonHelper.getAsBoolean(root, "compatibility_mode", compatibilityMode);
            showTemperature = GsonHelper.getAsBoolean(root, "show_temperature", showTemperature);
            showHumidity = GsonHelper.getAsBoolean(root, "show_humidity", showHumidity);
            showSanity = GsonHelper.getAsBoolean(root, "show_sanity", showSanity);
            showLuck = GsonHelper.getAsBoolean(root, "show_luck", showLuck);
        } catch (IOException | RuntimeException error) {
            Survival_elements.LOGGER.warn("Could not read SE HUD settings {}, using defaults", FILE, error);
        }
    }

    private static void save() {
        try {
            JsonObject root = new JsonObject();
            root.addProperty("compatibility_mode", compatibilityMode);
            root.addProperty("show_temperature", showTemperature);
            root.addProperty("show_humidity", showHumidity);
            root.addProperty("show_sanity", showSanity);
            root.addProperty("show_luck", showLuck);
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root) + "\n");
        } catch (IOException error) {
            Survival_elements.LOGGER.warn("Could not save SE HUD settings {}", FILE, error);
        }
    }
}
