package cn.moerain.survival_elements.addon;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackMetadataResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackSelectionConfig;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.metadata.MetadataSectionType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackCompatibility;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraft.world.flag.FeatureFlagSet;
import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

final class AddonPack implements PackResources {
    private static final String ID = "survival_elements:addons";
    private final PackLocationInfo location;
    private final PackType type;
    private final Map<String, Map<String, byte[]>> namespaces;

    private AddonPack(PackLocationInfo location, PackType type, Map<String, Map<String, byte[]>> namespaces) {
        this.location = location;
        this.type = type;
        this.namespaces = namespaces;
    }

    static Map<PackType, Pack> create(List<AddonArchive> addons) {
        Map<PackType, Pack> packs = new EnumMap<>(PackType.class);
        for (PackType type : PackType.values()) {
            Map<String, Map<String, byte[]>> resources = new HashMap<>();
            String prefix = type.getDirectory() + "/";
            // Later addons override individual files. Minecraft sees one pack with that resolved order.
            for (AddonArchive addon : addons) {
                addon.resources().forEach((path, bytes) -> {
                    if (path.startsWith(prefix)) {
                        int separator = path.indexOf('/', prefix.length());
                        String namespace = path.substring(prefix.length(), separator);
                        resources.computeIfAbsent(namespace, ignored -> new HashMap<>())
                                .put(path.substring(separator + 1), bytes);
                    }
                });
            }
            if (!resources.isEmpty()) {
                packs.put(type, createPack(type, resources));
            }
        }
        return Map.copyOf(packs);
    }

    private static Pack createPack(PackType type, Map<String, Map<String, byte[]>> resources) {
        Component title = Component.literal("Survival Elements Addons");
        var location = new PackLocationInfo(ID, title, PackSource.DEFAULT, Optional.empty());
        var metadata = new Pack.Metadata(title, PackCompatibility.COMPATIBLE, FeatureFlagSet.of(), List.of());
        // Worlds automatically enable the data pack, with vanilla's safe mode available on load failure.
        var selection = new PackSelectionConfig(type == PackType.CLIENT_RESOURCES, Pack.Position.TOP, true);
        var supplier = new Pack.ResourcesSupplier() {
            @Override
            public PackMetadataResources openMetadata(PackLocationInfo info) {
                return new AddonPack(info, type, resources);
            }

            @Override
            public Stream<PackResources> openResources(PackLocationInfo info, Pack.Metadata metadata) {
                return Stream.of(new AddonPack(info, type, resources));
            }
        };
        return new Pack(location, supplier, metadata, selection);
    }

    @Override
    public PackLocationInfo location() {
        return location;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getRootResource(String... path) {
        return null;
    }

    @Override
    public @Nullable IoSupplier<InputStream> getResource(PackType type, Identifier id) {
        if (type != this.type) {
            return null;
        }
        byte[] bytes = namespaces.getOrDefault(id.getNamespace(), Map.of()).get(id.getPath());
        return bytes == null ? null : () -> new ByteArrayInputStream(bytes);
    }

    @Override
    public void listResources(PackType type, String namespace, String directory, ResourceOutput output) {
        if (type == this.type) {
            String prefix = directory.isEmpty() ? "" : directory + "/";
            namespaces.getOrDefault(namespace, Map.of()).forEach((path, bytes) -> {
                if (path.startsWith(prefix)) {
                    output.accept(Identifier.fromNamespaceAndPath(namespace, path), () -> new ByteArrayInputStream(bytes));
                }
            });
        }
    }

    @Override
    public Set<String> getNamespaces(PackType type) {
        return type == this.type ? Set.copyOf(namespaces.keySet()) : Set.of();
    }

    @Override
    public <T> @Nullable T getMetadataSection(MetadataSectionType<T> type) {
        return null;
    }

    @Override
    public void close() {
    }
}
