package cn.moerain.survival_elements.client.store;

import java.util.List;

/**
 * Wire format of the add-on store feed ({@code index.json}).
 */
public final class StoreModel {
    private StoreModel() {
    }

    public record Index(String updated, List<Banner> banners, List<Package> packages) {
        public List<Banner> banners() {
            return banners == null ? List.of() : banners;
        }

        public List<Package> packages() {
            return packages == null ? List.of() : packages;
        }
    }

    /** One carousel slide. {@code packageId} links the slide to a store entry. */
    public record Banner(String title, String subtitle, String image, String packageId) {
    }

    /** One store entry. {@code file} is relative to the store root. */
    public record Package(
            String id,
            String name,
            String summary,
            String author,
            String version,
            String category,
            List<String> tags,
            String icon,
            String hero,
            List<String> screenshots,
            String description,
            String file,
            long size,
            String sha256,
            int downloads,
            Boolean available) {
        public List<String> tags() {
            return tags == null ? List.of() : tags;
        }

        public List<String> screenshots() {
            return screenshots == null ? List.of() : screenshots;
        }

        public boolean downloadable() {
            return available == null || available;
        }
    }
}
