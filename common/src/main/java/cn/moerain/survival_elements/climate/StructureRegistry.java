package cn.moerain.survival_elements.climate;

import cn.moerain.survival_elements.Survival_elements;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import dev.architectury.event.events.common.LifecycleEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.LevelResource;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * World-side registry of player-confirmed ice cellars and greenhouses.
 *
 * <p>The registrations are written to {@code <world>/survival_elements/structures.json}
 * so they survive restarts and chunk unloads. Each player may own at most
 * {@link #LIMIT} structures of each kind, while a structure only needs to be
 * registered once for its effect to apply.</p>
 */
public final class StructureRegistry {
    public static final int LIMIT = 16;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
            .setStrictness(Strictness.STRICT).create();
    private static final Map<String, RegisteredStructure> STRUCTURES = new HashMap<>();
    private static final Map<UUID, Set<String>> DECLINED = new HashMap<>();

    private static Path file;
    private static boolean loaded;

    private StructureRegistry() {
    }

    public static void init() {
        LifecycleEvent.SERVER_STARTED.register(StructureRegistry::load);
        LifecycleEvent.SERVER_STOPPING.register(server -> save());
    }

    public static String key(StructureKind kind, Identifier dimension, BlockPos min) {
        return kind.id() + "|" + dimension + "|" + min.asLong();
    }

    public static void load(MinecraftServer server) {
        Path path = server.getWorldPath(LevelResource.ROOT)
                .resolve("survival_elements/structures.json");
        if (loaded && path.equals(file)) {
            return;
        }
        file = path;
        loaded = true;
        STRUCTURES.clear();
        DECLINED.clear();
        if (Files.notExists(path)) {
            return;
        }
        try {
            JsonObject root = GSON.fromJson(Files.readString(path), JsonObject.class);
            if (root == null) {
                return;
            }
            JsonArray structures = root.getAsJsonArray("structures");
            if (structures != null) {
                for (JsonElement element : structures) {
                    readStructure(element);
                }
            }
            JsonArray declined = root.getAsJsonArray("declined");
            if (declined != null) {
                for (JsonElement element : declined) {
                    if (!element.isJsonObject()) {
                        continue;
                    }
                    JsonObject object = element.getAsJsonObject();
                    UUID player = parseUuid(string(object, "player"));
                    if (player == null) {
                        continue;
                    }
                    JsonArray keys = object.getAsJsonArray("keys");
                    if (keys == null) {
                        continue;
                    }
                    Set<String> set = DECLINED.computeIfAbsent(player, ignored -> new HashSet<>());
                    for (JsonElement key : keys) {
                        set.add(key.getAsString());
                    }
                }
            }
        } catch (IOException | RuntimeException error) {
            Survival_elements.LOGGER.warn("Could not read registered structures {}", path, error);
        }
    }

    private static void readStructure(JsonElement element) {
        if (!element.isJsonObject()) {
            return;
        }
        JsonObject object = element.getAsJsonObject();
        StructureKind kind = StructureKind.byId(string(object, "kind"));
        Identifier dimension = Identifier.tryParse(string(object, "dimension"));
        UUID owner = parseUuid(string(object, "owner"));
        if (kind == null || dimension == null || owner == null) {
            return;
        }
        BlockPos min = new BlockPos(number(object, "minX"), number(object, "minY"), number(object, "minZ"));
        BlockPos max = new BlockPos(number(object, "maxX"), number(object, "maxY"), number(object, "maxZ"));
        RegisteredStructure structure = new RegisteredStructure(kind, dimension, min, max, owner);
        STRUCTURES.put(key(kind, dimension, min), structure);
    }

    public static void ensureLoaded(MinecraftServer server) {
        if (!loaded || file == null) {
            load(server);
        }
    }

    public static @Nullable RegisteredStructure find(StructureKind kind, Identifier dimension, BlockPos min) {
        return STRUCTURES.get(key(kind, dimension, min));
    }

    public static boolean isRegistered(StructureKind kind, Identifier dimension, BlockPos min) {
        return STRUCTURES.containsKey(key(kind, dimension, min));
    }

    public static @Nullable RegisteredStructure inside(ServerLevel level, BlockPos pos, StructureKind kind) {
        Identifier dimension = level.dimension().identifier();
        for (RegisteredStructure structure : STRUCTURES.values()) {
            if (structure.kind() == kind && structure.dimension().equals(dimension)
                    && structure.contains(pos)) {
                return structure;
            }
        }
        return null;
    }

    public static @Nullable RegisteredStructure touching(ServerLevel level, BlockPos pos, StructureKind kind) {
        Identifier dimension = level.dimension().identifier();
        for (RegisteredStructure structure : STRUCTURES.values()) {
            if (structure.kind() == kind && structure.dimension().equals(dimension)
                    && structure.touches(pos)) {
                return structure;
            }
        }
        return null;
    }

    public static List<RegisteredStructure> structures(StructureKind kind) {
        List<RegisteredStructure> result = new ArrayList<>();
        for (RegisteredStructure structure : STRUCTURES.values()) {
            if (structure.kind() == kind) {
                result.add(structure);
            }
        }
        return result;
    }

    public static int ownerCount(UUID player, StructureKind kind) {
        int count = 0;
        for (RegisteredStructure structure : STRUCTURES.values()) {
            if (structure.kind() == kind && structure.owner().equals(player)) {
                count++;
            }
        }
        return count;
    }

    public static boolean register(UUID owner, Identifier dimension, StructureKind kind,
                                   BlockPos min, BlockPos max) {
        String key = key(kind, dimension, min);
        if (STRUCTURES.containsKey(key)) {
            return true;
        }
        if (ownerCount(owner, kind) >= LIMIT) {
            return false;
        }
        STRUCTURES.put(key, new RegisteredStructure(kind, dimension,
                min.immutable(), max.immutable(), owner));
        save();
        return true;
    }

    public static boolean declined(UUID player, String key) {
        Set<String> keys = DECLINED.get(player);
        return keys != null && keys.contains(key);
    }

    public static void decline(UUID player, String key) {
        DECLINED.computeIfAbsent(player, ignored -> new HashSet<>()).add(key);
        save();
    }

    private static void save() {
        if (file == null) {
            return;
        }
        try {
            JsonObject root = new JsonObject();
            JsonArray structures = new JsonArray();
            for (RegisteredStructure structure : STRUCTURES.values()) {
                JsonObject object = new JsonObject();
                object.addProperty("kind", structure.kind().id());
                object.addProperty("dimension", structure.dimension().toString());
                object.addProperty("minX", structure.min().getX());
                object.addProperty("minY", structure.min().getY());
                object.addProperty("minZ", structure.min().getZ());
                object.addProperty("maxX", structure.max().getX());
                object.addProperty("maxY", structure.max().getY());
                object.addProperty("maxZ", structure.max().getZ());
                object.addProperty("owner", structure.owner().toString());
                structures.add(object);
            }
            root.add("structures", structures);
            JsonArray declined = new JsonArray();
            for (Map.Entry<UUID, Set<String>> entry : DECLINED.entrySet()) {
                JsonObject object = new JsonObject();
                object.addProperty("player", entry.getKey().toString());
                JsonArray keys = new JsonArray();
                for (String key : entry.getValue()) {
                    keys.add(key);
                }
                object.add("keys", keys);
                declined.add(object);
            }
            root.add("declined", declined);
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(root) + "\n");
        } catch (IOException error) {
            Survival_elements.LOGGER.warn("Could not save registered structures {}", file, error);
        }
    }

    private static String string(JsonObject object, String name) {
        JsonElement element = object.get(name);
        return element == null || element.isJsonNull() ? "" : element.getAsString();
    }

    private static int number(JsonObject object, String name) {
        JsonElement element = object.get(name);
        return element == null || element.isJsonNull() ? 0 : element.getAsInt();
    }

    private static @Nullable UUID parseUuid(String value) {
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException error) {
            return null;
        }
    }
}
