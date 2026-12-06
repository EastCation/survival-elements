package cn.moerain.survival_elements.addon;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.api.SurvivalElementsApi;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.Strictness;
import dev.architectury.platform.Platform;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

public final class AddonLoader {
    private static final long TOTAL_LIMIT = 192L * 1024 * 1024;
    private static final int MAX_ARCHIVES = 128;
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().setStrictness(Strictness.STRICT).create();
    private static volatile Map<PackType, Pack> packs = Map.of();
    private static volatile AddonLoader instance;

    private final String version;
    private final Options options;
    private final Map<String, AddonArchive> available = new HashMap<>();
    private final Map<String, Boolean> results = new HashMap<>();
    private final Set<String> loading = new LinkedHashSet<>();
    private final List<AddonArchive> loaded = new ArrayList<>();

    private AddonLoader(String version, Options options) {
        this.version = version;
        this.options = options;
    }

    public static void init() {
        Path directory = Platform.getGameFolder().resolve("se");
        Path settings = Platform.getConfigFolder().resolve("survival-elements/addons.json");
        var loader = new AddonLoader(Platform.getMod(Survival_elements.MOD_ID).getVersion(), Options.read(settings, directory));
        instance = loader;
        try {
            Files.createDirectories(directory);
            loader.scan(directory);
            loader.available.keySet().stream().sorted(Comparator.comparingInt(loader.options::priority)
                    .thenComparing(Comparator.naturalOrder())).forEach(loader::load);
            packs = AddonPack.create(loader.loaded);
        } catch (IOException | RuntimeException error) {
            Survival_elements.LOGGER.error("Could not load SE addons from {}", directory, error);
        }
    }

    /** Discovered ZIP add-ons in deterministic ID order, including disabled entries. */
    public static List<AddonInfo> addons() {
        AddonLoader loader = instance;
        if (loader == null) {
            return List.of();
        }
        List<AddonInfo> addons = new ArrayList<>();
        for (AddonArchive archive : loader.available.values()) {
            var manifest = archive.manifest();
            addons.add(new AddonInfo(manifest.id(), manifest.name(), manifest.version(),
                    !loader.options.disabled().contains(manifest.id()),
                    Boolean.TRUE.equals(loader.results.get(manifest.id()))));
        }
        addons.sort(Comparator.comparing(AddonInfo::id));
        return List.copyOf(addons);
    }

    /** Persist an add-on toggle. The change applies on the next game start. */
    public static void setAddonEnabled(String id, boolean enabled) {
        AddonLoader loader = instance;
        if (loader != null) {
            loader.options.setEnabled(id, enabled);
        }
    }

    public static Path directory() {
        AddonLoader loader = instance;
        return loader == null ? Platform.getGameFolder().resolve("se") : loader.options.directory();
    }

    public record AddonInfo(String id, String name, String version, boolean enabled, boolean loaded) {
    }

    public static void supplyPack(PackType type, Consumer<Pack> output) {
        Pack pack = packs.get(type);
        if (pack != null) {
            output.accept(pack);
        }
    }

    private void scan(Path directory) throws IOException {
        List<Path> archives;
        try (var files = Files.list(directory)) {
            archives = files.filter(file -> Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)
                            && file.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip"))
                    .sorted().limit(MAX_ARCHIVES + 1L).toList();
        }
        if (archives.size() > MAX_ARCHIVES) {
            Survival_elements.LOGGER.warn("Only the first {} ZIPs in {} will be checked", MAX_ARCHIVES, directory);
        }
        Set<String> duplicates = new HashSet<>();
        long unpacked = 0;
        for (Path file : archives.stream().limit(MAX_ARCHIVES).toList()) {
            try {
                var archive = AddonArchive.read(file);
                String id = archive.manifest().id();
                if (duplicates.contains(id) || available.containsKey(id)) {
                    available.remove(id);
                    duplicates.add(id);
                    Survival_elements.LOGGER.warn("Rejected duplicate SE addon ID {} in {}", id, file.getFileName());
                } else if (unpacked + archive.unpackedSize() > TOTAL_LIMIT) {
                    Survival_elements.LOGGER.warn("Skipped {}: SE addons exceed the total ZIP memory limit", file.getFileName());
                } else {
                    available.put(id, archive);
                    unpacked += archive.unpackedSize();
                }
            } catch (IOException | RuntimeException | StackOverflowError error) {
                Survival_elements.LOGGER.warn("Skipped invalid SE addon {}: {}", file.getFileName(), error.toString());
            }
        }
    }

