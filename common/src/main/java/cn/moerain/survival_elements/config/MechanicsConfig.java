package cn.moerain.survival_elements.config;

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
 * World-side switches for the Survival Elements gameplay modules. Like the
 * Falling Trees settings this file is shared by the integrated server and can
 * also be edited on a dedicated server, where it applies to every player.
 *
 * <p>Each module checks its switch at runtime, so the settings screen can turn
 * a mechanic off without restarting the game.</p>
 */
public final class MechanicsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().setStrictness(Strictness.STRICT).create();
    private static final Path FILE = Platform.getConfigFolder().resolve("survival-elements/mechanics.json");

    private static boolean loaded;
    private static boolean foodSpoilage = true;
    private static boolean temperature = true;
    private static boolean iceCellar = true;
    private static boolean greenhouse = true;
    private static boolean coldStorage = true;
    private static boolean sanity = true;
    private static boolean luck = true;

    private MechanicsConfig() {
    }

    public static synchronized boolean foodSpoilage() {
        load();
        return foodSpoilage;
    }

    public static synchronized void setFoodSpoilage(boolean value) {
        load();
        if (foodSpoilage != value) {
            foodSpoilage = value;
            save();
        }
    }

    public static synchronized boolean temperature() {
        load();
        return temperature;
    }

    public static synchronized void setTemperature(boolean value) {
        load();
        if (temperature != value) {
            temperature = value;
            save();
        }
    }

    public static synchronized boolean iceCellar() {
        load();
        return iceCellar;
    }

    public static synchronized void setIceCellar(boolean value) {
        load();
        if (iceCellar != value) {
            iceCellar = value;
            save();
        }
    }

    public static synchronized boolean greenhouse() {
        load();
        return greenhouse;
    }

    public static synchronized void setGreenhouse(boolean value) {
        load();
        if (greenhouse != value) {
            greenhouse = value;
            save();
        }
    }

    public static synchronized boolean coldStorage() {
        load();
        return coldStorage;
    }

    public static synchronized void setColdStorage(boolean value) {
        load();
        if (coldStorage != value) {
            coldStorage = value;
            save();
        }
    }

    public static synchronized boolean sanity() {
        load();
        return sanity;
    }

    public static synchronized void setSanity(boolean value) {
        load();
        if (sanity != value) {
            sanity = value;
            save();
        }
    }

    public static synchronized boolean luck() {
        load();
        return luck;
    }

    public static synchronized void setLuck(boolean value) {
        load();
        if (luck != value) {
            luck = value;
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
            foodSpoilage = GsonHelper.getAsBoolean(root, "food_spoilage", foodSpoilage);
            temperature = GsonHelper.getAsBoolean(root, "temperature", temperature);
            iceCellar = GsonHelper.getAsBoolean(root, "ice_cellar", iceCellar);
            greenhouse = GsonHelper.getAsBoolean(root, "greenhouse", greenhouse);
            coldStorage = GsonHelper.getAsBoolean(root, "cold_storage", coldStorage);
            sanity = GsonHelper.getAsBoolean(root, "sanity", sanity);
            luck = GsonHelper.getAsBoolean(root, "luck", luck);
        } catch (IOException | RuntimeException error) {
            Survival_elements.LOGGER.warn("Could not read mechanics settings {}, using defaults", FILE, error);
        }
    }

    private static void save() {
        try {
            JsonObject root = new JsonObject();
            root.addProperty("food_spoilage", foodSpoilage);
            root.addProperty("temperature", temperature);
            root.addProperty("ice_cellar", iceCellar);
            root.addProperty("greenhouse", greenhouse);
            root.addProperty("cold_storage", coldStorage);
            root.addProperty("sanity", sanity);
            root.addProperty("luck", luck);
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root) + "\n");
        } catch (IOException error) {
            Survival_elements.LOGGER.warn("Could not save mechanics settings {}", FILE, error);
        }
    }
}
