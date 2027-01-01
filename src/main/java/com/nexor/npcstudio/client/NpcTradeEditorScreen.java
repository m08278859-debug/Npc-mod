package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.trade.NpcTradeOffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Visual trade editor: click item slots, choose from the item catalogue and set stack counts. */
public class NpcTradeEditorScreen extends Screen {
    private static final int PANEL_WIDTH = 470;
    private static final int PANEL_HEIGHT = 326;
    private static final int ROWS_PER_PAGE = 5;
    private static final int PAGE_COUNT = 6;
    private static final int[] SLOT_OFFSETS = {108, 225, 350};

    private final StudioNpcEntity npc;
    private final Screen parent;
    private final Consumer<String> saveCallback;
    private final ItemStack[] stacks = new ItemStack[90];
    private final EditBox[][] countBoxes = new EditBox[ROWS_PER_PAGE][3];
    private int page;

    private NpcTradeEditorScreen(StudioNpcEntity npc, Screen parent, String initialTrades,
                                 Consumer<String> saveCallback) {
        super(Component.literal("NEXOR NPC STUDIO — ТОРГОВЛЯ"));
        this.npc = npc;
        this.parent = parent;
        this.saveCallback = saveCallback;
        for (int i = 0; i < stacks.length; i++) stacks[i] = ItemStack.EMPTY;

        if (initialTrades != null && !initialTrades.isBlank()) {
            loadOffers(NpcTradeOffer.parseAll(initialTrades));
        } else {
            loadSyncedSlots(npc.getTradeEditorData());
            if (isEmpty()) loadOffers(NpcTradeOffer.parseAll(npc.getTradesText()));
        }
    }

    public static void open(StudioNpcEntity npc, Screen parent, String initialTrades,
                            Consumer<String> saveCallback) {
        Minecraft.getInstance().setScreen(
                new NpcTradeEditorScreen(npc, parent, initialTrades, saveCallback));
    }

    private boolean isEmpty() {
        for (ItemStack stack : stacks) if (!stack.isEmpty()) return false;
        return true;
    }

    private void loadOffers(List<NpcTradeOffer> offers) {
        for (int i = 0; i < Math.min(30, offers.size()); i++) {
            NpcTradeOffer offer = offers.get(i);
            stacks[i * 3] = offer.paymentOne().copy();
            stacks[i * 3 + 1] = offer.paymentTwo().copy();
            stacks[i * 3 + 2] = offer.result().copy();
        }
    }

    private void loadSyncedSlots(String encoded) {
        if (encoded == null || encoded.isBlank()) return;
        String[] parts = encoded.split(";", -1);
        for (int i = 0; i < Math.min(stacks.length, parts.length); i++) {
            if (!parts[i].isBlank()) {
                ItemStack stack = NpcTradeOffer.parseStack(parts[i]);
                stacks[i] = stack.isEmpty() ? ItemStack.EMPTY : stack;
            }
        }
    }

