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
import java.util.Locale;

/**
 * Client HUD preferences. The file lives next to the add-on settings so a single
 * survival-elements folder contains everything a player may want to edit.
 */
public final class HudConfig {
    public enum Position {
        TOP_LEFT,
        TOP_RIGHT,
        BOTTOM_LEFT,
        BOTTOM_RIGHT,
        ABOVE_HOTBAR;

        public boolean bottom() {
            return this == BOTTOM_LEFT || this == BOTTOM_RIGHT;
        }

        public boolean aboveHotbar() {
            return this == ABOVE_HOTBAR;
        }

        /** True when the layout uses the band above the vanilla hotbar. */
        public boolean reservesBottomSpace() {
            return bottom() || aboveHotbar();
        }

        public boolean right() {
            return this == TOP_RIGHT || this == BOTTOM_RIGHT;
        }
    }

    public enum Layout {
        VERTICAL,
        HORIZONTAL
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().setStrictness(Strictness.STRICT).create();
    private static final Path FILE = Platform.getConfigFolder().resolve("survival-elements/config.json");

    private static boolean loaded;
    private static boolean compatibilityMode;
    private static boolean showTemperature = true;
    private static boolean showHumidity = true;
    private static boolean showSanity = true;
    private static boolean showLuck = true;
    private static Position position = Position.TOP_LEFT;
    private static Layout layout = Layout.VERTICAL;
    private static int columns = 2;
    private static boolean hungerBlink = true;
    private static boolean sanityEffects = true;
    private static boolean cellarWind = true;
    private static boolean freezingEffect = true;
    private static boolean heatEffect = true;
    private static boolean restyleVanillaScreens = true;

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

    public static synchronized Position position() {
        load();
        return position;
    }

    public static synchronized void setPosition(Position value) {
        load();
        if (position != value) {
            position = value;
            save();
        }
    }

    public static synchronized Layout layout() {
        load();
        return layout;
    }

    public static synchronized void setLayout(Layout value) {
        load();
        if (layout != value) {
            layout = value;
            save();
        }
    }

    public static synchronized int columns() {
        load();
        return columns;
    }

    public static synchronized void setColumns(int value) {
        load();
        int clamped = Math.clamp(value, 1, 4);
        if (columns != clamped) {
            columns = clamped;
            save();
        }
    }

    public static synchronized boolean hungerBlink() {
        load();
        return hungerBlink;
    }

    public static synchronized void setHungerBlink(boolean value) {
        load();
        if (hungerBlink != value) {
            hungerBlink = value;
            save();
        }
    }

    public static synchronized boolean sanityEffects() {
        load();
        return sanityEffects;
    }

    public static synchronized void setSanityEffects(boolean value) {
        load();
        if (sanityEffects != value) {
            sanityEffects = value;
            save();
        }
    }

    public static synchronized boolean cellarWind() {
        load();
        return cellarWind;
    }

    public static synchronized void setCellarWind(boolean value) {
        load();
        if (cellarWind != value) {
            cellarWind = value;
            save();
        }
    }

    public static synchronized boolean freezingEffect() {
        load();
        return freezingEffect;
    }

    public static synchronized void setFreezingEffect(boolean value) {
        load();
        if (freezingEffect != value) {
            freezingEffect = value;
            save();
        }
    }

    public static synchronized boolean heatEffect() {
        load();
        return heatEffect;
    }

    public static synchronized void setHeatEffect(boolean value) {
        load();
        if (heatEffect != value) {
            heatEffect = value;
            save();
        }
    }

    /**
     * When enabled, the vanilla option sub-screens (video, sound, controls,
     * language, ...) are hosted inside the SE shell instead of opening as the
     * plain vanilla screens.
     */
    public static synchronized boolean restyleVanillaScreens() {
        load();
        return restyleVanillaScreens;
    }

    public static synchronized void setRestyleVanillaScreens(boolean value) {
        load();
        if (restyleVanillaScreens != value) {
            restyleVanillaScreens = value;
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
            position = readEnum(root, "hud_position", Position.class, position);
            layout = readEnum(root, "hud_layout", Layout.class, layout);
            columns = Math.clamp(GsonHelper.getAsInt(root, "hud_columns", columns), 1, 4);
            hungerBlink = GsonHelper.getAsBoolean(root, "hunger_blink", hungerBlink);
            sanityEffects = GsonHelper.getAsBoolean(root, "sanity_effects", sanityEffects);
            cellarWind = GsonHelper.getAsBoolean(root, "cellar_wind", cellarWind);
            freezingEffect = GsonHelper.getAsBoolean(root, "freezing_effect", freezingEffect);
            heatEffect = GsonHelper.getAsBoolean(root, "heat_effect", heatEffect);
            restyleVanillaScreens = GsonHelper.getAsBoolean(root, "restyle_vanilla_screens", restyleVanillaScreens);
        } catch (IOException | RuntimeException error) {
            Survival_elements.LOGGER.warn("Could not read SE HUD settings {}, using defaults", FILE, error);
        }
    }

    private static <E extends Enum<E>> E readEnum(JsonObject root, String key, Class<E> type, E fallback) {
        if (!root.has(key) || !root.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, root.get(key).getAsString().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ignored) {
            return fallback;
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
            root.addProperty("hud_position", position.name().toLowerCase(Locale.ROOT));
            root.addProperty("hud_layout", layout.name().toLowerCase(Locale.ROOT));
            root.addProperty("hud_columns", columns);
            root.addProperty("hunger_blink", hungerBlink);
            root.addProperty("sanity_effects", sanityEffects);
            root.addProperty("cellar_wind", cellarWind);
            root.addProperty("freezing_effect", freezingEffect);
            root.addProperty("heat_effect", heatEffect);
            root.addProperty("restyle_vanilla_screens", restyleVanillaScreens);
            Files.createDirectories(FILE.getParent());
            Files.writeString(FILE, GSON.toJson(root) + "\n");
        } catch (IOException error) {
            Survival_elements.LOGGER.warn("Could not save SE HUD settings {}", FILE, error);
        }
    }
}
