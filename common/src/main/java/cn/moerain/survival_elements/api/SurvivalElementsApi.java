package cn.moerain.survival_elements.api;

import cn.moerain.survival_elements.addon.AddonRegistry;
import cn.moerain.survival_elements.climate.ClimateState;
import cn.moerain.survival_elements.climate.PlayerClimate;
import cn.moerain.survival_elements.luck.LuckSystem;
import cn.moerain.survival_elements.sanity.SanitySystem;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Map;
import java.util.Objects;
import java.util.Set;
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

        /** Enable food spoilage. Only one add-on may register the rules. */
        void registerFoodSpoilage(FoodSpoilage spoilage);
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

    /**
     * Food spoilage rules. Every item with a food component ages while it sits in a player
     * inventory or in a loaded chest, barrel or shulker box. Meat and fish turn into
     * {@code meatResult}, everything else into {@code vegetableResult}. Items listed in
     * {@code exemptItems}, and items in the vanilla plantable-seed tag, never spoil.
     *
     * @param lifetimeTicks ticks a stack survives at normal temperature
     * @param coldPercent   ageing speed inside cold storage, as a percentage (1–100)
     * @param lifetimes     per-item lifetime overrides
     */
    public record FoodSpoilage(int lifetimeTicks, int coldPercent, Identifier meatResult,
                               Identifier vegetableResult, Set<Identifier> meatItems,
                               Set<Identifier> exemptItems, Map<Identifier, Integer> lifetimes) {
        private static final int MAX_LIFETIME = 20 * 60 * 60 * 24 * 365;

        public FoodSpoilage {
            if (lifetimeTicks < 1 || lifetimeTicks > MAX_LIFETIME) {
                throw new IllegalArgumentException("Food lifetime must be between 1 and " + MAX_LIFETIME + " ticks");
            }
            if (coldPercent < 1 || coldPercent > 100) {
                throw new IllegalArgumentException("Cold storage speed must be between 1 and 100 percent");
            }
            Objects.requireNonNull(meatResult);
            Objects.requireNonNull(vegetableResult);
            meatItems = Set.copyOf(meatItems);
            exemptItems = Set.copyOf(exemptItems);
            lifetimes = Map.copyOf(lifetimes);
            for (var entry : lifetimes.entrySet()) {
                Objects.requireNonNull(entry.getKey());
                Integer value = entry.getValue();
                if (value == null || value < 1 || value > MAX_LIFETIME) {
                    throw new IllegalArgumentException("Invalid food lifetime for " + entry.getKey());
                }
            }
        }

        /** Three in-game days at normal temperature and a quarter speed in cold storage. */
        public static FoodSpoilage defaults() {
            return new FoodSpoilage(72_000, 25, Identifier.withDefaultNamespace("rotten_flesh"),
                    Identifier.withDefaultNamespace("poisonous_potato"), Set.of(), Set.of(), Map.of());
        }

        public int lifetimeFor(Identifier item) {
            return lifetimes.getOrDefault(item, lifetimeTicks);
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