    private boolean load(String id) {
        Boolean result = results.get(id);
        if (result != null) {
            return result;
        }
        AddonArchive archive = available.get(id);
        if (archive == null || options.disabled().contains(id)) {
            return false;
        }
        if (!loading.add(id)) {
            Survival_elements.LOGGER.warn("SE addon dependency cycle: {} -> {}", loading, id);
            return false;
        }
        boolean succeeded = false;
        try {
            var manifest = archive.manifest();
            if (!compatible(manifest.seVersion(), version)) {
                Survival_elements.LOGGER.warn("Skipped SE addon {}: requires SE {}, installed {}", id, manifest.seVersion(), version);
                return false;
            }
            for (String dependency : manifest.dependencies()) {
                if (!load(dependency)) {
                    Survival_elements.LOGGER.warn("Skipped SE addon {}: dependency {} did not load", id, dependency);
                    return false;
                }
            }
            SurvivalElementsApi.registerAddon(id, registration -> {
                if (archive.script() != null) {
                    AddonScript.load(archive, registration);
                }
            });
            loaded.add(archive);
            succeeded = true;
            Survival_elements.LOGGER.info("Loaded SE addon {} ({}) {}", manifest.name(), id, manifest.version());
            return true;
        } catch (RuntimeException | StackOverflowError error) {
            Survival_elements.LOGGER.warn("Skipped SE addon {} from {}", id, archive.path().getFileName(), error);
            return false;
        } finally {
            loading.remove(id);
            results.put(id, succeeded);
        }
    }

    private static boolean compatible(String required, String installed) {
        return required.equals("*") || normalizeVersion(required).equals(normalizeVersion(installed));
    }

    private static String normalizeVersion(String version) {
        // Minecraft loader metadata can spell 1.0.0 as 1.0.
        if (version.matches("[0-9]+(?:\\.[0-9]+){0,2}")) {
            return switch (version.split("\\.").length) {
                case 1 -> version + ".0.0";
                case 2 -> version + ".0";
                default -> version;
            };
        }
        return version;
    }

    private static final class Options {
        private final Path file;
        private final Path directory;
        private final Set<String> disabled;
        private final List<String> loadOrder;

        private Options(Path file, Path directory, Set<String> disabled, List<String> loadOrder) {
            this.file = file;
            this.directory = directory;
            this.disabled = new LinkedHashSet<>(disabled);
            this.loadOrder = new ArrayList<>(loadOrder);
        }

        private static Options read(Path file, Path directory) {
            Set<String> disabled = Set.of();
            List<String> loadOrder = List.of();
            try {
                Files.createDirectories(file.getParent());
                if (Files.notExists(file)) {
                    new Options(file, directory, Set.of(), List.of()).write();
                } else {
                    try (var input = Files.newInputStream(file)) {
                        String text = AddonArchive.utf8(AddonArchive.readBytes(input, AddonArchive.CONFIG_LIMIT));
                        var json = AddonArchive.json(text, file.getFileName().toString()).getAsJsonObject();
                        disabled = Set.copyOf(AddonArchive.ids(json, "disabled"));
                        loadOrder = AddonArchive.ids(json, "load_order");
                    }
                }
            } catch (IOException | RuntimeException error) {
                Survival_elements.LOGGER.warn("Could not read SE addon settings {}, using defaults", file, error);
            }
            return new Options(file, directory, disabled, loadOrder);
        }

        private Path directory() {
            return directory;
        }

        private Set<String> disabled() {
            return disabled;
        }

        private synchronized void setEnabled(String id, boolean enabled) {
            boolean changed = enabled ? disabled.remove(id) : disabled.add(id);
            if (changed) {
                write();
            }
        }

        private void write() {
            try {
                JsonObject root = new JsonObject();
                JsonArray disabledArray = new JsonArray();
                disabled.stream().sorted().forEach(disabledArray::add);
                JsonArray orderArray = new JsonArray();
                loadOrder.forEach(orderArray::add);
                root.add("disabled", disabledArray);
                root.add("load_order", orderArray);
                Files.createDirectories(file.getParent());
                Files.writeString(file, GSON.toJson(root) + "\n");
            } catch (IOException error) {
                Survival_elements.LOGGER.warn("Could not save SE addon settings {}", file, error);
            }
        }

        private int priority(String id) {
            int index = loadOrder.indexOf(id);
            return index < 0 ? Integer.MAX_VALUE : index;
        }
    }
}
