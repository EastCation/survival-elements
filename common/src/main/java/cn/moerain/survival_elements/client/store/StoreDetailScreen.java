package cn.moerain.survival_elements.client.store;

import cn.moerain.survival_elements.Survival_elements;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.awt.Desktop;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Detail page of one store entry: hero art, description, screenshots, metadata
 * and the download action.
 */
public final class StoreDetailScreen extends Screen {
    private static final int MARGIN = 12;
    private static final int HERO_HEIGHT = 132;
    private static final int HERO_TOP = 38;
    private static final int SIDEBAR_WIDTH = 190;

    private final Screen parent;
    private final StoreModel.Package pack;
    private final StoreModel.Index index;

    private final List<FormattedCharSequence> description = new ArrayList<>();
    private final List<String> screenshotUrls = new ArrayList<>();

    private Button downloadButton;
    private Button folderButton;
    private float progress;
    private boolean downloading;
    private boolean done;
    private String failure;
    private int scroll;
    private int bodyHeight;

    public StoreDetailScreen(Screen parent, StoreModel.Package pack, StoreModel.Index index) {
        super(Component.literal(pack.name() == null ? "?" : pack.name()));
        this.parent = parent;
        this.pack = pack;
        this.index = index;
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(
                        Component.translatable("screen.survival_elements.store.back"),
                        button -> onClose())
                .bounds(MARGIN, 8, 74, 20)
                .tooltip(Tooltip.create(
                        Component.translatable("screen.survival_elements.store.back.tooltip")))
                .build());

        int panelX = width - MARGIN - SIDEBAR_WIDTH;
        downloadButton = addRenderableWidget(Button.builder(downloadLabel(), button -> download())
                .bounds(panelX, height - 34, SIDEBAR_WIDTH, 20)
                .build());
        if (!pack.downloadable()) {
            downloadButton.active = false;
        } else if (StoreClient.installed(pack)) {
            done = true;
        }
        folderButton = addRenderableWidget(Button.builder(
                        Component.translatable("screen.survival_elements.store.open_folder"),
                        button -> openFolder())
                .bounds(MARGIN, height - 34, 110, 20)
                .build());
        folderButton.visible = done;

