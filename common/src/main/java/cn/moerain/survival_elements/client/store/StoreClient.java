package cn.moerain.survival_elements.client.store;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.addon.AddonLoader;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.Strictness;
import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Talks to the public add-on store. All network and disk work happens on a
 * daemon thread; callbacks are handed back to the Minecraft client thread.
 */
public final class StoreClient {
    /** Public base URL of the store. Override with {@code -Dsurvival_elements.storeUrl=...}. */
    public static final String DEFAULT_BASE_URL = "http://103.236.75.12:59080";

    private static final Gson GSON = new GsonBuilder()
            .setPrettyPrinting()
            .setStrictness(Strictness.LENIENT)
            .create();
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(3, runnable -> {
        Thread thread = new Thread(runnable, "SurvivalElements Store");
        thread.setDaemon(true);
        return thread;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final Path CACHE = Platform.getConfigFolder()
            .resolve("survival-elements/store-cache.json");

    private static volatile StoreModel.Index cached;
    private static volatile long fetchedAt;
    private static volatile boolean loading;

    private StoreClient() {
    }

    public static String baseUrl() {
        String override = System.getProperty("survival_elements.storeUrl");
        return override == null || override.isBlank() ? DEFAULT_BASE_URL : override;
    }

    public static String resolve(String relative) {
        if (relative == null || relative.isBlank()) {
            return null;
        }
        if (relative.startsWith("http://") || relative.startsWith("https://")) {
            return relative;
        }
        return baseUrl() + (relative.startsWith("/") ? "" : "/") + relative;
    }

    public static StoreModel.Index cachedIndex() {
        if (cached == null) {
            cached = readCache();
        }
        return cached;
    }

    public static long fetchedAt() {
        return fetchedAt;
    }

    public static boolean loading() {
        return loading;
    }

    /**
     * Fetches the feed from the network. {@code onSuccess} always runs on the
     * client thread; a failed fetch falls back to the on-disk cache.
     */
    public static void loadIndex(Consumer<StoreModel.Index> onSuccess, Consumer<String> onFailure) {
        if (loading) {
            return;
        }
        loading = true;
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(resolve("index.json")))
                        .timeout(Duration.ofSeconds(20))
                        .header("User-Agent", "SurvivalElements/" + version())
                        .GET()
                        .build();
                HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode() != 200) {
                    throw new IOException("HTTP " + response.statusCode());
                }
                StoreModel.Index index = GSON.fromJson(
                        new String(response.body(), java.nio.charset.StandardCharsets.UTF_8),
                        StoreModel.Index.class);
                if (index == null) {
                    throw new IOException("Empty store feed");
                }
                cached = index;
                fetchedAt = System.currentTimeMillis();
                writeCache(response.body());
                loading = false;
                Minecraft.getInstance().execute(() -> onSuccess.accept(index));
            } catch (Exception error) {
                loading = false;
                Survival_elements.LOGGER.warn("Could not load the add-on store: {}", error.toString());
                Minecraft.getInstance().execute(() -> onFailure.accept(error.toString()));
            }
        }, EXECUTOR);
    }

    /** Downloads a package into the {@code se/} folder. */
    public static void download(StoreModel.Package pack, Consumer<Float> progress,
                                Consumer<Path> onSuccess, Consumer<String> onFailure) {
        CompletableFuture.runAsync(() -> {
            Path directory = AddonLoader.directory();
            Path target = directory.resolve(fileName(pack));
            Path temporary = directory.resolve(fileName(pack) + ".part");
            try {
                Files.createDirectories(directory);
                HttpRequest request = HttpRequest.newBuilder(URI.create(resolve(pack.file())))
                        .timeout(Duration.ofMinutes(5))
                        .header("User-Agent", "SurvivalElements/" + version())
                        .GET()
                        .build();
                HttpResponse<InputStream> response = HTTP.send(request,
                        HttpResponse.BodyHandlers.ofInputStream());
                if (response.statusCode() != 200) {
                    throw new IOException("HTTP " + response.statusCode());
                }
                long total = response.headers().firstValueAsLong("content-length")
                        .orElse(pack.size() <= 0 ? -1 : pack.size());
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                long read = 0;
                byte[] buffer = new byte[16 * 1024];
                try (InputStream input = new DigestInputStream(response.body(), digest)) {
                    try (var output = Files.newOutputStream(temporary)) {
                        int count;
                        long lastReport = 0;
                        while ((count = input.read(buffer)) >= 0) {
                            output.write(buffer, 0, count);
                            read += count;
                            if (total > 0 && read - lastReport > total / 50) {
                                lastReport = read;
                                float fraction = Math.min(1.0f, read / (float) total);
                                Minecraft.getInstance().execute(() -> progress.accept(fraction));
                            }
                        }
                    }
                }
                String expected = pack.sha256();
                if (expected != null && !expected.isBlank()) {
                    String actual = HexFormat.of().formatHex(digest.digest());
                    if (!actual.equalsIgnoreCase(expected)) {
                        Files.deleteIfExists(temporary);
                        throw new IOException("SHA-256 mismatch");
                    }
                }
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
                Minecraft.getInstance().execute(() -> onSuccess.accept(target));
            } catch (Exception error) {
                try {
                    Files.deleteIfExists(temporary);
                } catch (IOException ignored) {
                    // Nothing else to clean up.
                }
                Survival_elements.LOGGER.warn("Could not download store package {}", pack.id(), error);
                Minecraft.getInstance().execute(() -> onFailure.accept(error.toString()));
            }
        }, EXECUTOR);
    }

    /** True when the package file already exists in {@code se/}. */
    public static boolean installed(StoreModel.Package pack) {
        return pack.file() != null && Files.isRegularFile(AddonLoader.directory().resolve(fileName(pack)));
    }

    /** Folder where downloaded add-ons are written. */
    public static Path directory() {
        return AddonLoader.directory();
    }

    public static String fileName(StoreModel.Package pack) {
        String file = pack.file() == null ? pack.id() + ".zip" : pack.file();
        int slash = file.lastIndexOf('/');
        String name = slash >= 0 ? file.substring(slash + 1) : file;
        return name.isBlank() ? pack.id() + ".zip" : name;
    }

    public static String formatSize(long bytes) {
        if (bytes <= 0) {
            return "-";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(java.util.Locale.ROOT, "%.0f KB", bytes / 1024.0);
        }
        return String.format(java.util.Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
    }

    private static StoreModel.Index readCache() {
        if (!Files.isRegularFile(CACHE)) {
            return null;
        }
        try {
            return GSON.fromJson(Files.readString(CACHE), StoreModel.Index.class);
        } catch (Exception error) {
            Survival_elements.LOGGER.warn("Could not read the store cache", error);
            return null;
        }
    }

    private static void writeCache(byte[] body) {
        try {
            Files.createDirectories(CACHE.getParent());
            Files.write(CACHE, body);
        } catch (IOException error) {
            Survival_elements.LOGGER.warn("Could not write the store cache", error);
        }
    }

    private static String version() {
        try {
            return Platform.getMod(Survival_elements.MOD_ID).getVersion();
        } catch (RuntimeException error) {
            return "dev";
        }
    }
}