    @Override
    protected void init() {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;

        for (int row = 0; row < ROWS_PER_PAGE; row++) {
            int globalRow = page * ROWS_PER_PAGE + row;
            int y = top + 64 + row * 40;
            for (int slot = 0; slot < 3; slot++) {
                int index = globalRow * 3 + slot;
                ItemStack stack = stacks[index];
                EditBox box = new EditBox(font, left + SLOT_OFFSETS[slot] + 25,
                        y + 3, 34, 18, Component.empty());
                box.setMaxLength(2);
                box.setFilter(value -> value.isEmpty() || value.matches("\\d{1,2}"));
                box.setValue(stack.isEmpty() ? "" : Integer.toString(stack.getCount()));
                box.setEditable(!stack.isEmpty());
                box.setTextColor(0xFFFFFF);
                box.setResponder(value -> {
                    if (stacks[index].isEmpty() || value.isBlank()) return;
                    try {
                        int amount = Math.max(1, Math.min(64, Integer.parseInt(value)));
                        stacks[index].setCount(amount);
                    } catch (NumberFormatException ignored) {
                        // Ignore a temporarily incomplete number while the player edits it.
                    }
                });
                countBoxes[row][slot] = box;
                addRenderableWidget(box);
            }

            final int rowIndex = globalRow;
            addRenderableWidget(Button.builder(Component.literal("×"), button -> {
                stacks[rowIndex * 3] = ItemStack.EMPTY;
                stacks[rowIndex * 3 + 1] = ItemStack.EMPTY;
                stacks[rowIndex * 3 + 2] = ItemStack.EMPTY;
                rebuildWidgets();
            }).bounds(left + 428, y + 4, 22, 18).build());
        }

        addRenderableWidget(Button.builder(Component.literal("←"), button -> {
            page = Math.max(0, page - 1);
            rebuildWidgets();
        }).bounds(left + 14, top + 287, 40, 20).build());
        addRenderableWidget(Button.builder(Component.literal("→"), button -> {
            page = Math.min(PAGE_COUNT - 1, page + 1);
            rebuildWidgets();
        }).bounds(left + 62, top + 287, 40, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Сохранить сделки"), button -> saveAndReturn())
                .bounds(left + 242, top + 287, 125, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Назад"), button -> onClose())
                .bounds(left + 375, top + 287, 78, 22).build());
    }

    private void saveAndReturn() {
        List<String> encodedOffers = new ArrayList<>();
        for (int row = 0; row < 30; row++) {
            ItemStack first = stacks[row * 3];
            ItemStack second = stacks[row * 3 + 1];
            ItemStack result = stacks[row * 3 + 2];
            if (first.isEmpty() || result.isEmpty()) continue;
            String payment = stackSpec(first);
            if (!second.isEmpty()) payment += " + " + stackSpec(second);
            encodedOffers.add(payment + " > " + stackSpec(result));
        }
        saveCallback.accept(String.join(";", encodedOffers));
        Minecraft.getInstance().setScreen(parent);
    }

    private static String stackSpec(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()) + "*" + stack.getCount();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int left = (width - PANEL_WIDTH) / 2;
            int top = (height - PANEL_HEIGHT) / 2;
            for (int row = 0; row < ROWS_PER_PAGE; row++) {
                int globalRow = page * ROWS_PER_PAGE + row;
                int y = top + 64 + row * 40;
                for (int slot = 0; slot < 3; slot++) {
                    int x = left + SLOT_OFFSETS[slot];
                    if (mouseX >= x && mouseX < x + 22 && mouseY >= y && mouseY < y + 22) {
                        final int index = globalRow * 3 + slot;
                        ItemPickerScreen.open(this, selected -> {
                            stacks[index] = selected.copy();
                            rebuildWidgets();
                        });
                        return true;
                    }
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xF0101722);
        graphics.fill(left, top, left + PANEL_WIDTH, top + 2, 0xFF56A9E8);
        graphics.drawCenteredString(font, "НАСТРОЙКА ТОРГОВЛИ NPC", width / 2, top + 10, 0xFFFFFF);
        graphics.drawString(font, "Покупка 1", left + 108, top + 43, 0xBBD8F2);
        graphics.drawString(font, "Покупка 2", left + 225, top + 43, 0xBBD8F2);
        graphics.drawString(font, "Отдаёт", left + 350, top + 43, 0xBBD8F2);

        ItemStack hovered = ItemStack.EMPTY;
        for (int row = 0; row < ROWS_PER_PAGE; row++) {
            int globalRow = page * ROWS_PER_PAGE + row;
            int y = top + 64 + row * 40;
            graphics.fill(left + 10, y - 3, left + 458, y + 34, 0x77334255);
            graphics.drawString(font, String.format(java.util.Locale.ROOT, "%02d", globalRow + 1),
                    left + 20, y + 7, 0xFFFFFF);
            graphics.drawString(font, "→", left + 322, y + 7, 0xFFFFFF);
            for (int slot = 0; slot < 3; slot++) {
                int index = globalRow * 3 + slot;
                int x = left + SLOT_OFFSETS[slot];
                ItemStack stack = stacks[index];
                graphics.fill(x - 2, y - 2, x + 24, y + 24, 0xFF8797A8);
                graphics.fill(x - 1, y - 1, x + 23, y + 23, 0xFF202A36);
                if (stack.isEmpty()) {
                    graphics.drawCenteredString(font, "+", x + 11, y + 6, 0xFFB7C7D8);
                } else {
                    graphics.renderItem(stack, x + 3, y + 3);
                    graphics.renderItemDecorations(font, stack, x + 3, y + 3);
                    if (mouseX >= x && mouseX < x + 22 && mouseY >= y && mouseY < y + 22) {
                        hovered = stack;
                    }
                }
            }
        }

        graphics.drawString(font, "Выбери предмет в слоте и укажи количество рядом.",
                left + 114, top + 260, 0xAFCBE5);
        graphics.drawString(font, "Страница " + (page + 1) + " / " + PAGE_COUNT
                + " • всего 30 сделок", left + 118, top + 293, 0xAFCBE5);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (!hovered.isEmpty()) graphics.renderTooltip(font, hovered, mouseX, mouseY);
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
