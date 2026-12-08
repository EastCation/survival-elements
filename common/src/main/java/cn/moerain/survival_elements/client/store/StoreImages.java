package cn.moerain.survival_elements.client.store;

import cn.moerain.survival_elements.Survival_elements;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MipmapStrategy;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureProvider;
import net.minecraft.client.renderer.texture.TextureProvider2d;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ResourceManager;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Downloads store artwork and registers it as a dynamic texture. Textures are
 * cached for the lifetime of the game process; art is small, so this is enough
 * and avoids touching the resource pack system.
 */
public final class StoreImages {
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, runnable -> {
        Thread thread = new Thread(runnable, "SurvivalElements Store Images");
        thread.setDaemon(true);
        return thread;
    });
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final Map<String, Identifier> READY = new ConcurrentHashMap<>();
    private static final Map<String, float[]> SIZES = new ConcurrentHashMap<>();
    private static final Set<String> LOADING = ConcurrentHashMap.newKeySet();
    private static final Set<String> FAILED = ConcurrentHashMap.newKeySet();

    private StoreImages() {
    }

    /** Texture dimensions in pixels, or {@code null} while loading. */
    public static float[] size(String url) {
        return url == null ? null : SIZES.get(url);
    }

    /** Returns the texture, or {@code null} while it is still loading. */
    public static Identifier texture(String url) {
        if (url == null || url.isBlank()) {
            return null;
        }
        Identifier existing = READY.get(url);
        if (existing != null) {
            return existing;
        }
        if (!LOADING.contains(url) && !FAILED.contains(url)) {
            load(url);
        }
        return null;
    }

    public static boolean failed(String url) {
        return url != null && FAILED.contains(url);
    }

    private static void load(String url) {
        LOADING.add(url);
        String resolved = StoreClient.resolve(url);
        EXECUTOR.execute(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(resolved))
                        .timeout(Duration.ofSeconds(20))
                        .header("User-Agent", "SurvivalElements/store")
                        .GET()
                        .build();
                HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode() != 200) {
                    throw new IllegalStateException("HTTP " + response.statusCode());
                }
                byte[] body = response.body();
                Identifier id = identifier(url);
                Minecraft.getInstance().execute(() -> register(url, id, body));
            } catch (Exception error) {
                FAILED.add(url);
                LOADING.remove(url);
                Survival_elements.LOGGER.warn("Could not load store image {}: {}", url, error.toString());
            }
        });
    }

    private static void register(String url, Identifier id, byte[] body) {
        try {
            NativeImage pixels = NativeImage.read(body);
            float width = pixels.getWidth();
            float height = pixels.getHeight();
            pixels.close();
            TextureProvider<TextureContents, TextureResources> provider = new TextureProvider<>() {
                @Override
                public TextureContents prepareState(ResourceManager resources, Identifier identifier) {
                    try {
                        return new TextureContents(NativeImage.read(body),
                                new TextureMetadataSection(true, true, MipmapStrategy.AUTO, 0.0f));
                    } catch (Exception error) {
                        return TextureContents.createMissing();
                    }
                }

                @Override
                public TextureContents missingState() {
                    return TextureContents.createMissing();
                }

                @Override
                public TextureResources createTexture(TextureContents contents, Identifier identifier) {
                    return TextureProvider2d.INSTANCE.createTexture(contents, identifier);
                }

                @Override
                public void dumpContents(Identifier identifier, Path path, TextureResources texture) {
                    texture.dumpContents(identifier, path);
                }

                @Override
                public void releaseTexture(TextureResources texture) {
                    texture.close();
                }
            };
            Minecraft.getInstance().getTextureManager().registerProvider(id, provider);
            READY.put(url, id);
            SIZES.put(url, new float[]{width, height});
        } catch (Exception error) {
            FAILED.add(url);
            Survival_elements.LOGGER.warn("Could not register store image {}", id, error);
        } finally {
            LOADING.remove(url);
        }
    }

    private static Identifier identifier(String url) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(url.getBytes(StandardCharsets.UTF_8));
            String name = HexFormat.of().formatHex(hash).substring(0, 24).toLowerCase(Locale.ROOT);
            return Identifier.fromNamespaceAndPath(Survival_elements.MOD_ID, "store/" + name);
        } catch (Exception error) {
            return Identifier.fromNamespaceAndPath(Survival_elements.MOD_ID, "store/fallback");
        }
    }
}
