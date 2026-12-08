package cn.moerain.survival_elements.client.store;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The add-on store front page: a rotating banner carousel and a grid of
 * rectangular package cards, in the spirit of the Bedrock Edition marketplace.
 */
public final class StoreScreen extends Screen {
    private static final int MARGIN = 12;
    private static final int HEADER_BOTTOM = 36;
    private static final int BANNER_TOP = 44;
    private static final int BANNER_HEIGHT = 118;
    private static final int GRID_TOP = BANNER_TOP + BANNER_HEIGHT + 34;
    private static final int CARD_WIDTH = 132;
    private static final int CARD_HEIGHT = 176;
    private static final int CARD_GAP = 10;
    private static final int IMAGE_HEIGHT = 78;
    private static final int FOOTER = 10;

    private final Screen parent;
    private final List<CardBounds> cards = new ArrayList<>();

    private StoreModel.Index index;
    private String error;
    private boolean loading;
    private int carousel;
    private int carouselTicks;
    private int scroll;
    private int contentHeight;
    private int gridLeft;
    private int columns;
    private int rowHeight;

    public StoreScreen(@Nullable Screen parent) {
        super(Component.translatable("screen.survival_elements.store.title"));
        this.parent = parent;
    }

    public static Screen open(@Nullable Screen parent) {
        return new StoreScreen(parent);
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
        addRenderableWidget(Button.builder(
                        Component.translatable("screen.survival_elements.store.refresh"),
                        button -> {
                            error = null;
                            load();
                        })
                .bounds(width - MARGIN - 60, 8, 60, 20)
                .build());

        columns = Math.max(1, (width - MARGIN * 2 + CARD_GAP) / (CARD_WIDTH + CARD_GAP));
        gridLeft = (width - (columns * CARD_WIDTH + (columns - 1) * CARD_GAP)) / 2;
        rowHeight = CARD_HEIGHT + CARD_GAP;
        if (index == null) {
            StoreModel.Index cached = StoreClient.cachedIndex();
            if (cached != null) {
                index = cached;
            }
            load();
        }
    }

    private void load() {
        if (loading) {
            return;
        }
        loading = true;
        StoreClient.loadIndex(result -> {
            index = result;
            loading = false;
            scroll = 0;
            carousel = 0;
            carouselTicks = 0;
            rebuildWidgets();
        }, message -> {
            error = message;
            loading = false;
        });
    }

    @Override
    public void tick() {
        super.tick();
        if (index != null && index.banners().size() > 1) {
            if (++carouselTicks >= 100) {
                carouselTicks = 0;
                carousel = (carousel + 1) % index.banners().size();
            }
        }
    }

    // ------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(MARGIN - 4, BANNER_TOP, width - MARGIN + 4, BANNER_TOP + BANNER_HEIGHT, 0x66101820);
        graphics.fill(MARGIN - 4, GRID_TOP - 24, width - MARGIN + 4, height - FOOTER, 0x44101820);
        graphics.fill(MARGIN - 4, HEADER_BOTTOM, width - MARGIN + 4, HEADER_BOTTOM + 1, 0xAA8B98AA);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Component title = Component.translatable("screen.survival_elements.store.title");
        Component subtitle = Component.translatable("screen.survival_elements.store.subtitle");
        int titleWidth = font.width(title);
        int subtitleWidth = font.width(subtitle);
        int titleX = Math.max(100, width - MARGIN - 66 - 12 - titleWidth - 12 - subtitleWidth);
        graphics.text(font, title, titleX, 12, 0xFFF0F5FD, true);
        graphics.text(font, subtitle, titleX + titleWidth + 12, 12, 0xFF9FE7DF, false);

        if (index == null) {
            drawStatus(graphics);
        } else {
            drawBanner(graphics, mouseX, mouseY);
            drawGrid(graphics, mouseX, mouseY);
        }
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawStatus(GuiGraphicsExtractor graphics) {
        int centerY = height / 2;
        if (error != null) {
            graphics.centeredText(font,
                    Component.translatable("screen.survival_elements.store.disconnected"),
                    width / 2, centerY - 20, 0xFFF0F5FD);
            graphics.centeredText(font, Component.literal(error),
                    width / 2, centerY - 6, 0xFF8B98AA);
            graphics.centeredText(font,
                    Component.translatable("screen.survival_elements.store.disconnected.hint"),
                    width / 2, centerY + 12, 0xFF9FE7DF);
        } else {
            graphics.centeredText(font,
                    Component.translatable("screen.survival_elements.store.loading"),
                    width / 2, centerY - 6, 0xFFF0F5FD);
        }
    }