        rebuildBody();
    }

    private void rebuildBody() {
        description.clear();
        screenshotUrls.clear();
        int descriptionWidth = width - MARGIN * 2 - SIDEBAR_WIDTH - 16;
        String text = pack.description() == null || pack.description().isBlank()
                ? pack.summary() : pack.description();
        if (text != null) {
            for (String paragraph : text.split("\n")) {
                if (paragraph.isBlank()) {
                    description.add(FormattedCharSequence.EMPTY);
                    continue;
                }
                description.addAll(font.split(Component.literal(paragraph), descriptionWidth));
            }
        }
        if (pack.screenshots() != null) {
            screenshotUrls.addAll(pack.screenshots());
        }
        int screenshotRows = (screenshotUrls.size() + 1) / 2;
        bodyHeight = description.size() * (font.lineHeight + 2) + 10 + screenshotRows * 82;
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(MARGIN - 4, HERO_TOP, width - MARGIN + 4, HERO_TOP + HERO_HEIGHT, 0x66101820);
        graphics.fill(MARGIN - 4, HERO_TOP + HERO_HEIGHT + 6, width - MARGIN + 4, height - 44, 0x44101820);
        graphics.fill(MARGIN - 4, 32, width - MARGIN + 4, 33, 0xAA8B98AA);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        drawHero(graphics);
        drawBody(graphics);
        drawSidebar(graphics);

        if (failure != null) {
            graphics.text(font, Component.literal(failure), MARGIN, height - 44, 0xFFFF7A7A, false);
        } else if (done) {
            graphics.text(font,
                    Component.translatable("screen.survival_elements.store.downloaded"),
                    folderButton.getX() + folderButton.getWidth() + 8, height - 28, 0xFF7FD69F, false);
        } else if (downloading) {
            int barX = folderButton.getX();
            int barY = height - 16;
            int barW = 110;
            graphics.fill(barX, barY, barX + barW, barY + 3, 0x66101820);
            graphics.fill(barX, barY, barX + Math.round(barW * progress), barY + 3, 0xFF9FE7DF);
        } else if (!pack.downloadable()) {
            graphics.text(font,
                    Component.translatable("screen.survival_elements.store.coming_soon_hint"),
                    MARGIN, height - 28, 0xFFF0C674, false);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawHero(GuiGraphicsExtractor graphics) {
        int x = MARGIN;
        int y = HERO_TOP;
        int w = width - MARGIN * 2;
        String heroUrl = heroImage();
        Identifier texture = StoreImages.texture(heroUrl);
        if (texture != null) {
            drawCover(graphics, texture, heroUrl, x, y, w, HERO_HEIGHT);
        } else {
            graphics.fillGradient(x, y, x + w, y + HERO_HEIGHT, 0xCC1B2B33, 0xCC101A24);
        }
        graphics.fillGradient(x, y + HERO_HEIGHT - 54, x + w, y + HERO_HEIGHT, 0x00000000, 0xDD0B1219);

        Identifier icon = StoreImages.texture(pack.icon());
        int textX = x + 14;
        if (icon != null) {
            graphics.blit(icon, x + 12, y + 12, x + 60, y + 60, 0f, 1f, 0f, 1f);
            graphics.fill(x + 11, y + 11, x + 61, y + 12, 0x99F0F5FD);
            textX = x + 70;
        } else {
            textX = x + 14;
        }
        graphics.text(font, Component.literal(pack.name() == null ? "" : pack.name()),
                textX, y + HERO_HEIGHT - 40, 0xFFFFFFFF, true);
        Component line = Component.translatable("screen.survival_elements.store.by_author",
                pack.author() == null ? "?" : pack.author(),
                pack.version() == null ? "?" : pack.version());
        graphics.text(font, line, textX, y + HERO_HEIGHT - 26, 0xFFD6F5F1, false);
    }

    /**
     * The wide banner artwork of this package when the feed provides one, so the
     * hero keeps a pleasant composition instead of zooming a square card icon.
     */
    private String heroImage() {
        if (pack.id() != null) {
            for (StoreModel.Banner banner : index.banners()) {
                if (pack.id().equals(banner.packageId())
                        && banner.image() != null && !banner.image().isBlank()) {
                    return banner.image();
                }
            }
        }
        return pack.hero() != null && !pack.hero().isBlank() ? pack.hero() : pack.icon();
    }

    private void drawBody(GuiGraphicsExtractor graphics) {
        int top = HERO_TOP + HERO_HEIGHT + 12;
        int bottom = height - 44;
        graphics.enableScissor(MARGIN, top, width - MARGIN - SIDEBAR_WIDTH - 8, bottom);
        int y = top - scroll;
        for (FormattedCharSequence line : description) {
            if (y + font.lineHeight >= top - 2 && y <= bottom) {
                graphics.text(font, line, MARGIN, y, 0xFFDCE6F2);
            }
            y += font.lineHeight + 2;
        }
        y += 10;
        int shotWidth = (width - MARGIN * 2 - SIDEBAR_WIDTH - 16 - 8) / 2;
        int shotHeight = Math.round(shotWidth * 9 / 16f);
        for (int i = 0; i < screenshotUrls.size(); i++) {
            int column = i % 2;
            int x = MARGIN + column * (shotWidth + 8);
            int rowY = y + (i / 2) * (shotHeight + 8);
            if (rowY + shotHeight >= top - 2 && rowY <= bottom) {
                String url = screenshotUrls.get(i);
                Identifier texture = StoreImages.texture(url);
                if (texture != null) {
                    drawCover(graphics, texture, url, x, rowY, shotWidth, shotHeight);
                } else {
                    graphics.fill(x, rowY, x + shotWidth, rowY + shotHeight, 0xCC141E27);
                }
            }
        }
        graphics.disableScissor();
    }

    private void drawSidebar(GuiGraphicsExtractor graphics) {
        int x = width - MARGIN - SIDEBAR_WIDTH;
        int y = HERO_TOP + HERO_HEIGHT + 12;
        int bottom = height - 44;
        graphics.fill(x - 6, y - 6, x + SIDEBAR_WIDTH + 6, bottom, 0x55101820);
        int line = y;
        line = info(graphics, x, line, "screen.survival_elements.store.info.author",
                pack.author() == null ? "-" : pack.author());
        line = info(graphics, x, line, "screen.survival_elements.store.info.version",
                pack.version() == null ? "-" : pack.version());
        line = info(graphics, x, line, "screen.survival_elements.store.info.size",
                StoreClient.formatSize(pack.size()));
        line = info(graphics, x, line, "screen.survival_elements.store.info.category",
                pack.category() == null ? "-" : pack.category());
        info(graphics, x, line, "screen.survival_elements.store.info.downloads",
                Integer.toString(Math.max(0, pack.downloads())));

        int tagY = y + 92;
        int tagX = x;
        for (String tag : pack.tags()) {
            int chipWidth = font.width(tag) + 10;
            if (tagX + chipWidth > x + SIDEBAR_WIDTH) {
                tagX = x;
                tagY += 16;
            }
            graphics.fill(tagX, tagY, tagX + chipWidth, tagY + 13, 0x553A5A5E);
            graphics.text(font, Component.literal(tag), tagX + 5, tagY + 3, 0xFF9FE7DF, false);
            tagX += chipWidth + 4;
        }
    }

    private int info(GuiGraphicsExtractor graphics, int x, int y, String labelKey, String value) {
        graphics.text(font, Component.translatable(labelKey), x, y, 0xFF8B98AA, false);
        Component text = Component.literal(value);
        graphics.text(font, text, x + SIDEBAR_WIDTH - font.width(text), y, 0xFFF0F5FD, false);
        return y + 15;
    }

    private void drawCover(GuiGraphicsExtractor graphics, Identifier texture, String url,
                           int x, int y, int w, int h) {
        float[] size = StoreImages.size(url);
        float texW = size == null ? 1 : size[0];
        float texH = size == null ? 1 : size[1];
        float sourceAspect = texW / texH;
        float targetAspect = w / (float) h;
        float u0 = 0;
        float v0 = 0;
        float u1 = 1;
        float v1 = 1;
        if (sourceAspect > targetAspect) {
            float visible = targetAspect / sourceAspect;
            u0 = (1 - visible) / 2;
            u1 = 1 - u0;
        } else if (sourceAspect < targetAspect) {
            float visible = sourceAspect / targetAspect;
            v0 = (1 - visible) / 2;
            v1 = 1 - v0;
        }
        graphics.blit(texture, x, y, x + w, y + h, u0, u1, v0, v1);
    }

    // ------------------------------------------------------------------
    // Download
    // ------------------------------------------------------------------

    private Component downloadLabel() {
        if (!pack.downloadable()) {
            return Component.translatable("screen.survival_elements.store.coming_soon");
        }
        if (done) {
            return Component.translatable("screen.survival_elements.store.downloaded_short");
        }
        if (downloading) {
            return Component.translatable("screen.survival_elements.store.downloading",
                    Math.round(progress * 100));
        }
        if (failure != null) {
            return Component.translatable("screen.survival_elements.store.retry_download");
        }
        return Component.translatable("screen.survival_elements.store.download");
    }

    private void download() {
        if (downloading || !pack.downloadable()) {
            return;
        }
        downloading = true;
        failure = null;
        progress = 0;
        downloadButton.active = false;
        downloadButton.setMessage(downloadLabel());
        StoreClient.download(pack,
                fraction -> {
                    progress = fraction;
                    downloadButton.setMessage(downloadLabel());
                },
                path -> {
                    downloading = false;
                    done = true;
                    downloadButton.active = false;
                    downloadButton.setMessage(downloadLabel());
                    folderButton.visible = true;
                },
                message -> {
                    downloading = false;
                    failure = message;
                    downloadButton.active = true;
                    downloadButton.setMessage(downloadLabel());
                });
    }

    private void openFolder() {
        try {
            Desktop.getDesktop().open(StoreClient.directory().toFile());
        } catch (Exception error) {
            Survival_elements.LOGGER.warn("Could not open the add-on folder", error);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        int top = HERO_TOP + HERO_HEIGHT + 12;
        int bottom = height - 44;
        if (mouseY < top || mouseY > bottom) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        int max = Math.max(0, bodyHeight - (bottom - top));
        int next = Mth.clamp(scroll - (int) Math.signum(scrollY) * 24, 0, max);
        if (next != scroll) {
            scroll = next;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }
}
