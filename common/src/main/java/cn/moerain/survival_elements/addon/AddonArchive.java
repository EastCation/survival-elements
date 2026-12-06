package cn.moerain.survival_elements.addon;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

record AddonArchive(Path path, Manifest manifest, Map<String, byte[]> resources, Map<String, String> configs,
                    @Nullable String script, long unpackedSize) {
    static final int CONFIG_LIMIT = 256 * 1024;
    private static final int ARCHIVE_LIMIT = 64 * 1024 * 1024;
    private static final int FILE_LIMIT = 16 * 1024 * 1024;
    private static final int JSON_LIMIT = 2 * 1024 * 1024;
    private static final int ENTRY_LIMIT = 4096;
    private static final Pattern PATH_PART = Pattern.compile("[a-zA-Z0-9_.-]+");
    private static final Gson JSON = new GsonBuilder().setStrictness(Strictness.STRICT).create();

    static AddonArchive read(Path path) throws IOException {
        if (Files.size(path) > ARCHIVE_LIMIT) {
            throw new IOException("ZIP exceeds 64 MiB");
        }
        Map<String, byte[]> resources = new HashMap<>();
        Map<String, String> configs = new HashMap<>();
        Map<String, String> scripts = new HashMap<>();
        Set<String> paths = new HashSet<>();
        Manifest manifest = null;
        long unpacked = 0;
        try (ZipFile zip = new ZipFile(path.toFile(), StandardCharsets.UTF_8)) {
            if (zip.size() > ENTRY_LIMIT) {
                throw new IOException("ZIP contains more than " + ENTRY_LIMIT + " entries");
            }
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String name = safePath(entry.getName(), entry.isDirectory());
                if (!paths.add(name.toLowerCase(Locale.ROOT))) {
                    throw new IOException("Duplicate ZIP path: " + name);
                }
                if (entry.isDirectory()) {
                    continue;
                }
                long size = entry.getSize();
                if (size < 0 || size > FILE_LIMIT || (unpacked += size) > ARCHIVE_LIMIT) {
                    throw new IOException("ZIP exceeds uncompressed size limit at " + name);
                }
                if (name.equals("manifest.json")) {
                    manifest = Manifest.parse(json(readText(zip, entry), name).getAsJsonObject());
                } else if (name.startsWith("config/") && name.endsWith(".json")) {
                    String text = readText(zip, entry);
                    json(text, name);
                    configs.put(name, text);
                } else if (name.startsWith("scripts/") && name.endsWith(".js")) {
                    scripts.put(name, readText(zip, entry));
                } else if (name.startsWith("assets/") || name.startsWith("data/")) {
                    String resource = resourcePath(name);
                    try (InputStream input = zip.getInputStream(entry)) {
                        byte[] content = readBytes(input, name.endsWith(".json") || name.endsWith(".mcmeta") ? JSON_LIMIT : FILE_LIMIT);
                        if (content.length != size) {
                            throw new IOException("Incorrect ZIP entry size: " + name);
                        }
                        if (name.endsWith(".json") || name.endsWith(".mcmeta")) {
                            json(utf8(content), name);
                        }
                        if (resources.putIfAbsent(resource, content) != null) {
                            throw new IOException("Duplicate Minecraft resource: " + resource);
                        }
                    }
                }
            }
        }
        if (manifest == null) {
            throw new IOException("Missing manifest.json at the ZIP root");
        }
        String script = manifest.entrypoint() == null ? null : scripts.get(manifest.entrypoint());
        if (manifest.entrypoint() != null && script == null) {
            throw new IOException("Missing JavaScript entrypoint: " + manifest.entrypoint());
        }
        return new AddonArchive(path, manifest, Map.copyOf(resources), Map.copyOf(configs), script, unpacked);
    }

    private static String safePath(String name, boolean directory) throws IOException {
        String path = directory ? name.substring(0, name.length() - 1) : name;
        if (path.isEmpty() || path.length() > 240) {
            throw new IOException("Invalid ZIP path length");
        }
        for (String part : path.split("/", -1)) {
            if (!PATH_PART.matcher(part).matches() || part.equals(".") || part.equals("..")) {
                throw new IOException("Unsafe ZIP path: " + name);
            }
        }
        return path;
    }

    private static String resourcePath(String name) throws IOException {
        String[] parts = name.split("/", 3);
        if (parts.length != 3 || Identifier.tryBuild(parts[1], parts[2]) == null) {
            throw new IOException("Invalid Minecraft resource path: " + name);
        }
        String path = parts[2];
        if (parts[0].equals("data")) {
            // Accept the spellings from early SE addon examples as well as the current vanilla paths.
            if (path.startsWith("recipes/")) {
                path = "recipe/" + path.substring("recipes/".length());
            } else if (path.startsWith("loot_tables/")) {
                path = "loot_table/" + path.substring("loot_tables/".length());
            }
        }
        return parts[0] + "/" + parts[1] + "/" + path;
    }

    private static String readText(ZipFile zip, ZipEntry entry) throws IOException {
        try (InputStream input = zip.getInputStream(entry)) {
            byte[] content = readBytes(input, CONFIG_LIMIT);
            if (content.length != entry.getSize()) {
                throw new IOException("Incorrect ZIP entry size: " + entry.getName());
            }
            return utf8(content);
        }
    }

    static byte[] readBytes(InputStream input, int max) throws IOException {
        byte[] data = input.readNBytes(max + 1);
        if (data.length > max) {
            throw new IOException("File exceeds " + max + " bytes");
        }
        return data;
    }

    static String utf8(byte[] content) throws IOException {
        return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(content)).toString();
    }

    static JsonElement json(String text, String name) {
        JsonElement element = JSON.fromJson(text, JsonElement.class);
        if (element == null || element.isJsonNull()) {
            throw new IllegalArgumentException("Empty JSON in " + name);
        }
        return element;
    }

    static List<String> ids(JsonObject json, String key) {
        if (!json.has(key)) {
            return List.of();
        }
        var array = GsonHelper.getAsJsonArray(json, key);
        List<String> ids = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (JsonElement value : array) {
            String id = GsonHelper.convertToString(value, key);
            if (!AddonRegistry.validId(id) || !seen.add(id)) {
                throw new IllegalArgumentException("Invalid or repeated ID in " + key + ": " + id);
            }
            ids.add(id);
        }
        return List.copyOf(ids);
    }

    record Manifest(String id, String name, String version, String seVersion, List<String> dependencies,
                    @Nullable String entrypoint) {
        private static Manifest parse(JsonObject root) throws IOException {
            String id = GsonHelper.getAsString(root, "id");
            String name = GsonHelper.getAsString(root, "name");
            String version = GsonHelper.getAsString(root, "version");
            String seVersion = GsonHelper.getAsString(root, "se_version");
            if (!AddonRegistry.validId(id) || name.isBlank() || name.length() > 128
                    || version.isBlank() || version.length() > 64 || seVersion.isBlank() || seVersion.length() > 64) {
                throw new IOException("Invalid addon id, name or version in manifest.json");
            }
            String entrypoint = null;
            if (root.has("entrypoint")) {
                entrypoint = safePath(GsonHelper.getAsString(root, "entrypoint"), false);
                if (!entrypoint.startsWith("scripts/") || !entrypoint.endsWith(".js")) {
                    throw new IOException("Entrypoint must be a .js file in scripts/");
                }
            }
            return new Manifest(id, name, version, seVersion, ids(root, "dependencies"), entrypoint);
        }
    }
}
