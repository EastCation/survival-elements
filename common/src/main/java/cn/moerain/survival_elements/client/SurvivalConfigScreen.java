package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.Survival_elements;
import cn.moerain.survival_elements.addon.AddonLoader;
import cn.moerain.survival_elements.config.MechanicsConfig;
import cn.moerain.survival_elements.tree.FallingTreesConfig;
import dev.architectury.platform.Platform;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.ChatOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OnlineOptionsScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.client.gui.screens.options.SoundOptionsScreen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.client.gui.screens.options.controls.ControlsScreen;
import net.minecraft.client.gui.screens.packs.PackSelectionScreen;
import net.minecraft.client.gui.screens.telemetry.TelemetryInfoScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The Survival Elements settings shell. It replaces the vanilla Options screen
 * with the sidebar layout from {@code GUI.txt} while keeping every vanilla
 * sub-screen reachable.
 */
public final class SurvivalConfigScreen extends Screen {
    private static final int HEADER_BOTTOM = 38;
    private static final int PANEL_TOP = 44;
    private static final int CONTENT_TOP = 52;
    private static final int CATEGORY_HEADER_HEIGHT = 28;
    private static final int ROW = 24;
    private static final int GAP = 6;
    private static final int SIDEBAR_BUTTON_HEIGHT = 20;
    private static final int SIDEBAR_BUTTON_GAP = 5;

    private final Screen lastScreen;
    private final Options options;
    private final List<TextLine> textLines = new ArrayList<>();
    private Category category = Category.APPEARANCE;
    private int sidebarWidth;
    private int sidebarX;
    private int sidebarButtonWidth;
    private int contentX;
    private int contentWidth;
    private int contentBottom;
    private int contentHeight;
    private int columnWidth;
    private int columnCount;
    private int column;
    private int cursorY;
    private int scroll;
    private int previewX = -1;
    private int previewY = -1;
    private int previewWidth;
    private int sodiumPage = -1;
    private int advancedScroll;

    public SurvivalConfigScreen(@Nullable Screen lastScreen, Options options) {
        super(Component.translatable("screen.survival_elements.config"));
        this.lastScreen = lastScreen;
        this.options = options;
    }

    @Override
    protected void init() {
        textLines.clear();
        previewX = -1;
        previewY = -1;

        sidebarWidth = Math.clamp(width / 4, 108, 168);
        sidebarX = 10;
        sidebarButtonWidth = sidebarWidth - 20;
        contentX = sidebarWidth + 24;
        contentWidth = Math.max(120, width - contentX - 14);
        contentBottom = height - 12;
        columnCount = contentWidth >= 300
                ? Math.clamp(Math.max(2, contentWidth / 170), 2, 4)
                : 1;
        columnWidth = Math.min(220, (contentWidth - GAP * (columnCount - 1)) / columnCount);
        column = 0;
        cursorY = CONTENT_TOP + CATEGORY_HEADER_HEIGHT - scroll;

        addRenderableWidget(Button.builder(Component.translatable("screen.survival_elements.config.back"),
                        button -> onClose())
                .bounds(10, 10, 82, 20)
                .tooltip(Tooltip.create(Component.translatable("screen.survival_elements.config.back.tooltip")))
                .build());

        int y = PANEL_TOP + 10;
        for (Category value : Category.values()) {
            if (value == Category.ADVANCED && !advancedGraphicsAvailable()) {
                continue;
            }
            Category target = value;
            Component label = Component.literal((category == target ? "▶ " : "  ") + value.label().getString());
            Button button = Button.builder(label, pressed -> {
                        category = target;
                        scroll = 0;
                        advancedScroll = 0;
                        sodiumPage = -1;
                        rebuildWidgets();
                    })
                    .bounds(sidebarX, y, sidebarButtonWidth, SIDEBAR_BUTTON_HEIGHT)
                    .tooltip(Tooltip.create(value.tooltip()))
                    .build();
            addRenderableWidget(button);
            y += SIDEBAR_BUTTON_HEIGHT + SIDEBAR_BUTTON_GAP;
        }

        addRenderableWidget(Button.builder(Component.translatable("screen.survival_elements.config.check_updates"),
                        button -> clickUrlAction(minecraft, this,
                                URI.create("https://github.com/EastCation/survival-elements/releases/latest")))
                .bounds(sidebarX, height - 30, sidebarButtonWidth, SIDEBAR_BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("screen.survival_elements.config.check_updates.tooltip")))
                .build());

