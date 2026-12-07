package cn.moerain.survival_elements.addon;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.api.SurvivalElementsApi.BiomeEffect;
import cn.moerain.survival_elements.api.SurvivalElementsApi.FoodSpoilage;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HeatSource;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudBar;
import cn.moerain.survival_elements.api.SurvivalElementsApi.Registration;
import cn.moerain.survival_elements.api.SurvivalElementsApi.SoulEnchantment;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Pattern;

public final class AddonRegistry {
    private static final Pattern ID = Pattern.compile("[a-z][a-z0-9_.-]{0,63}");
    private static final int MAX_CONTRIBUTIONS = 64;
    private static final Set<String> IDS = new HashSet<>();
    private static volatile Contributions current = new Contributions(Map.of(), Map.of(), Map.of(), Map.of(), List.of(), null);

    private AddonRegistry() {
    }

    static boolean validId(String id) {
        return ID.matcher(id).matches();
    }

    public static synchronized void register(String id, Consumer<Registration> configure) {
        if (!validId(id) || !IDS.add(id)) {
            throw new IllegalArgumentException("Invalid or duplicate SE addon ID: " + id);
        }
        Builder builder = new Builder(id);
        try {
            configure.accept(builder);
            Contributions previous = current;
            if (builder.spoilage != null && previous.foodSpoilage() != null) {
                throw new IllegalStateException("Food spoilage is already registered by another SE addon");
            }
            List<MovementHook> movement = new ArrayList<>(previous.movement());
            movement.addAll(builder.movement);
            current = new Contributions(merge(previous.enchantments(), builder.enchantments),
                    merge(previous.hud(), builder.hud), merge(previous.biomes(), builder.biomes),
                    merge(previous.heatSources(), builder.heatSources), List.copyOf(movement),
                    builder.spoilage != null ? builder.spoilage : previous.foodSpoilage());
        } catch (RuntimeException | Error error) {
            IDS.remove(id);
            throw error;
        } finally {
            builder.closed = true;
        }
    }

    private static <T> Map<Identifier, T> merge(Map<Identifier, T> previous, Map<Identifier, T> added) {
        var result = new LinkedHashMap<>(previous);
        result.putAll(added);
        return java.util.Collections.unmodifiableMap(result);
    }

    public static List<SoulEnchantment> enchantments() {
        return List.copyOf(current.enchantments().values());
    }

    public static List<HudBar> hudBars() {
        return current.hudBars();
    }

    public static BiomeEffect biomeEffect(Identifier biome) {
        return current.biomes().getOrDefault(biome, BiomeEffect.NONE);
    }

    public static Map<Identifier, HeatSource> heatSources() {
        return current.heatSources();
    }

    /** Food spoilage rules supplied by an add-on, or null when no add-on enabled it. */
    public static @Nullable FoodSpoilage foodSpoilage() {
        return current.foodSpoilage();
    }

    public static void playerMoved(ServerPlayer player) {
        for (MovementHook hook : current.movement()) {
            hook.invoke(player);
        }
    }

    private record Contributions(Map<Identifier, SoulEnchantment> enchantments, Map<Identifier, HudBar> hud,
                                 Map<Identifier, BiomeEffect> biomes, Map<Identifier, HeatSource> heatSources,
                                 List<MovementHook> movement, List<HudBar> hudBars,
                                 @Nullable FoodSpoilage foodSpoilage) {
        private Contributions(Map<Identifier, SoulEnchantment> enchantments, Map<Identifier, HudBar> hud,
                              Map<Identifier, BiomeEffect> biomes, Map<Identifier, HeatSource> heatSources,
                              List<MovementHook> movement, @Nullable FoodSpoilage foodSpoilage) {
            this(enchantments, hud, biomes, heatSources, movement, List.copyOf(hud.values()), foodSpoilage);
        }
    }

    private static final class Builder implements Registration {
        private final String id;
        private final Map<Identifier, SoulEnchantment> enchantments = new LinkedHashMap<>();
        private final Map<Identifier, HudBar> hud = new LinkedHashMap<>();
        private final Map<Identifier, BiomeEffect> biomes = new LinkedHashMap<>();
        private final Map<Identifier, HeatSource> heatSources = new LinkedHashMap<>();
        private final List<MovementHook> movement = new ArrayList<>();
        private @Nullable FoodSpoilage spoilage;
        private boolean closed;
        private int count;

        private Builder(String id) {
            this.id = id;
        }

        private void checkOpen() {
            if (closed || ++count > MAX_CONTRIBUTIONS) {
                throw new IllegalStateException("SE addon registration closed or limit exceeded for " + id);
            }
        }

        @Override
        public void registerEnchantment(SoulEnchantment enchantment) {
            checkOpen();
            enchantments.put(enchantment.id(), enchantment);
        }

        @Override
        public void registerHUD(HudBar bar) {
            checkOpen();
            hud.put(bar.id(), bar);
        }

        @Override
        public void registerBiomeEffect(Identifier biome, BiomeEffect effect) {
            checkOpen();
            biomes.put(Objects.requireNonNull(biome), Objects.requireNonNull(effect));
        }

        @Override
        public void registerHeatSource(Identifier block, HeatSource source) {
            checkOpen();
            heatSources.put(Objects.requireNonNull(block), Objects.requireNonNull(source));
        }

        @Override
        public void onPlayerMove(Consumer<ServerPlayer> callback) {
            checkOpen();
            movement.add(new MovementHook(id, Objects.requireNonNull(callback)));
        }

        @Override
        public void registerFoodSpoilage(FoodSpoilage spoilage) {
            checkOpen();
            if (this.spoilage != null) {
                throw new IllegalStateException("Food spoilage is already registered for " + id);
            }
            this.spoilage = Objects.requireNonNull(spoilage);
        }
    }

    private static final class MovementHook {
        private final String id;
        private volatile @Nullable Consumer<ServerPlayer> callback;

        private MovementHook(String id, Consumer<ServerPlayer> callback) {
            this.id = id;
            this.callback = callback;
        }

        private void invoke(ServerPlayer player) {
            var handler = callback;
            if (handler != null) {
                try {
                    handler.accept(player);
                } catch (RuntimeException | StackOverflowError error) {
                    callback = null;
                    Survival_elements.LOGGER.error("Disabled onPlayerMove callback in SE addon {}", id, error);
                }
            }
        }
    }
}
