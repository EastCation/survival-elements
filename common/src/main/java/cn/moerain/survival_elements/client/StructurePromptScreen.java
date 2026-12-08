package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.climate.StructureKind;
import cn.moerain.survival_elements.climate.StructurePrompt;
import cn.moerain.survival_elements.climate.StructureResponse;
import dev.architectury.networking.NetworkManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A small yes/no dialog for registering a detected ice cellar or greenhouse. */
public final class StructurePromptScreen extends Screen {
    private static final int WIDTH = 268;
    private static final int HEIGHT = 132;
    private static final String TEXT = "screen.survival_elements.structure.";

    private static StructurePrompt queued;

    private final StructurePrompt prompt;
    private final StructureKind kind;
    private boolean responded;
    private int left;
    private int top;

    private StructurePromptScreen(StructurePrompt prompt) {
        super(Component.translatable(TEXT + "prompt.title"));
        this.prompt = prompt;
        this.kind = StructureKind.byOrdinal(prompt.kind());
    }

    public static void open(StructurePrompt prompt) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui == null) {
            return;
        }
        if (minecraft.gui.screen() instanceof StructurePromptScreen open
                && open.prompt.key().equals(prompt.key())) {
            return;
        }
        if (minecraft.gui.screen() != null) {
            queued = prompt;
            return;
        }
        minecraft.gui.setScreen(new StructurePromptScreen(prompt));
    }

    /** Shows a prompt that arrived while another screen was open. */
    public static void tickQueue() {
        if (queued == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.gui == null) {
            return;
        }
        if (minecraft.level == null) {
            // We left the world before the open screen closed; do not show a
            // prompt from the old save in the next one.
            queued = null;
            return;
        }
        if (minecraft.gui.screen() != null) {
            return;
        }
        StructurePrompt prompt = queued;
        queued = null;
        minecraft.gui.setScreen(new StructurePromptScreen(prompt));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        addRenderableWidget(Button.builder(Component.translatable(TEXT + "register"),
                        button -> respond(true))
                .bounds(left + 22, top + HEIGHT - 34, 104, 20)
                .build());
        addRenderableWidget(Button.builder(Component.translatable(TEXT + "cancel"),
                        button -> respond(false))
                .bounds(left + WIDTH - 126, top + HEIGHT - 34, 104, 20)
                .build());
    }

    private void respond(boolean accept) {
        if (responded) {
            return;
        }
        responded = true;
        if (queued != null && queued.key().equals(prompt.key())) {
            queued = null;
        }
        NetworkManager.sendToServer(new StructureResponse(prompt.key(), accept));
        if (minecraft != null) {
            minecraft.gui.setScreen(null);
        }
    }

    @Override
    public void onClose() {
        if (!responded) {
            responded = true;
            if (queued != null && queued.key().equals(prompt.key())) {
                queued = null;
            }
            NetworkManager.sendToServer(new StructureResponse(prompt.key(), false));
        }
        super.onClose();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(left - 3, top - 3, left + WIDTH + 3, top + HEIGHT + 3, 0xCC0B1118);
        graphics.fill(left - 3, top - 3, left + WIDTH + 3, top - 2, 0xFF9FE7DF);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        Component title = Component.translatable(TEXT + "prompt.title");
        Component name = Component.translatable(TEXT + (kind == StructureKind.GREENHOUSE
                ? "greenhouse" : "ice_cellar"));
        Component message = Component.translatable(TEXT + "prompt.message", name);

        graphics.centeredText(font, title, width / 2, top + 14, 0xFFF0F5FD);
        graphics.centeredText(font, name, width / 2, top + 34, 0xFF9FE7DF);
        graphics.textWithWordWrap(font, message, left + 22, top + 58, WIDTH - 44, 0xFFC5CFE0);
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