        if (category == Category.ADVANCED && !advancedGraphicsAvailable()) {
            category = Category.VANILLA;
        }
        switch (category) {
            case APPEARANCE -> buildAppearance();
            case GAMEPLAY -> buildGameplay();
            case VANILLA -> buildVanilla();
            case ADVANCED -> buildAdvanced();
            case OTHER -> buildOther();
        }

        contentHeight = cursorY - (CONTENT_TOP + CATEGORY_HEADER_HEIGHT - scroll);
        if (column != 0) {
            contentHeight += ROW;
        }
        if (scroll > 0 && contentHeight <= viewportHeight()) {
            scroll = 0;
            rebuildWidgets();
        }
    }

    private void buildAppearance() {
        section("screen.survival_elements.config.section.hud");

        cycle("screen.survival_elements.config.hud_mode", new Boolean[]{false, true},
                HudConfig.compatibilityMode(),
                value -> Component.translatable(value
                        ? "screen.survival_elements.config.hud_mode.compatible"
                        : "screen.survival_elements.config.hud_mode.full"),
                HudConfig::setCompatibilityMode);
        cycle("screen.survival_elements.config.position", HudConfig.Position.values(),
                HudConfig.position(), value -> Component.translatable(
                        "screen.survival_elements.config.position." + value.name().toLowerCase()),
                HudConfig::setPosition);
        cycle("screen.survival_elements.config.layout", HudConfig.Layout.values(),
                HudConfig.layout(), value -> Component.translatable(
                        "screen.survival_elements.config.layout." + value.name().toLowerCase()),
                HudConfig::setLayout);
        cycle("screen.survival_elements.config.columns", new Integer[]{1, 2, 3, 4},
                HudConfig.columns(), value -> Component.literal(Integer.toString(value)),
                HudConfig::setColumns);
        toggle("screen.survival_elements.config.hunger_blink", HudConfig.hungerBlink(),
                HudConfig::setHungerBlink);

        addPreview();

        section("screen.survival_elements.config.section.effects");
        toggle("screen.survival_elements.config.sanity_effects", HudConfig.sanityEffects(),
                HudConfig::setSanityEffects);
        toggle("screen.survival_elements.config.cellar_wind", HudConfig.cellarWind(),
                HudConfig::setCellarWind);
        toggle("screen.survival_elements.config.freezing_effect", HudConfig.freezingEffect(),
                HudConfig::setFreezingEffect);
        toggle("screen.survival_elements.config.heat_effect", HudConfig.heatEffect(),
                HudConfig::setHeatEffect);

        section("screen.survival_elements.config.section.visual");
        toggle("screen.survival_elements.config.show_temperature", HudConfig.showTemperature(),
                HudConfig::setShowTemperature);
        toggle("screen.survival_elements.config.show_humidity", HudConfig.showHumidity(),
                HudConfig::setShowHumidity);
        toggle("screen.survival_elements.config.show_sanity", HudConfig.showSanity(),
                HudConfig::setShowSanity);
        toggle("screen.survival_elements.config.show_luck", HudConfig.showLuck(),
                HudConfig::setShowLuck);
    }

    private void buildGameplay() {
        section("screen.survival_elements.config.section.mechanics");
        toggle("screen.survival_elements.config.mechanic.food_spoilage", MechanicsConfig.foodSpoilage(),
                MechanicsConfig::setFoodSpoilage);
        toggle("screen.survival_elements.config.mechanic.temperature", MechanicsConfig.temperature(),
                MechanicsConfig::setTemperature);
        toggle("screen.survival_elements.config.mechanic.ice_cellar", MechanicsConfig.iceCellar(),
                MechanicsConfig::setIceCellar);
        toggle("screen.survival_elements.config.mechanic.cold_storage", MechanicsConfig.coldStorage(),
                MechanicsConfig::setColdStorage);
        toggle("screen.survival_elements.config.mechanic.sanity", MechanicsConfig.sanity(),
                MechanicsConfig::setSanity);
        toggle("screen.survival_elements.config.mechanic.luck", MechanicsConfig.luck(),
                MechanicsConfig::setLuck);

        section("screen.survival_elements.config.section.falling_trees");
        toggle("config.survival_elements.falling_trees.enabled", FallingTreesConfig.enabled(),
                FallingTreesConfig::setEnabled);
        toggle("config.survival_elements.falling_trees.crush_damage", FallingTreesConfig.crushDamage(),
                FallingTreesConfig::setCrushDamage);
        toggle("config.survival_elements.falling_trees.chain_reactions", FallingTreesConfig.chainReactions(),
                FallingTreesConfig::setChainReactions);
        toggle("config.survival_elements.falling_trees.sneak_disables", FallingTreesConfig.sneakDisables(),
                FallingTreesConfig::setSneakDisables);
        toggle("config.survival_elements.falling_trees.wet_wood", FallingTreesConfig.wetWood(),
                FallingTreesConfig::setWetWood);
    }

    private void buildVanilla() {
        section("screen.survival_elements.config.section.vanilla");
        cycle("screen.survival_elements.config.subpage_style", new Boolean[]{true, false},
                HudConfig.restyleVanillaScreens(),
                value -> Component.translatable(value
                        ? "screen.survival_elements.config.subpage_style.restyled"
                        : "screen.survival_elements.config.subpage_style.vanilla"),
                HudConfig::setRestyleVanillaScreens);
        newLine();
        if (!SodiumCompat.available()) {
            action("screen.survival_elements.config.vanilla.video",
                    () -> open(new VideoSettingsScreen(this, minecraft, options)));
        }
        action("screen.survival_elements.config.vanilla.sound",
                () -> open(new SoundOptionsScreen(this, options)));
        action("screen.survival_elements.config.vanilla.controls",
                () -> open(new ControlsScreen(this, options)));
        action("screen.survival_elements.config.vanilla.language",
                () -> open(new LanguageSelectScreen(this, options, minecraft.getLanguageManager())));
        action("screen.survival_elements.config.vanilla.chat",
                () -> open(new ChatOptionsScreen(this, options)));
        action("screen.survival_elements.config.vanilla.resource_packs", this::openResourcePacks);
        action("screen.survival_elements.config.vanilla.accessibility",
                () -> open(new AccessibilityOptionsScreen(this, options)));
        action("screen.survival_elements.config.vanilla.skin",
                () -> open(new SkinCustomizationScreen(this, options)));
        action("screen.survival_elements.config.vanilla.telemetry",
                () -> open(new TelemetryInfoScreen(this, options)));
        action("screen.survival_elements.config.vanilla.online",
                () -> open(new OnlineOptionsScreen(this, options)));
        action("screen.survival_elements.config.vanilla.credits",
                () -> open(new CreditsAndAttributionScreen(this)));
    }

    private void buildAdvanced() {
        columnCount = 1;
        columnWidth = Math.min(contentWidth, 420);

        if (sodiumPage >= 0) {
            buildSodiumPage();
            return;
        }

        List<SodiumCompat.PageView> pages = SodiumCompat.pages();

        section("screen.survival_elements.config.advanced_display.vanilla_video");
        action("screen.survival_elements.config.advanced_display.vanilla_display",
                this::openVanillaVideo);
        action("screen.survival_elements.config.advanced_display.vanilla_quality",
                this::openVanillaVideo);
        action("screen.survival_elements.config.advanced_display.vanilla_preferences",
                this::openVanillaVideo);
        newLine();

        section("screen.survival_elements.config.advanced_display.sodium");
        if (SodiumCompat.available()) {
            boolean any = false;
            for (int i = 0; i < pages.size(); i++) {
                SodiumCompat.PageView page = pages.get(i);
                if (!isSodium(page)) {
                    continue;
                }
                any = true;
                sodiumLink(page, i);
            }
            if (!any) {
                unavailableLine();
            }
        } else {
            unavailableLine();
        }
        newLine();

        section("screen.survival_elements.config.advanced_display.iris");
        if (IrisCompat.available()) {
            action("screen.survival_elements.config.advanced_display.iris.shader_packs",
                    this::openIris);
            action("screen.survival_elements.config.advanced_display.iris.open",
                    this::openIris);
        } else {
            unavailableLine();
        }
        newLine();

        // Any other mod that registers config pages through Sodium (Sodium
        // Extra, for example) is listed automatically with its own pages.
        java.util.Set<String> rendered = new java.util.LinkedHashSet<>();
        for (int i = 0; i < pages.size(); i++) {
            SodiumCompat.PageView page = pages.get(i);
            if (isSodium(page) || isIris(page) || !rendered.add(page.modId())) {
                continue;
            }
            String name = page.modName() == null || page.modName().isBlank()
                    ? page.modId()
                    : page.modName();
            heading(Component.literal(name));
            for (int j = i; j < pages.size(); j++) {
                SodiumCompat.PageView candidate = pages.get(j);
                if (page.modId().equals(candidate.modId())) {
                    sodiumLink(candidate, j);
                }
            }
            newLine();
        }
    }

    private void buildSodiumPage() {
        List<SodiumCompat.PageView> pages = SodiumCompat.pages();
        if (sodiumPage >= pages.size()) {
            sodiumPage = -1;
            buildAdvanced();
            return;
        }
        action("screen.survival_elements.config.advanced_display.back", () -> {
            sodiumPage = -1;
            scroll = advancedScroll;
            rebuildWidgets();
        });
        newLine();

        SodiumCompat.PageView page = pages.get(sodiumPage);
        heading(page.name());
        if (page.external() != null) {
            action(page.name(), null, () -> page.external().accept(this));
            return;
        }
        for (SodiumCompat.GroupView group : page.groups()) {
            if (group.name() != null && !group.name().getString().isBlank()) {
                heading(group.name());
            }
            for (SodiumCompat.OptionView option : group.options()) {
                sodiumOption(option);
            }
            newLine();
        }
    }

    private void sodiumLink(SodiumCompat.PageView page, int index) {
        action(page.name(), null, () -> {
            if (page.external() != null) {
                page.external().accept(this);
                return;
            }
            advancedScroll = scroll;
            sodiumPage = index;
            scroll = 0;
            rebuildWidgets();
        });
    }

    private void unavailableLine() {
        line(Component.translatable("screen.survival_elements.config.advanced_display.not_installed"),
                0xFF8B98AA);
        cursorY += 18;
    }

    private static boolean isSodium(SodiumCompat.PageView page) {
        return "sodium".equalsIgnoreCase(page.modId());
    }

    private static boolean isIris(SodiumCompat.PageView page) {
        return "iris".equalsIgnoreCase(page.modId())
                || "iris".equalsIgnoreCase(page.modName());
    }

    private static boolean advancedGraphicsAvailable() {
        return SodiumCompat.available() || IrisCompat.available();
    }

    private void openVanillaVideo() {
        open(new VideoSettingsScreen(this, minecraft, options));
    }

    private void openIris() {
        Screen screen = IrisCompat.shaderPackScreen(this);
        if (screen != null) {
            open(screen);
        }
    }

    private void buildOther() {
        section("screen.survival_elements.config.section.addons");
        action("screen.survival_elements.config.manage_addons",
                () -> open(new AddonConfigScreen(this, options)));
        action("screen.survival_elements.config.market", () -> {
        });
        action("screen.survival_elements.config.modpack", () -> {
        });
        action("screen.survival_elements.config.open_addons", this::openAddonFolder);
        action("screen.survival_elements.config.addon_docs",
                () -> clickUrlAction(minecraft, this,
                        URI.create("https://docs.moerain.cn/survival-elements/addons.html")));

        newLine();
        section("screen.survival_elements.config.section.about");
        textLines.add(new TextLine(Component.translatable("screen.survival_elements.config.version",
                Platform.getMod(Survival_elements.MOD_ID).getVersion()), contentX, cursorY + 2, 0xFFC5CFE0));
        cursorY += 18;
        textLines.add(new TextLine(Component.literal("Minecraft 26.3 · Fabric / NeoForge"),
                contentX, cursorY + 2, 0xFF8B98AA));
        cursorY += 18;
    }

    private void addPreview() {
        newLine();
        line(Component.translatable("screen.survival_elements.config.preview"), 0xFF9FE7DF);
        cursorY += 16;
        previewX = contentX;
        previewY = cursorY;
        previewWidth = Math.min(224, contentWidth);
        cursorY += 58;
    }

    /** A fixed heading for the selected category is drawn directly in extractRenderState. */

    private void section(String key) {
        heading(Component.translatable(key));
    }

    private void heading(Component text) {
        newLine();
        line(Component.literal("-> ").append(text), 0xFFF0F5FD);
        cursorY += 20;
    }

    private void line(Component text, int color) {
        if (visible(cursorY, 10)) {
            textLines.add(new TextLine(text, contentX, cursorY, color));
        }
    }

    private void toggle(String key, boolean value, Consumer<Boolean> listener) {
        boolean[] state = {value};
        Button button = Button.builder(toggleText(key, state[0]), pressed -> {
                    state[0] = !state[0];
                    pressed.setMessage(toggleText(key, state[0]));
                    listener.accept(state[0]);
                })
                .tooltip(Tooltip.create(Component.translatable(key + ".tooltip")))
                .build();
        addControl(button);
    }

    private <T> void cycle(String key, T[] values, T current, Function<T, Component> naming,
                           Consumer<T> listener) {
        int start = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(current)) {
                start = i;
                break;
            }
        }
        int[] index = {start};
        Button button = Button.builder(cycleText(key, naming.apply(values[start])), pressed -> {
                    index[0] = (index[0] + 1) % values.length;
                    pressed.setMessage(cycleText(key, naming.apply(values[index[0]])));
                    listener.accept(values[index[0]]);
                })
                .tooltip(Tooltip.create(Component.translatable(key + ".tooltip")))
                .build();
        addControl(button);
    }

    private void action(String key, Runnable action) {
        Button button = Button.builder(Component.translatable(key), pressed -> action.run())
                .tooltip(Tooltip.create(Component.translatable(key + ".tooltip")))
                .build();
        if (key.endsWith(".market") || key.endsWith(".modpack")) {
            button.active = false;
        }
        addControl(button);
    }

    private void action(Component label, @Nullable Component tooltip, Runnable action) {
        Button button = Button.builder(label, pressed -> action.run()).build();
        applyTooltip(button, tooltip);
        addControl(button);
    }

    private void sodiumOption(SodiumCompat.OptionView option) {
        switch (option.kind()) {
            case SodiumCompat.OptionView.BOOLEAN -> {
                Component label = sodiumMessage(option, Component.translatable(option.booleanValue()
                        ? "screen.survival_elements.config.on"
                        : "screen.survival_elements.config.off"));
                Button button = Button.builder(label, pressed -> {
                    option.toggleBoolean();
                    rebuildWidgets();
                }).build();
                button.active = option.enabled();
                applyTooltip(button, option.tooltip());
                addControl(button);
            }
            case SodiumCompat.OptionView.ENUM -> {
                Object current = option.enumValues().isEmpty()
                        ? null
                        : option.enumValues().get(Math.max(0, option.enumIndex()));
                Component value = current == null
                        ? Component.literal("-")
                        : SodiumCompat.formatEnumeration(option, current);
                Button button = Button.builder(sodiumMessage(option, value), pressed -> {
                    option.cycleEnum();
                    rebuildWidgets();
                }).build();
                button.active = option.enabled() && !option.enumValues().isEmpty();
                applyTooltip(button, option.tooltip());
                addControl(button);
            }
            case SodiumCompat.OptionView.INTEGER -> addControl(new SodiumSlider(option));
            case SodiumCompat.OptionView.ACTION -> {
                Button button = Button.builder(option.name(), pressed -> {
                    if (option.action() != null) {
                        option.action().accept(this);
                    }
                }).build();
                button.active = option.enabled();
                applyTooltip(button, option.tooltip());
                addControl(button);
            }
            default -> {
            }
        }
    }

    private static Component sodiumMessage(SodiumCompat.OptionView option, Component value) {
        return Component.empty().append(option.name()).append(Component.literal(": ")).append(value);
    }

    private static void applyTooltip(AbstractWidget widget, @Nullable Component tooltip) {
        if (tooltip != null && !tooltip.getString().isEmpty()) {
            widget.setTooltip(Tooltip.create(tooltip));
        }
    }

    private final class SodiumSlider extends AbstractSliderButton {
        private final SodiumCompat.OptionView option;

        private SodiumSlider(SodiumCompat.OptionView option) {
            super(0, 0, columnWidth, 20,
                    sodiumMessage(option, SodiumCompat.formatInteger(option, option.integerValue())),
                    fraction(option, option.integerValue()));
            this.option = option;
            this.active = option.enabled();
            applyTooltip(this, option.tooltip());
        }

        private int steppedValue() {
            int range = option.integerMax() - option.integerMin();
            int raw = option.integerMin() + (int) Math.round(value * range);
            int snapped = option.integerMin() + Math.round(
                    (raw - option.integerMin()) / (float) option.integerStep()) * option.integerStep();
            return Math.clamp(snapped, option.integerMin(), option.integerMax());
        }

        @Override
        protected void updateMessage() {
            setMessage(sodiumMessage(option, SodiumCompat.formatInteger(option, steppedValue())));
        }

        @Override
        protected void applyValue() {
            option.setInteger(steppedValue());
        }

        @Override
        public void onRelease(MouseButtonEvent event) {
            super.onRelease(event);
            SodiumCompat.applyAll();
            rebuildWidgets();
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            boolean handled = super.keyPressed(event);
            if (handled) {
                SodiumCompat.applyAll();
                rebuildWidgets();
            }
            return handled;
        }

        private static double fraction(SodiumCompat.OptionView option, int value) {
            int range = option.integerMax() - option.integerMin();
            return range <= 0 ? 0.0 : (value - option.integerMin()) / (double) range;
        }
    }

    private void addControl(AbstractWidget widget) {
        int x = contentX + column * (columnWidth + GAP);
        boolean shown = visible(cursorY, 20);
        // Note: setRectangle is (width, height, x, y) in this version, unlike
        // the (x, y, width, height) ordering used by Button.Builder#bounds.
        widget.setRectangle(columnWidth, 20, x, cursorY);
        if (shown) {
            addRenderableWidget(widget);
        }
        column++;
        if (column >= columnCount) {
            column = 0;
            cursorY += ROW;
        }
    }

    private void newLine() {
        if (column != 0) {
            column = 0;
            cursorY += ROW;
        }
    }

    private boolean visible(int y, int height) {
        return y >= CONTENT_TOP + CATEGORY_HEADER_HEIGHT - 2 && y + height <= contentBottom + 2;
    }

    private int viewportHeight() {
        return contentBottom - (CONTENT_TOP + CATEGORY_HEADER_HEIGHT);
    }

    private static Component toggleText(String key, boolean value) {
        return cycleText(key, Component.translatable(value
                ? "screen.survival_elements.config.on"
                : "screen.survival_elements.config.off"));
    }

    private static Component cycleText(String key, Component value) {
        return Component.translatable(key, value);
    }

    private void open(Screen screen) {
        minecraft.gui.setScreen(screen);
    }

    private void openResourcePacks() {
        minecraft.gui.setScreen(new PackSelectionScreen(minecraft.getResourcePackRepository(), repository -> {
            options.updateResourcePacks(repository);
            minecraft.gui.setScreen(this);
        }, minecraft.getResourcePackDirectory(), Component.translatable("resourcePack.title")));
    }

    private void openAddonFolder() {
        try {
            Desktop.getDesktop().open(AddonLoader.directory().toFile());
        } catch (IOException | UnsupportedOperationException error) {
            Survival_elements.LOGGER.warn("Could not open the SE add-on folder", error);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(6, PANEL_TOP, sidebarWidth + 4, height - 8, 0x66101820);
        graphics.fill(sidebarWidth + 12, PANEL_TOP, width - 6, height - 8, 0x44101820);
        graphics.fill(6, HEADER_BOTTOM, width - 6, HEADER_BOTTOM + 1, 0xAA8B98AA);
        graphics.fill(6, PANEL_TOP, sidebarWidth + 4, PANEL_TOP + 1, 0x558B98AA);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Component title = Component.translatable("screen.survival_elements.config");
        Component subtitle = Component.translatable("screen.survival_elements.config.subtitle");
        int titleWidth = font.width(title);
        int subtitleWidth = font.width(subtitle);
        int titleX = Math.max(100, width - 14 - titleWidth - 14 - subtitleWidth);
        graphics.text(font, title, titleX, 15, 0xFFF0F5FD, true);
        graphics.text(font, subtitle, titleX + titleWidth + 14, 15, 0xFF9FE7DF, false);

        graphics.text(font, Component.literal("▶ " + category.label().getString()), contentX, CONTENT_TOP, 0xFFF0F5FD, true);
        graphics.fill(contentX, CONTENT_TOP + 16, contentX + contentWidth, CONTENT_TOP + 17, 0x55A8B2C1);

        for (TextLine line : textLines) {
            graphics.text(font, line.text(), line.x(), line.y(), line.color(), false);
        }
        if (category == Category.APPEARANCE) {
            drawPreview(graphics);
        }
        graphics.text(font, Component.translatable("screen.survival_elements.config.version",
                Platform.getMod(Survival_elements.MOD_ID).getVersion()), 12, height - 44, 0xFF8B98AA, false);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    private void drawPreview(GuiGraphicsExtractor graphics) {
        if (previewX < 0 || previewY < 0 || !visible(previewY, 54)) {
            return;
        }
        graphics.fill(previewX - 4, previewY - 3, previewX + previewWidth + 4, previewY + 53, 0x55101820);
        graphics.fill(previewX - 4, previewY - 3, previewX + previewWidth + 4, previewY - 2, 0x556E7F96);
        int barWidth = Math.min(132, previewWidth - 26);
        int y = previewY + 5;
        if (HudConfig.showTemperature()) {
            drawMiniBar(graphics, previewX + 4, y, barWidth, 0.72f, 0xFF487854, "A");
            y += 12;
        }
        if (HudConfig.showSanity()) {
            drawMiniBar(graphics, previewX + 4, y, barWidth, 0.58f, 0xFF6E8E6A, "B");
            y += 12;
        }
        if (HudConfig.showHumidity()) {
            drawMiniBar(graphics, previewX + 4, y, barWidth, 0.44f, 0xFF306EAE, "C");
            y += 12;
        }
        if (!HudConfig.compatibilityMode()) {
            graphics.text(font, Component.literal("♥♥♥♥♥♥♥♥♥♥"), previewX + 6, y + 1, 0xFFC0392B, false);
        } else {
            graphics.text(font, Component.literal("…"), previewX + 6, y + 1, 0xFF8B98AA, false);
        }
    }

    private static void drawMiniBar(GuiGraphicsExtractor graphics, int x, int y, int width, float fill,
                                    int color, String label) {
        graphics.text(Minecraft.getInstance().font, label, x, y, 0xFFC5CFE0, false);
        int start = x + 12;
        graphics.fill(start, y, start + width, y + 7, 0xCC181818);
        graphics.fill(start + 1, y + 1, start + 1 + Math.round((width - 2) * fill), y + 6, color);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX < contentX || mouseX > contentX + contentWidth) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
        }
        int max = Math.max(0, contentHeight - viewportHeight());
        if (max == 0) {
            return false;
        }
        int next = Math.clamp(scroll - (int) Math.signum(scrollY) * ROW, 0, max);
        if (next != scroll) {
            scroll = next;
            rebuildWidgets();
            return true;
        }
        return false;
    }

    @Override
    public void onClose() {
        Screen target = lastScreen;
        while (target instanceof OptionsScreen optionsScreen) {
            target = optionsScreen.getLastScreen();
        }
        minecraft.gui.setScreen(target);
    }

    private enum Category {
        APPEARANCE("screen.survival_elements.config.category.appearance"),
        GAMEPLAY("screen.survival_elements.config.category.gameplay"),
        VANILLA("screen.survival_elements.config.category.vanilla"),
        ADVANCED("screen.survival_elements.config.advanced_display"),
        OTHER("screen.survival_elements.config.category.other");

        private final String key;

        Category(String key) {
            this.key = key;
        }

        private Component label() {
            return Component.translatable(key);
        }

        private Component tooltip() {
            return Component.translatable(key + ".tooltip");
        }
    }

    private record TextLine(Component text, int x, int y, int color) {
    }
}
