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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ClimateHud {
    public static final int ROW_HEIGHT = 13;
    private static final int MAX_ADDON_ROWS_PER_SIDE = 4;
    private static final int BAR_WIDTH = 81;
    private static final int BAR_HEIGHT = 11;
    private static final int GAP_X = 4;
    private static final int GAP_Y = 2;
    private static final int MARGIN = 4;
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

    /**
     * Height reserved below the vanilla status bars. Top-anchored layouts do not
     * reserve anything because they do not share the bottom status area.
     */
    public static int height() {
        if (!HudConfig.position().reservesBottomSpace()) {
            return 0;
        }
        LocalPlayer player = visiblePlayer();
        if (player == null) {
            return 0;
        }
        ClimateState climate = ((PlayerClimate) player).survivalElements$getClimate();
        if (climate == null) {
            return 0;
        }
        BarSet set = barSet(player, climate);
        if (HudConfig.position().aboveHotbar()) {
            return classicHeight(set);
        }
        return gridHeight(set.flat().size());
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

    public static void extract(GuiGraphicsExtractor graphics, int bottomTop) {
        LocalPlayer player = visiblePlayer();
        if (player == null) {
            return;
        }
        ClimateState climate = ((PlayerClimate) player).survivalElements$getClimate();
        if (climate == null) {
            return;
        }
        BarSet set = barSet(player, climate);
        List<Bar> bars = set.flat();
        int count = bars.size();
        if (count == 0) {
            return;
        }

        HudConfig.Position position = HudConfig.position();
        if (position.aboveHotbar()) {
            drawClassic(graphics, bottomTop, set);
            return;
        }

        int columns = Math.min(HudConfig.columns(), count);
        int rows = Math.ceilDiv(count, columns);
        int gridWidth = columns * BAR_WIDTH + (columns - 1) * GAP_X;
        int originX = position.right() ? graphics.guiWidth() - gridWidth - MARGIN : MARGIN;
        // bottomTop is the y coordinate of the top of the band reserved above the
        // vanilla status bars, so bottom-anchored bars never cover the hotbar.
        int originY = position.bottom() ? bottomTop : MARGIN;

        for (int index = 0; index < count; index++) {
            int column;
            int row;
            if (HudConfig.layout() == HudConfig.Layout.VERTICAL) {
                column = index / rows;
                row = index % rows;
            } else {
                column = index % columns;
                row = index / columns;
            }
            int x = originX + column * (BAR_WIDTH + GAP_X);
            int y = originY + row * (BAR_HEIGHT + GAP_Y);
            drawBar(graphics, x, y, bars.get(index));
        }
    }

    private static int gridHeight(int count) {
        if (count <= 0) {
            return 0;
        }
        int columns = Math.min(HudConfig.columns(), count);
        int rows = Math.ceilDiv(count, columns);
        return rows * BAR_HEIGHT + (rows - 1) * GAP_Y;
    }

    private static BarSet barSet(LocalPlayer player, ClimateState climate) {
        List<Bar> baseLeft = new ArrayList<>();
        List<Bar> baseRight = new ArrayList<>();
        SanityState sanity = SanitySystem.state(player);
        if (!HudConfig.compatibilityMode()) {
            baseLeft.add(healthBar(player));
            baseLeft.add(armorBar(player));
        }
        if (HudConfig.showTemperature()) {
            baseLeft.add(temperatureBar(climate));
        }
        if (HudConfig.showSanity() && sanity.isSynced()) {
            float value = sanity.value();
            baseLeft.add(new Bar(value / 100.0f, SanityStage.at(value).color(),
                    Component.translatable("hud.survival_elements.sanity", (int) value), false));
        }
        if (!HudConfig.compatibilityMode()) {
            baseRight.add(hungerBar(player));
            baseRight.add(oxygenBar(player));
        }
        if (HudConfig.showHumidity()) {
            baseRight.add(new Bar(climate.humidity(), 0xFF306EAE,
                    Component.translatable("hud.survival_elements.humidity", Math.round(climate.humidity() * 100)),
                    false));
        }
        if (HudConfig.showLuck()) {
            float luck = SurvivalElementsApi.getLuck(player);
            baseRight.add(new Bar(luck / 100.0f, 0xFF816B2D,
                    Component.translatable("hud.survival_elements.luck", Math.round(luck)), false));
        }

        List<Bar> addonLeft = new ArrayList<>();
        List<Bar> addonRight = new ArrayList<>();
        int left = 0;
        int right = 0;
        for (HudBar bar : AddonRegistry.hudBars()) {
            if (bar.side() == HudSide.LEFT) {
                if (left++ < MAX_ADDON_ROWS_PER_SIDE) {
                    addonLeft.add(addonBar(player, climate, bar));
                }
            } else if (right++ < MAX_ADDON_ROWS_PER_SIDE) {
                addonRight.add(addonBar(player, climate, bar));
            }
        }
        return new BarSet(baseLeft, baseRight, addonLeft, addonRight);
    }

    /**
     * Draws the classic two-column layout centred above the hotbar, with both
     * columns bottom-aligned so the last rows sit just above the status bars.
     */
    private static void drawClassic(GuiGraphicsExtractor graphics, int bottomTop, BarSet set) {
        int centerX = graphics.guiWidth() / 2;
        int bandBottom = bottomTop + classicHeight(set);
        drawColumn(graphics, set.left(), centerX - 91, bandBottom);
        drawColumn(graphics, set.right(), centerX + 10, bandBottom);
    }

    private static void drawColumn(GuiGraphicsExtractor graphics, List<Bar> bars, int x, int bandBottom) {
        int rows = bars.size();
        if (rows == 0) {
            return;
        }
        // Bars are stored from the bottom of the column upward, matching the
        // classic layout where health/hunger sat closest to the hotbar.
        int y = bandBottom - GAP_Y - BAR_HEIGHT;
        for (Bar bar : bars) {
            drawBar(graphics, x, y, bar);
            y -= BAR_HEIGHT + GAP_Y;
        }
    }

    private static int classicHeight(BarSet set) {
        int rows = Math.max(set.left().size(), set.right().size());
        return rows <= 0 ? 0 : rows * BAR_HEIGHT + (rows - 1) * GAP_Y;
    }

    private static Bar healthBar(LocalPlayer player) {
        float maxHealth = Math.max(1.0f, player.getMaxHealth());
        float health = Math.max(0.0f, player.getHealth());
        float absorption = Math.max(0.0f, player.getAbsorptionAmount());
        float capacity = maxHealth + absorption;
        float healthFill = Math.clamp(health / capacity, 0.0f, 1.0f);
        float absorptionFill = Math.clamp(absorption / capacity, 0.0f, 1.0f - healthFill);
        String value = absorption > 0.0f
                ? String.format(Locale.ROOT, "%.0f+%.0f", health, absorption)
                : String.format(Locale.ROOT, "%.0f/%.0f", health, maxHealth);
        return new Bar(healthFill, HEALTH_COLOR, absorptionFill, ABSORPTION_COLOR,
                Component.translatable("hud.survival_elements.health", value), false);
    }

    private static Bar hungerBar(LocalPlayer player) {
        int food = Math.clamp(player.getFoodData().getFoodLevel(), 0, 20);
        float saturation = Math.clamp(player.getFoodData().getSaturationLevel(), 0.0f, 20.0f);
        return new Bar(food / 20.0f, HUNGER_COLOR, saturation / 20.0f, SATURATION_COLOR,
                Component.translatable("hud.survival_elements.hunger", food,
                        String.format(Locale.ROOT, "%.1f", saturation)),
                HudConfig.hungerBlink() && food <= 6);
    }

    private static Bar armorBar(LocalPlayer player) {
        int armor = Math.clamp(player.getArmorValue(), 0, 20);
        return new Bar(armor / 20.0f, ARMOR_COLOR,
                Component.translatable("hud.survival_elements.armor", armor), false);
    }

    private static Bar oxygenBar(LocalPlayer player) {
        int maxAir = Math.max(1, player.getMaxAirSupply());
        int air = Math.clamp(player.getAirSupply(), 0, maxAir);
        int percent = Math.round(air * 100.0f / maxAir);
        return new Bar(air / (float) maxAir, OXYGEN_COLOR,
                Component.translatable("hud.survival_elements.oxygen", percent), false);
    }

    private static Bar temperatureBar(ClimateState state) {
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
        return new Bar(fill, color, text, false);
    }

    private static Bar addonBar(LocalPlayer player, ClimateState climate, HudBar bar) {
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
        return new Bar(Math.clamp(fill, 0.0f, 1.0f), 0xFF000000 | bar.rgb(),
                Component.literal(label + " " + value), false);
    }

    private static void drawBar(GuiGraphicsExtractor graphics, int x, int y, Bar bar) {
        if (bar.blink() && (System.currentTimeMillis() / 350L) % 2L == 0L) {
            graphics.fill(x - 1, y - 1, x + BAR_WIDTH + 1, y + BAR_HEIGHT + 1, 0xFFFF5555);
        }
        graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, 0xE0181818);
        graphics.fill(x + 1, y + 1, x + BAR_WIDTH - 1, y + BAR_HEIGHT - 1, 0xE0353535);
        int inner = BAR_WIDTH - 2;
        int filledWidth = Math.round(inner * Math.clamp(bar.fill(), 0.0f, 1.0f));
        if (filledWidth > 0) {
            graphics.fill(x + 1, y + 1, x + 1 + filledWidth, y + BAR_HEIGHT - 1, bar.color());
        }
        if (bar.extensionFill() > 0.0f) {
            int start = x + 1 + filledWidth;
            int end = x + 1 + Math.round(inner * Math.clamp(bar.fill() + bar.extensionFill(), 0.0f, 1.0f));
            if (end > start) {
                graphics.fill(start, y + 1, end, y + BAR_HEIGHT - 1, bar.extensionColor());
            }
        }
        graphics.centeredText(Minecraft.getInstance().font, bar.text(), x + BAR_WIDTH / 2, y + 2, 0xFFFFFFFF);
    }

    private record Bar(float fill, int color, float extensionFill, int extensionColor, Component text, boolean blink) {
        private Bar(float fill, int color, Component text, boolean blink) {
            this(fill, color, 0.0f, 0, text, blink);
        }
    }

    /**
     * Bars split the same way the classic layout did: health/armor/temperature/
     * sanity on the left, hunger/oxygen/humidity/luck on the right, plus add-on
     * bars on their requested side.
     */
    private record BarSet(List<Bar> baseLeft, List<Bar> baseRight, List<Bar> addonLeft, List<Bar> addonRight) {
        private List<Bar> flat() {
            List<Bar> all = new ArrayList<>(baseLeft.size() + baseRight.size()
                    + addonLeft.size() + addonRight.size());
            all.addAll(baseLeft);
            all.addAll(baseRight);
            all.addAll(addonLeft);
            all.addAll(addonRight);
            return all;
        }

        private List<Bar> left() {
            List<Bar> left = new ArrayList<>(baseLeft.size() + addonLeft.size());
            left.addAll(baseLeft);
            left.addAll(addonLeft);
            return left;
        }

        private List<Bar> right() {
            List<Bar> right = new ArrayList<>(baseRight.size() + addonRight.size());
            right.addAll(baseRight);
            right.addAll(addonRight);
            return right;
        }
    }
}
