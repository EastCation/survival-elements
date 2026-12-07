package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.addon.AddonRegistry;
import cn.moerain.survival_elements.api.SurvivalElementsApi;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudBar;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudSide;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudStat;
import cn.moerain.survival_elements.climate.ClimateState;
import cn.moerain.survival_elements.climate.PlayerClimate;
import cn.moerain.survival_elements.sanity.SanityStage;
import cn.moerain.survival_elements.sanity.SanityState;
import cn.moerain.survival_elements.sanity.SanitySystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

public final class ClimateHud {
    public static final int ROW_HEIGHT = 13;
    private static final int MAX_ADDON_ROWS_PER_SIDE = 4;
    private static final int BAR_WIDTH = 81;
    private static final int BAR_HEIGHT = 11;
    private static final int HEALTH_COLOR = 0xFFC0392B;
    private static final int ABSORPTION_COLOR = 0xFF3D7DFF;
    private static final int HUNGER_COLOR = 0xFF946839;
    private static final int SATURATION_COLOR = 0xFFE8C25A;
    private static final int ARMOR_COLOR = 0xFFA8B2C1;
    private static final int OXYGEN_COLOR = 0xFF39B7D4;

    private ClimateHud() {
    }

    static @Nullable LocalPlayer visiblePlayer() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.gui.hud.isHidden() || minecraft.getCameraEntity() != player
                || !player.isAlive() || player.isCreative() || player.isSpectator()) {
            return null;
        }
        return player;
    }

    public static int height() {
        LocalPlayer player = visiblePlayer();
        if (player == null || ((PlayerClimate) player).survivalElements$getClimate() == null) {
            return 0;
        }
        int leftAddons = 0;
        int rightAddons = 0;
        for (HudBar bar : AddonRegistry.hudBars()) {
            if (bar.side() == HudSide.LEFT) {
                leftAddons++;
            } else {
                rightAddons++;
            }
        }
        int left = baseRows(HudSide.LEFT) + Math.min(MAX_ADDON_ROWS_PER_SIDE, leftAddons);
        int right = baseRows(HudSide.RIGHT) + Math.min(MAX_ADDON_ROWS_PER_SIDE, rightAddons);
        return ROW_HEIGHT * Math.max(left, right);
    }

    /**
     * True while SE draws the health, hunger, armor and oxygen bars itself, in
     * which case the vanilla status block has to stay hidden underneath them.
     */
    public static boolean replacesVanillaStats() {
        LocalPlayer player = visiblePlayer();
        return player != null && !HudConfig.compatibilityMode()
                && ((PlayerClimate) player).survivalElements$getClimate() != null;
    }

    private static int baseRows(HudSide side) {
        int vanillaRows = HudConfig.compatibilityMode() ? 0 : 1;
        if (side == HudSide.LEFT) {
            return vanillaRows * 2 + (HudConfig.showTemperature() ? 1 : 0) + (HudConfig.showSanity() ? 1 : 0);
        }
        return vanillaRows * 2 + (HudConfig.showHumidity() ? 1 : 0) + (HudConfig.showLuck() ? 1 : 0);
    }

    public static void extract(GuiGraphicsExtractor graphics, int y, HudSide side) {
        LocalPlayer player = visiblePlayer();
        if (player == null) {
            return;
        }
        ClimateState climate = ((PlayerClimate) player).survivalElements$getClimate();
        if (climate == null) {
            return;
        }
        int x = graphics.guiWidth() / 2 + (side == HudSide.LEFT ? -91 : 10);
        SanityState sanity = SanitySystem.state(player);
        int row = 0;
        if (side == HudSide.LEFT) {
            if (!HudConfig.compatibilityMode()) {
                extractHealth(graphics, x, y, player);
                row++;
                extractArmor(graphics, x, y - row * ROW_HEIGHT, player);
                row++;
            }
            if (HudConfig.showTemperature()) {
                extractTemperature(graphics, x, y - row * ROW_HEIGHT, climate);
                row++;
            }
            if (HudConfig.showSanity()) {
                if (sanity.isSynced()) {
                    float value = sanity.value();
                    extractBar(graphics, x, y - row * ROW_HEIGHT, value / 100.0f, SanityStage.at(value).color(),
                            Component.translatable("hud.survival_elements.sanity", (int) value));
                }
                row++;
            }
        } else {
            if (!HudConfig.compatibilityMode()) {
                extractHunger(graphics, x, y, player);
                row++;
                extractOxygen(graphics, x, y - row * ROW_HEIGHT, player);
                row++;
            }
            if (HudConfig.showHumidity()) {
                Component humidity = Component.translatable("hud.survival_elements.humidity",
                        Math.round(climate.humidity() * 100));
                extractBar(graphics, x, y - row * ROW_HEIGHT, climate.humidity(), 0xFF306EAE, humidity);
                row++;
            }
            if (HudConfig.showLuck()) {
                float luck = SurvivalElementsApi.getLuck(player);
                extractBar(graphics, x, y - row * ROW_HEIGHT, luck / 100.0f, 0xFF816B2D,
                        Component.translatable("hud.survival_elements.luck", Math.round(luck)));
                row++;
            }
        }

        int limit = row + MAX_ADDON_ROWS_PER_SIDE;
        for (HudBar bar : AddonRegistry.hudBars()) {
            if (bar.side() != side) {
                continue;
            }
            if (row >= limit) {
                break;
            }
            extractAddon(graphics, x, y - row * ROW_HEIGHT, player, climate, bar);
            row++;
        }
    }

    private static void extractTemperature(GuiGraphicsExtractor graphics, int x, int y, ClimateState state) {
        float temperature = state.temperature();
        String label = "hud.survival_elements.temperature";
        int color = 0xFF487854;
        if (state.isFreezing()) {
            color = 0xFF3B659C;
            label = "hud.survival_elements.freezing";
        } else if (state.hasHeatstroke()) {
            color = 0xFFB53729;
            label = "hud.survival_elements.heatstroke";
        } else if (state.hasHold()) {
            color = state.warmHold() ? 0xFFC06A2E : 0xFF3B7CB8;
        } else if (temperature < 36.5f) {
            color = 0xFF477FAD;
        } else if (temperature > 38.0f) {
            color = 0xFFAD642F;
        }

        float fill = (temperature - ClimateState.MIN_TEMPERATURE)
                / (ClimateState.MAX_TEMPERATURE - ClimateState.MIN_TEMPERATURE);
        Component text = Component.translatable(label, String.format(Locale.ROOT, "%.1f", temperature));
        if (state.hasHold() && !state.isFreezing() && !state.hasHeatstroke()) {
            text = text.copy().append(Component.translatable("hud.survival_elements.hold", state.holdSeconds()));
        }
        extractBar(graphics, x, y, fill, color, text);
    }

    private static void extractHealth(GuiGraphicsExtractor graphics, int x, int y, LocalPlayer player) {
        float maxHealth = Math.max(1.0f, player.getMaxHealth());
        float health = Math.max(0.0f, player.getHealth());
        float absorption = Math.max(0.0f, player.getAbsorptionAmount());
        float capacity = maxHealth + absorption;
        float healthFill = Math.clamp(health / capacity, 0.0f, 1.0f);
        float absorptionFill = Math.clamp(absorption / capacity, 0.0f, 1.0f - healthFill);
        String value = absorption > 0.0f
                ? String.format(Locale.ROOT, "%.0f+%.0f", health, absorption)
                : String.format(Locale.ROOT, "%.0f/%.0f", health, maxHealth);
        extractBar(graphics, x, y, healthFill, HEALTH_COLOR, absorptionFill, ABSORPTION_COLOR,
                Component.translatable("hud.survival_elements.health", value));
    }

    private static void extractHunger(GuiGraphicsExtractor graphics, int x, int y, LocalPlayer player) {
        int food = Math.clamp(player.getFoodData().getFoodLevel(), 0, 20);
        float saturation = Math.clamp(player.getFoodData().getSaturationLevel(), 0.0f, 20.0f);
        if (!drawBar(graphics, x, y, food / 20.0f, HUNGER_COLOR, 0.0f, 0)) {
            return;
        }
        int inner = BAR_WIDTH - 2;
        int saturationWidth = Math.round(inner * saturation / 20.0f);
        if (saturationWidth > 0) {
            graphics.fill(x + 1, y + BAR_HEIGHT - 3, x + 1 + saturationWidth, y + BAR_HEIGHT - 1,
                    SATURATION_COLOR);
        }
        graphics.centeredText(Minecraft.getInstance().font,
                Component.translatable("hud.survival_elements.hunger", food,
                        String.format(Locale.ROOT, "%.1f", saturation)),
                x + BAR_WIDTH / 2, y + 2, 0xFFFFFFFF);
    }

    private static void extractArmor(GuiGraphicsExtractor graphics, int x, int y, LocalPlayer player) {
        int armor = Math.clamp(player.getArmorValue(), 0, 20);
        extractBar(graphics, x, y, armor / 20.0f, ARMOR_COLOR,
                Component.translatable("hud.survival_elements.armor", armor));
    }

    private static void extractOxygen(GuiGraphicsExtractor graphics, int x, int y, LocalPlayer player) {
        int maxAir = Math.max(1, player.getMaxAirSupply());
        int air = Math.clamp(player.getAirSupply(), 0, maxAir);
        int percent = Math.round(air * 100.0f / maxAir);
        extractBar(graphics, x, y, air / (float) maxAir, OXYGEN_COLOR,
                Component.translatable("hud.survival_elements.oxygen", percent));
    }

    private static void extractAddon(GuiGraphicsExtractor graphics, int x, int y, LocalPlayer player,
                                     ClimateState climate, HudBar bar) {
        float fill = switch (bar.stat()) {
            case TEMPERATURE -> (climate.temperature() - ClimateState.MIN_TEMPERATURE)
                    / (ClimateState.MAX_TEMPERATURE - ClimateState.MIN_TEMPERATURE);
            case HUMIDITY -> climate.humidity();
            case HEALTH -> player.getHealth() / player.getMaxHealth();
            case HUNGER -> SurvivalElementsApi.getHunger(player) / 20.0f;
            case SATURATION -> player.getFoodData().getSaturationLevel() / 20.0f;
            case ARMOR -> player.getArmorValue() / 20.0f;
            case OXYGEN -> player.getAirSupply() / (float) Math.max(1, player.getMaxAirSupply());
            case SANITY -> SurvivalElementsApi.getSanity(player) / 100.0f;
            case LUCK -> SurvivalElementsApi.getLuck(player) / 100.0f;
        };
        String value = switch (bar.stat()) {
            case TEMPERATURE -> String.format(Locale.ROOT, "%.1f°C", climate.temperature());
            case SATURATION -> String.format(Locale.ROOT, "%.1f", player.getFoodData().getSaturationLevel());
            default -> Integer.toString(Math.round(Math.clamp(fill, 0.0f, 1.0f) * 100));
        };
        String label = Minecraft.getInstance().font.plainSubstrByWidth(bar.label(), BAR_WIDTH - 36);
        extractBar(graphics, x, y, Math.clamp(fill, 0.0f, 1.0f), 0xFF000000 | bar.rgb(),
                Component.literal(label + " " + value));
    }

    private static void extractBar(GuiGraphicsExtractor graphics, int x, int y, float fill, int color, Component text) {
        extractBar(graphics, x, y, fill, color, 0.0f, 0, text);
    }

    private static void extractBar(GuiGraphicsExtractor graphics, int x, int y, float fill, int color,
                                   float extensionFill, int extensionColor, Component text) {
        if (!drawBar(graphics, x, y, fill, color, extensionFill, extensionColor)) {
            return;
        }
        graphics.centeredText(Minecraft.getInstance().font, text, x + BAR_WIDTH / 2, y + 2, 0xFFFFFFFF);
    }

    private static boolean drawBar(GuiGraphicsExtractor graphics, int x, int y, float fill, int color,
                                   float extensionFill, int extensionColor) {
        if (y < 0 || x < 0 || x + BAR_WIDTH > graphics.guiWidth()) {
            return false;
        }

        graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, 0xE0181818);
        graphics.fill(x + 1, y + 1, x + BAR_WIDTH - 1, y + BAR_HEIGHT - 1, 0xE0353535);
        int inner = BAR_WIDTH - 2;
        int filledWidth = Math.round(inner * Math.clamp(fill, 0.0f, 1.0f));
        if (filledWidth > 0) {
            graphics.fill(x + 1, y + 1, x + 1 + filledWidth, y + BAR_HEIGHT - 1, color);
        }
        if (extensionFill > 0.0f) {
            int start = x + 1 + filledWidth;
            int end = x + 1 + Math.round(inner * Math.clamp(fill + extensionFill, 0.0f, 1.0f));
            if (end > start) {
                graphics.fill(start, y + 1, end, y + BAR_HEIGHT - 1, extensionColor);
            }
        }
        return true;
    }
}