    private void drawBanner(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        List<StoreModel.Banner> banners = index.banners();
        int x = MARGIN;
        int y = BANNER_TOP;
        int w = width - MARGIN * 2;
        if (banners.isEmpty()) {
            graphics.fill(x, y, x + w, y + BANNER_HEIGHT, 0xCC16202B);
            graphics.centeredText(font,
                    Component.translatable("screen.survival_elements.store.empty"),
                    x + w / 2, y + BANNER_HEIGHT / 2 - 4, 0xFF8B98AA);
            return;
        }

        StoreModel.Banner banner = banners.get(Math.floorMod(carousel, banners.size()));
        Identifier texture = StoreImages.texture(banner.image());
        if (texture != null) {
            drawCover(graphics, texture, banner.image(), x, y, w, BANNER_HEIGHT);
        } else {
            graphics.fillGradient(x, y, x + w, y + BANNER_HEIGHT, 0xCC1B2B33, 0xCC101A24);
        }
        graphics.fillGradient(x, y + BANNER_HEIGHT - 58, x + w, y + BANNER_HEIGHT, 0x00000000, 0xCC0B1219);

        int textX = x + 18;
        graphics.text(font, Component.literal(banner.title() == null ? "" : banner.title()),
                textX, y + BANNER_HEIGHT - 40, 0xFFFFFFFF, true);
        if (banner.subtitle() != null && !banner.subtitle().isBlank()) {
            graphics.text(font, Component.literal(banner.subtitle()),
                    textX, y + BANNER_HEIGHT - 26, 0xFFD6F5F1, false);
        }

        int dotsY = y + BANNER_HEIGHT - 10;
        int dotsWidth = banners.size() * 10;
        int dotX = x + (w - dotsWidth) / 2;
        for (int i = 0; i < banners.size(); i++) {
            int color = i == Math.floorMod(carousel, banners.size()) ? 0xFF9FE7DF : 0x66F0F5FD;
            graphics.fill(dotX + i * 10, dotsY, dotX + i * 10 + 6, dotsY + 2, color);
        }

        if (mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + BANNER_HEIGHT) {
            graphics.fill(x, y, x + w, y + BANNER_HEIGHT, 0x18FFFFFF);
        }
    }

    private void drawGrid(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        List<StoreModel.Package> packages = index.packages();
        graphics.text(font, Component.translatable("screen.survival_elements.store.featured"),
                MARGIN, GRID_TOP - 18, 0xFFF0F5FD, true);
        graphics.fill(MARGIN, GRID_TOP - 8, width - MARGIN, GRID_TOP - 7, 0x55A8B2C1);

        int rows = packages.isEmpty() ? 0 : (packages.size() + columns - 1) / columns;
        contentHeight = rows == 0 ? 0 : rows * rowHeight - CARD_GAP;
        int maxScroll = Math.max(0, contentHeight - viewportHeight());
        scroll = Mth.clamp(scroll, 0, maxScroll);

        // Clip the scrolling list to the area below the featured header so that
        // cards never paint over the banner or the header itself.
        graphics.enableScissor(0, GRID_TOP - 2, width, height - FOOTER);
        cards.clear();
        int x = gridLeft;
        int y = GRID_TOP - scroll;
        int column = 0;
        for (StoreModel.Package pack : packages) {
            drawCard(graphics, pack, x, y, mouseX, mouseY);
            cards.add(new CardBounds(x, y, CARD_WIDTH, CARD_HEIGHT, pack));
            column++;
            if (column >= columns) {
                column = 0;
                x = gridLeft;
                y += rowHeight;
            } else {
                x += CARD_WIDTH + CARD_GAP;
            }
        }

        if (packages.isEmpty()) {
            graphics.text(font, Component.translatable("screen.survival_elements.store.empty"),
                    MARGIN, GRID_TOP + 30, 0xFF8B98AA, false);
        }
        graphics.disableScissor();

        if (contentHeight > viewportHeight()) {
            int trackTop = GRID_TOP;
            int trackHeight = viewportHeight();
            int thumb = Math.max(20, trackHeight * trackHeight / contentHeight);
            int thumbY = trackTop + (trackHeight - thumb) * scroll / Math.max(1, maxScroll);
            graphics.fill(width - 7, trackTop, width - 5, trackTop + thumb, 0x66F0F5FD);
        }
    }

