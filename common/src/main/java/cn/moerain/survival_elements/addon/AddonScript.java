package cn.moerain.survival_elements.addon;

import cn.moerain.survival_elements.api.SurvivalElementsApi;
import cn.moerain.survival_elements.api.SurvivalElementsApi.BiomeEffect;
import cn.moerain.survival_elements.api.SurvivalElementsApi.FoodSpoilage;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HeatSource;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudBar;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudSide;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudStat;
import cn.moerain.survival_elements.api.SurvivalElementsApi.Registration;
import cn.moerain.survival_elements.api.SurvivalElementsApi.SoulEnchantment;
import cn.moerain.survival_elements.sanity.SanityState;
import cn.moerain.survival_elements.sanity.SanitySystem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import org.jspecify.annotations.Nullable;
import org.mozilla.javascript.BaseFunction;
import org.mozilla.javascript.Context;
import org.mozilla.javascript.ContextAction;
import org.mozilla.javascript.ContextFactory;
import org.mozilla.javascript.Function;
import org.mozilla.javascript.NativeArray;
import org.mozilla.javascript.NativeObject;
import org.mozilla.javascript.Scriptable;
import org.mozilla.javascript.ScriptableObject;
import org.mozilla.javascript.Undefined;
import org.mozilla.javascript.json.JsonParser;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;

final class AddonScript {
    private static final ScriptContexts CONTEXTS = new ScriptContexts();
    private static final int CONSTANT = ScriptableObject.READONLY | ScriptableObject.PERMANENT;
    private static final int STARTUP_BUDGET = 150_000;
    private static final int MOVE_BUDGET = 12_000;

    private final String id;
    private final Map<String, String> configs;
    private final ScriptableObject scope;
    private @Nullable Registration registration;
    private boolean registered;
    private @Nullable ServerPlayer activePlayer;
    private @Nullable Scriptable activeHandle;
    private float pendingSanity;

    private AddonScript(Context context, AddonArchive archive, Registration registration) {
        id = archive.manifest().id();
        configs = archive.configs();
        this.registration = registration;
        scope = context.initSafeStandardObjects(null, true);
        var api = newObject();
        bind(api, "registerAddon", (receiver, args) -> registerAddon(object(arg(args, 0))));
        bind(api, "registerEnchantment", (receiver, args) -> registerEnchantment(object(arg(args, 0))));
        bind(api, "registerHUD", (receiver, args) -> registerHud(object(arg(args, 0))));
        bind(api, "registerBiomeEffect", (receiver, args) -> registerBiome(object(arg(args, 0))));
        bind(api, "registerHeatSource", (receiver, args) -> registerHeatSource(object(arg(args, 0))));
        bind(api, "registerFoodSpoilage", (receiver, args) -> registerFoodSpoilage(object(arg(args, 0))));
        bind(api, "getConfig", (receiver, args) -> getConfig(string(arg(args, 0))));
        bind(api, "getTemperature", (receiver, args) -> SurvivalElementsApi.getTemperature(player(arg(args, 0))));
        bind(api, "getHumidity", (receiver, args) -> SurvivalElementsApi.getHumidity(player(arg(args, 0))));
        bind(api, "getHunger", (receiver, args) -> SurvivalElementsApi.getHunger(player(arg(args, 0))));
        bind(api, "getSaturation", (receiver, args) -> SurvivalElementsApi.getSaturation(player(arg(args, 0))));
        bind(api, "getArmor", (receiver, args) -> SurvivalElementsApi.getArmor(player(arg(args, 0))));
        bind(api, "getOxygen", (receiver, args) -> SurvivalElementsApi.getOxygen(player(arg(args, 0))));
        bind(api, "getMaxOxygen", (receiver, args) -> SurvivalElementsApi.getMaxOxygen(player(arg(args, 0))));
        bind(api, "getLuck", (receiver, args) -> SurvivalElementsApi.getLuck(player(arg(args, 0))));
        bind(api, "getSanity", (receiver, args) -> {
            player(arg(args, 0));
            return pendingSanity;
        });
        bind(api, "addSanity", (receiver, args) -> {
            player(arg(args, 0));
            pendingSanity = (float) Math.clamp(pendingSanity + number(arg(args, 1)), 0.0, SanityState.MAX);
            return pendingSanity;
        });
        api.sealObject();
        scope.defineProperty("SE", api, CONSTANT);
    }

    static void load(AddonArchive archive, Registration registration) {
        CONTEXTS.run(STARTUP_BUDGET, context -> {
            var runtime = new AddonScript(context, archive, registration);
            try {
                context.evaluateString(runtime.scope, Objects.requireNonNull(archive.script()),
                        archive.manifest().id() + ":" + archive.manifest().entrypoint(), 1, null);
                if (!runtime.registered) {
                    throw new IllegalArgumentException("Entrypoint did not call SE.registerAddon");
                }
            } finally {
                runtime.registration = null;
            }
            return null;
        });
    }

