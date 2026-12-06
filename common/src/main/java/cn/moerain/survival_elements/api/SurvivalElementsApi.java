package cn.moerain.survival_elements.api;

import cn.moerain.survival_elements.addon.AddonRegistry;
import cn.moerain.survival_elements.climate.ClimateState;
import cn.moerain.survival_elements.climate.PlayerClimate;
import cn.moerain.survival_elements.luck.LuckSystem;
import cn.moerain.survival_elements.sanity.SanitySystem;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Objects;
import java.util.function.Consumer;

/** Extension entry points shared by Fabric and NeoForge. */
public final class SurvivalElementsApi {
    private SurvivalElementsApi() {
    }

    /** Register during mod initialization. The contribution is applied after the callback returns successfully. */
    public static void registerAddon(String id, Consumer<Registration> configure) {
        AddonRegistry.register(id, configure);
    }

    public static float getTemperature(Player player) {
        return climate(player).temperature();
    }

    /** Humidity as a percentage (0–100). */
    public static float getHumidity(Player player) {
        return climate(player).humidity() * 100.0f;
    }

    public static float getSanity(Player player) {
        return SanitySystem.state(player).value();
    }

    /** Apply a signed change on the server thread and return the resulting sanity. */
    public static float addSanity(ServerPlayer player, float change) {
        return SanitySystem.addSanity(player, change);
    }

    /** Vanilla food level (0-20). */
    public static int getHunger(Player player) {
        return player.getFoodData().getFoodLevel();
    }

    /** Vanilla saturation level (0-20), the hidden reserve behind the hunger bar. */
    public static float getSaturation(Player player) {
        return player.getFoodData().getSaturationLevel();
    }

    /** Vanilla armor value (0-20 for unmodified players). */
    public static int getArmor(Player player) {
        return player.getArmorValue();
    }

    /** Remaining breath, 0-300 for unmodified players. */
    public static int getOxygen(Player player) {
        return player.getAirSupply();
    }

    /** Maximum breath, normally 300. */
    public static int getMaxOxygen(Player player) {
        return player.getMaxAirSupply();
    }

    public static float getLuck(Player player) {
        return LuckSystem.score(player);
    }

    private static ClimateState climate(Player player) {
        return Objects.requireNonNullElse(((PlayerClimate) player).survivalElements$getClimate(), ClimateState.DEFAULT);
    }

    public interface Registration {
        void registerEnchantment(SoulEnchantment enchantment);

        void registerHUD(HudBar bar);

        void registerBiomeEffect(Identifier biome, BiomeEffect effect);

        void registerHeatSource(Identifier block, HeatSource source);

        /** Fires on the server at most once per second while the player walks. */
        void onPlayerMove(Consumer<ServerPlayer> callback);
    }

    /** Add an enchantment already defined in the enchantment registry to the Soul Enchanting Table. */
    public record SoulEnchantment(Identifier id, int sanityCost, int xpCost, int xpFromLevel) {
        public SoulEnchantment {
            Objects.requireNonNull(id);
            if (sanityCost < 1 || sanityCost > 100 || xpCost < 0 || xpCost > 100 || xpFromLevel < 1 || xpFromLevel > 255) {
                throw new IllegalArgumentException("Invalid soul enchantment costs for " + id);
            }
        }

        public int xpCostAt(int level) {
            return level >= xpFromLevel ? xpCost : 0;
        }
    }

    public enum HudSide { LEFT, RIGHT }

    public enum HudStat { TEMPERATURE, HUMIDITY, HEALTH, HUNGER, SATURATION, ARMOR, OXYGEN, SANITY, LUCK }

    public record HudBar(Identifier id, String label, HudSide side, HudStat stat, int rgb) {
        public HudBar {
            Objects.requireNonNull(id);
            Objects.requireNonNull(side);
            Objects.requireNonNull(stat);
            if (label.isBlank() || label.length() > 32 || rgb < 0 || rgb > 0xFFFFFF) {
                throw new IllegalArgumentException("Invalid HUD bar " + id);
            }
        }
    }

    /** Temperature exposure offset and humidity percentage points per second. */
    public record BiomeEffect(float temperatureOffset, float humidityPerSecond) {
        public static final BiomeEffect NONE = new BiomeEffect(0.0f, 0.0f);

        public BiomeEffect {
            if (!Float.isFinite(temperatureOffset) || Math.abs(temperatureOffset) > 3.0f
                    || !Float.isFinite(humidityPerSecond) || Math.abs(humidityPerSecond) > 20.0f) {
                throw new IllegalArgumentException("Biome effect exceeds supported ranges");
            }
        }
    }

    public record HeatSource(float strength, boolean litOnly) {
        public HeatSource {
            if (!Float.isFinite(strength) || strength <= 0.0f || strength > 3.0f) {
                throw new IllegalArgumentException("Heat source strength must be above 0 and at most 3");
            }
        }
    }
}
