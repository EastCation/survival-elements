package cn.moerain.survival_elements.client;

import cn.moerain.survival_elements.enchanting.SoulEnchantingMenu;
import cn.moerain.survival_elements.sanity.SanityStage;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.enchantment.Enchantment;

public final class SoulEnchantingScreen extends AbstractContainerScreen<SoulEnchantingMenu> {
    private static final String TEXT = "screen.survival_elements.soul_enchanting.";
    private static final Component INVENTORY_LABEL = Component.translatable("container.inventory");
    private static final int ROWS = 4;
    private final Button[] rows = new Button[ROWS];
    private Button previous;
    private Button next;
    private int page;

    public SoulEnchantingScreen(SoulEnchantingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, SoulEnchantingMenu.WIDTH, SoulEnchantingMenu.HEIGHT);
        titleLabelX = 10;
        titleLabelY = 8;
        inventoryLabelX = SoulEnchantingMenu.INVENTORY_X;
        inventoryLabelY = SoulEnchantingMenu.INVENTORY_Y - 12;
    }

    @Override
    protected void init() {
        super.init();
        for (int row = 0; row < ROWS; row++) {
            int offset = row;
            rows[row] = addRenderableWidget(Button.builder(Component.empty(), button -> {
                if (minecraft.gameMode != null) {
                    minecraft.gameMode.handleInventoryButtonClick(menu.containerId, page * ROWS + offset);
                }
            }).bounds(leftPos + 41, topPos + 29 + row * 21, 169, 20).build());
        }
        previous = addRenderableWidget(Button.builder(Component.literal("<"), button -> changePage(-1))
                .bounds(leftPos + 119, topPos + 115, 18, 15)
                .tooltip(Tooltip.create(Component.translatable(TEXT + "previous"))).build());
        next = addRenderableWidget(Button.builder(Component.literal(">"), button -> changePage(1))
                .bounds(leftPos + 192, topPos + 115, 18, 15)
                .tooltip(Tooltip.create(Component.translatable(TEXT + "next"))).build());
        refreshButtons();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        refreshButtons();
    }

    private int pages() {
        return Math.max(1, Math.ceilDiv(menu.offers().size(), ROWS));
    }

    private void changePage(int offset) {
        page = Math.clamp(page + offset, 0, pages() - 1);
        refreshButtons();
    }

    private void refreshButtons() {
        for (int row = 0; row < ROWS; row++) {
            Button button = rows[row];
            int index = page * ROWS + row;
            button.visible = index < menu.offers().size();
            if (!button.visible) {
                continue;
            }
            var offer = menu.offers().get(index);
            var upgrade = menu.upgrade(index);
            Component name = upgrade != null ? Enchantment.getFullname(upgrade.enchantment(), upgrade.level())
                    : menu.enchantment(index).map(value -> value.value().description()).orElse(Component.literal(offer.id().toString()));
            int xp = upgrade == null ? 0 : upgrade.xpCost();
            Component price = xp > 0 ? Component.translatable(TEXT + "sanity_and_xp_cost", offer.sanityCost(), xp)
                    : Component.translatable(TEXT + "sanity_cost", offer.sanityCost());
            button.setMessage(Component.translatable(TEXT + "offer", name, price));
            button.active = upgrade != null && menu.canPay(upgrade);
            Component tooltip = button.getMessage();
            if (upgrade == null) {
                tooltip = Component.translatable(TEXT + "incompatible", name);
            } else if (menu.sanity() < upgrade.sanityCost()) {
                tooltip = Component.translatable(TEXT + "no_sanity", upgrade.sanityCost());
            } else if (!button.active) {
                tooltip = Component.translatable(TEXT + "no_xp", xp);
            }
            button.setTooltip(Tooltip.create(tooltip));
        }
        previous.active = page > 0;
        next.active = page + 1 < pages();
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, 0xFF576075);
        graphics.fill(leftPos + 1, topPos + 1, leftPos + imageWidth - 1, topPos + imageHeight - 1, 0xFF1F2733);
        graphics.fill(leftPos + 7, topPos + 26, leftPos + imageWidth - 7, topPos + 112, 0xFF2B3544);
        for (Slot slot : menu.slots) {
            int x = leftPos + slot.x;
            int y = topPos + slot.y;
            graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF485468);
            graphics.fill(x, y, x + 16, y + 16, 0xFF151B25);
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, title, titleLabelX, titleLabelY, 0xFFF0F5FD, false);
        graphics.text(font, INVENTORY_LABEL, inventoryLabelX, inventoryLabelY, 0xFFC5CFE0, false);
        float sanity = menu.sanity();
        var stage = SanityStage.at(sanity);
        graphics.text(font, Component.translatable(TEXT + "status", (int) sanity, stage.title()), 10, 17, 0xFF9FE7DF, false);
        graphics.centeredText(font, Component.translatable(TEXT + "page", page + 1, pages()), 165, 119, 0xFFC5CFE0);
    }
}