    private Object registerAddon(Scriptable definition) {
        Registration startup = startup();
        if (registered || !id.equals(string(property(definition, "id")))) {
            throw Context.reportRuntimeError("Register exactly once with the id from manifest.json");
        }
        Object callback = property(definition, "onPlayerMove");
        if (callback instanceof Function move) {
            startup.onPlayerMove(player -> invokeMove(move, definition, player));
        } else if (callback != Undefined.instance) {
            throw Context.reportRuntimeError("onPlayerMove must be a function");
        }
        registered = true;
        return Undefined.instance;
    }

    private Object registerEnchantment(Scriptable definition) {
        startup().registerEnchantment(new SoulEnchantment(identifier(property(definition, "id")),
                integer(property(definition, "sanityCost")), integer(property(definition, "xpCost", 0)),
                integer(property(definition, "xpFromLevel", 1))));
        return Undefined.instance;
    }

    private Object registerHud(Scriptable definition) {
        startup().registerHUD(new HudBar(identifier(property(definition, "id")), string(property(definition, "label")),
                HudSide.valueOf(string(property(definition, "side")).toUpperCase(Locale.ROOT)),
                HudStat.valueOf(string(property(definition, "stat")).toUpperCase(Locale.ROOT)),
                integer(property(definition, "color", 0x487854))));
        return Undefined.instance;
    }

    private Object registerBiome(Scriptable definition) {
        startup().registerBiomeEffect(identifier(property(definition, "biome")), new BiomeEffect(
                (float) number(property(definition, "temperatureOffset", 0)),
                (float) number(property(definition, "humidityPerSecond", 0))));
        return Undefined.instance;
    }

    private Object registerHeatSource(Scriptable definition) {
        Object lit = property(definition, "litOnly", false);
        if (!(lit instanceof Boolean litOnly)) {
            throw Context.reportRuntimeError("litOnly must be a boolean");
        }
        startup().registerHeatSource(identifier(property(definition, "block")),
                new HeatSource((float) number(property(definition, "strength")), litOnly));
        return Undefined.instance;
    }

    private Object registerFoodSpoilage(Scriptable definition) {
        FoodSpoilage defaults = FoodSpoilage.defaults();
        startup().registerFoodSpoilage(new FoodSpoilage(
                integer(property(definition, "lifetimeTicks", defaults.lifetimeTicks())),
                integer(property(definition, "coldPercent", defaults.coldPercent())),
                identifier(property(definition, "meatResult", defaults.meatResult().toString())),
                identifier(property(definition, "vegetableResult", defaults.vegetableResult().toString())),
                identifiers(property(definition, "meatItems"), "meatItems"),
                identifiers(property(definition, "exemptItems"), "exemptItems"),
                lifetimes(property(definition, "lifetimes"))));
        return Undefined.instance;
    }

    private Registration startup() {
        Registration current = registration;
        if (current == null) {
            throw Context.reportRuntimeError("Extensions can only register from their entrypoint at startup");
        }
        return current;
    }

    private Object getConfig(String path) {
        String json = configs.get(path);
        if (json == null) {
            return Undefined.instance;
        }
        try {
            return new JsonParser(Context.getCurrentContext(), scope).parseValue(json);
        } catch (JsonParser.ParseException error) {
            throw Context.reportRuntimeError("Invalid config " + path + ": " + error.getMessage());
        }
    }

    private synchronized void invokeMove(Function function, Scriptable definition, ServerPlayer player) {
        CONTEXTS.run(MOVE_BUDGET, context -> {
            var handle = newObject();
            bind(handle, "isWearingSoulSpeedBoots", (receiver, args) -> SanitySystem.soulSpeedLevel(player(receiver)) > 0);
            bind(handle, "isWalkingOnSoulSand", (receiver, args) -> ground(receiver).is(Blocks.SOUL_SAND));
            bind(handle, "isWalkingOnSoulSoil", (receiver, args) -> ground(receiver).is(Blocks.SOUL_SOIL));
            bind(handle, "isWalkingOn", (receiver, args) ->
                    BuiltInRegistries.BLOCK.getKey(ground(receiver).getBlock()).equals(identifier(arg(args, 0))));
            handle.sealObject();
            float before = SurvivalElementsApi.getSanity(player);
            activePlayer = player;
            activeHandle = handle;
            pendingSanity = before;
            try {
                function.call(context, scope, definition, new Object[]{handle});
                SurvivalElementsApi.addSanity(player, pendingSanity - before);
            } finally {
                activePlayer = null;
                activeHandle = null;
            }
            return null;
        });
    }

    private net.minecraft.world.level.block.state.BlockState ground(Scriptable receiver) {
        ServerPlayer player = player(receiver);
        return player.onGround() && !player.isPassenger()
                ? player.level().getBlockState(player.getOnPos()) : Blocks.AIR.defaultBlockState();
    }

