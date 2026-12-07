package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.Survival_elements;
import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSelectionList;
import net.minecraft.client.gui.layouts.LayoutElement;
import net.minecraft.client.gui.screens.options.OptionsSubScreen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Shared shell used to host the vanilla option sub-screens (video, sound,
 * controls, language, ...) inside the Survival Elements layout.
 *
 * <p>The vanilla screens keep their real widgets and scroll behaviour; this
 * helper only moves the list into the content column and paints the sidebar
 * chrome around it. Keeping the logic self-contained makes it possible to move
 * this class into the planned "Celestia's Settings Screen" API mod later.</p>
 */
public final class VanillaSettingsShell {
    private static final int SIDEBAR_MIN = 108;
    private static final int SIDEBAR_MAX = 168;
    private static final int HEADER_BOTTOM = 38;
    private static final int PANEL_TOP = 44;

    private VanillaSettingsShell() {
    }

    public static boolean enabled() {
        return HudConfig.restyleVanillaScreens();
    }

    public static int sidebarWidth(int screenWidth) {
        return Math.clamp(screenWidth / 4, SIDEBAR_MIN, SIDEBAR_MAX);
    }

    public static int contentX(int screenWidth) {
        return sidebarWidth(screenWidth) + 24;
    }

    public static int contentWidth(int screenWidth) {
        return Math.max(120, screenWidth - contentX(screenWidth) - 14);
    }

    /**
     * Re-applies the SE layout after the vanilla screen arranged its widgets.
     * Called from the {@code OptionsSubScreen#repositionElements} tail so both
     * the initial init and window resizes are covered.
     */
    public static void applyLayout(OptionsSubScreen screen) {
        if (!enabled()) {
            return;
        }

        int contentX = contentX(screen.width);
        int contentW = contentWidth(screen.width);
        int headerHeight = screen.layout.getHeaderHeight();
        int footerHeight = screen.layout.getFooterHeight();
        int contentTop = Math.max(54, headerHeight + 20);
        int contentBottom = screen.height - footerHeight - 6;
        int contentH = Math.max(40, contentBottom - contentTop);

        List<LayoutElement> children = new ArrayList<>();
        screen.layout.visitChildren(children::add);
        for (LayoutElement child : children) {
            int y = child.getY();
            boolean header = y < headerHeight;
            boolean footer = y >= screen.height - footerHeight;
            if (header || footer) {
                child.setX(contentX + Math.max(0, (contentW - child.getWidth()) / 2));
            } else if (child instanceof AbstractSelectionList<?> list) {
                list.updateSizeAndPosition(contentW, contentH, contentX, contentTop);
            } else {
                child.setX(contentX + Math.max(0, (contentW - child.getWidth()) / 2));
            }
        }
    }

    /**
     * Paints the sidebar and content panels. The vanilla sub-screen draws its
     * own background first, so this runs at the tail of
     * {@code Screen#extractBackground}.
     */
    public static void drawBackground(OptionsSubScreen screen, GuiGraphicsExtractor graphics) {
        if (!enabled()) {
            return;
        }

        int sidebar = sidebarWidth(screen.width);
        graphics.fill(6, PANEL_TOP, sidebar + 4, screen.height - 8, 0x66101820);
        graphics.fill(sidebar + 12, PANEL_TOP, screen.width - 6, screen.height - 8, 0x44101820);
        graphics.fill(6, HEADER_BOTTOM, screen.width - 6, HEADER_BOTTOM + 1, 0xAA8B98AA);
        graphics.fill(6, PANEL_TOP, sidebar + 4, PANEL_TOP + 1, 0x558B98AA);

        Minecraft minecraft = Minecraft.getInstance();
        graphics.text(minecraft.font, Component.translatable("screen.survival_elements.config.version",
                Platform.getMod(Survival_elements.MOD_ID).getVersion()),
                12, screen.height - 18, 0xFF8B98AA, false);
    }
}