    private void drawCard(GuiGraphicsExtractor graphics, StoreModel.Package pack,
                          int x, int y, int mouseX, int mouseY) {
        int visibleTop = GRID_TOP - 2;
        int visibleBottom = height - FOOTER;
        if (y + CARD_HEIGHT < visibleTop || y > visibleBottom) {
            return;
        }
        boolean hover = mouseX >= x && mouseX < x + CARD_WIDTH && mouseY >= y && mouseY < y + CARD_HEIGHT
                && mouseY >= visibleTop && mouseY <= visibleBottom;
        graphics.fill(x, y, x + CARD_WIDTH, y + CARD_HEIGHT, hover ? 0xE61B2733 : 0xCC141E27);
        graphics.fill(x, y, x + CARD_WIDTH, y + 1, hover ? 0xFF9FE7DF : 0x557E8FA3);

        int imageX = x + 4;
        int imageY = y + 4;
        int imageW = CARD_WIDTH - 8;
        Identifier texture = StoreImages.texture(pack.hero() != null ? pack.hero() : pack.icon());
        if (texture != null) {
            drawCover(graphics, texture, pack.hero() != null ? pack.hero() : pack.icon(),
                    imageX, imageY, imageW, IMAGE_HEIGHT - 4);
        } else {
            graphics.fillGradient(imageX, imageY, imageX + imageW, imageY + IMAGE_HEIGHT - 4,
                    0xCC1B2B33, 0xCC101A24);
            String initial = pack.name() == null || pack.name().isBlank()
                    ? "?" : pack.name().substring(0, 1);
            graphics.centeredText(font, Component.literal(initial),
                    imageX + imageW / 2, imageY + IMAGE_HEIGHT / 2 - 10, 0x66F0F5FD);
        }
        if (!pack.downloadable()) {
            graphics.fill(imageX, imageY, imageX + imageW, imageY + IMAGE_HEIGHT - 4, 0x990B1219);
            graphics.text(font, Component.translatable("screen.survival_elements.store.coming_soon"),
                    imageX + 5, imageY + 5, 0xFFF0C674, true);
        }

        int textY = imageY + IMAGE_HEIGHT - 4 + 6;
        graphics.text(font, trim(pack.name(), CARD_WIDTH - 10), x + 5, textY, 0xFFF0F5FD, true);
        graphics.text(font, trim(pack.summary(), CARD_WIDTH - 10), x + 5, textY + 12, 0xFF8B98AA, false);
        Component category = pack.category() == null || pack.category().isBlank()
                ? Component.literal("") : Component.literal(pack.category());
        graphics.text(font, category, x + 5, y + CARD_HEIGHT - 26, 0xFF9FE7DF, false);
        Component footer = Component.translatable("screen.survival_elements.store.version_short",
                pack.version() == null ? "?" : pack.version());
        graphics.text(font, footer, x + 5, y + CARD_HEIGHT - 14, 0xFF8B98AA, false);
        if (StoreClient.installed(pack)) {
            graphics.text(font, Component.translatable("screen.survival_elements.store.installed_short"),
                    x + CARD_WIDTH - 8 - font.width(
                            Component.translatable("screen.survival_elements.store.installed_short")),
                    y + CARD_HEIGHT - 14, 0xFF7FD69F, false);
        }
    }

    private Component trim(String text, int maxWidth) {
        if (text == null) {
            return Component.literal("");
        }
        Component component = Component.literal(text);
        if (font.width(component) <= maxWidth) {
            return component;
        }
        return Component.literal(font.plainSubstrByWidth(text, maxWidth - font.width("...")) + "...");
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
    // Input
    // ------------------------------------------------------------------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) {
            return true;
        }
        // In 26.3 input, mouse button ids follow SDL: left is 1.
        if (event.button() != 1 || index == null) {
            return false;
        }
        int mouseX = (int) event.x();
        int mouseY = (int) event.y();
        if (mouseY >= BANNER_TOP && mouseY <= BANNER_TOP + BANNER_HEIGHT
                && mouseX >= MARGIN && mouseX <= width - MARGIN) {
            List<StoreModel.Banner> banners = index.banners();
            if (!banners.isEmpty()) {
                StoreModel.Banner banner = banners.get(Math.floorMod(carousel, banners.size()));
                StoreModel.Package target = find(banner.packageId());
                if (target != null) {
                    minecraft.gui.setScreen(new StoreDetailScreen(this, target, index));
                    return true;
                }
            }
            return false;
        }
        if (mouseY >= GRID_TOP && mouseY <= height - FOOTER) {
            for (CardBounds card : cards) {
                if (mouseX >= card.x() && mouseX < card.x() + card.width()
                        && mouseY >= card.y() && mouseY < card.y() + card.height()) {
                    minecraft.gui.setScreen(new StoreDetailScreen(this, card.pack(), index));
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (index == null || contentHeight <= viewportHeight()) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        int max = contentHeight - viewportHeight();
        int next = Mth.clamp(scroll - (int) Math.signum(scrollY) * 36, 0, max);
        if (next != scroll) {
            scroll = next;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private StoreModel.Package find(String id) {
        if (id == null || index == null) {
            return null;
        }
        for (StoreModel.Package pack : index.packages()) {
            if (id.equals(pack.id())) {
                return pack;
            }
        }
        return null;
    }

    private int viewportHeight() {
        return height - FOOTER - (GRID_TOP - 2);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    private record CardBounds(int x, int y, int width, int height, StoreModel.Package pack) {
    }
}