    private ServerPlayer player(Object handle) {
        ServerPlayer player = activePlayer;
        if (player == null || handle != activeHandle) {
            throw Context.reportRuntimeError("Player is only valid during the current onPlayerMove callback");
        }
        return player;
    }

    private NativeObject newObject() {
        var object = new NativeObject();
        object.setParentScope(scope);
        object.setPrototype(ScriptableObject.getObjectPrototype(scope));
        return object;
    }

    private void bind(ScriptableObject object, String name, BiFunction<Scriptable, Object[], Object> binding) {
        var function = new BaseFunction(scope, ScriptableObject.getFunctionPrototype(scope)) {
            @Override
            public Object call(Context context, Scriptable callScope, Scriptable receiver, Object[] args) {
                try {
                    return binding.apply(receiver, args);
                } catch (IllegalArgumentException | IllegalStateException error) {
                    throw Context.reportRuntimeError(error.getMessage());
                }
            }
        };
        function.sealObject();
        object.defineProperty(name, function, CONSTANT);
    }

    private static Object arg(Object[] args, int i) {
        return i < args.length ? args[i] : Undefined.instance;
    }

    private static Scriptable object(Object value) {
        if (value instanceof NativeObject object) {
            return object;
        }
        throw Context.reportRuntimeError("Expected an object");
    }

    private static Object property(Scriptable definition, String name) {
        return property(definition, name, Undefined.instance);
    }

    private static Object property(Scriptable definition, String name, Object fallback) {
        Object value = ScriptableObject.getProperty(definition, name);
        return value == Scriptable.NOT_FOUND || value == Undefined.instance ? fallback : value;
    }

    private static String string(Object value) {
        if (value instanceof CharSequence text && text.length() <= 240) {
            return text.toString();
        }
        throw Context.reportRuntimeError("Expected a string of at most 240 characters");
    }

    private static Identifier identifier(Object value) {
        return Identifier.parse(string(value));
    }

    private static Set<Identifier> identifiers(Object value, String field) {
        if (value == Undefined.instance) {
            return Set.of();
        }
        if (!(value instanceof NativeArray array)) {
            throw Context.reportRuntimeError(field + " must be an array of item IDs");
        }
        long length = array.getLength();
        if (length > 512) {
            throw Context.reportRuntimeError(field + " has too many entries");
        }
        Set<Identifier> ids = new LinkedHashSet<>();
        for (int i = 0; i < (int) length; i++) {
            ids.add(identifier(array.get(i, array)));
        }
        return ids;
    }

    private static Map<Identifier, Integer> lifetimes(Object value) {
        if (value == Undefined.instance) {
            return Map.of();
        }
        Scriptable definition = object(value);
        Object[] keys = definition.getIds();
        if (keys.length > 512) {
            throw Context.reportRuntimeError("lifetimes has too many entries");
        }
        Map<Identifier, Integer> lifetimes = new LinkedHashMap<>();
        for (Object key : keys) {
            if (!(key instanceof CharSequence text)) {
                throw Context.reportRuntimeError("lifetimes keys must be item IDs");
            }
            String id = text.toString();
            lifetimes.put(Identifier.parse(id), integer(ScriptableObject.getProperty(definition, id)));
        }
        return lifetimes;
    }

    private static double number(Object value) {
        if (value instanceof Number number && Double.isFinite(number.doubleValue())) {
            return number.doubleValue();
        }
        throw Context.reportRuntimeError("Expected a finite number");
    }

    private static int integer(Object value) {
        double number = number(value);
        if (number != (int) number) {
            throw Context.reportRuntimeError("Expected an integer");
        }
        return (int) number;
    }

    private static final class ScriptContexts extends ContextFactory {
        private final Object budgetKey = new Object();

        @Override
        protected Context makeContext() {
            Context context = super.makeContext();
            context.setLanguageVersion(Context.VERSION_ES6);
            context.setInterpretedMode(true);
            context.setMaximumInterpreterStackDepth(128);
            context.setInstructionObserverThreshold(512);
            context.setClassShutter(name -> false);
            return context;
        }

        @Override
        protected void observeInstructionCount(Context context, int instructions) {
            int remaining = (int) context.getThreadLocal(budgetKey) - instructions;
            if (remaining <= 0) {
                throw new InstructionLimit();
            }
            context.putThreadLocal(budgetKey, remaining);
        }

        private <T> T run(int budget, ContextAction<T> action) {
            try {
                return call(context -> {
                    context.putThreadLocal(budgetKey, budget);
                    try {
                        return action.run(context);
                    } finally {
                        context.removeThreadLocal(budgetKey);
                    }
                });
            } catch (InstructionLimit error) {
                throw new IllegalStateException("SE addon JavaScript exceeded the instruction budget");
            }
        }
    }

    private static final class InstructionLimit extends Error {
    }
}
