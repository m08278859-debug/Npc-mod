package com.nexor.npcstudio.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/** Searchable visual catalogue of all registered vanilla and modded items. */
public class ItemPickerScreen extends Screen {
    private static final int COLUMNS = 9;
    private static final int ROWS = 5;
    private static final int PAGE_SIZE = COLUMNS * ROWS;
    private final Screen parent;
    private final Consumer<ItemStack> onSelect;
    private EditBox searchBox;
    private List<Item> filtered = List.of();
    private int page;

    private ItemPickerScreen(Screen parent, Consumer<ItemStack> onSelect) {
        super(Component.literal("Выбор предмета"));
        this.parent = parent;
        this.onSelect = onSelect;
    }

    public static void open(Screen parent, Consumer<ItemStack> onSelect) {
        Minecraft.getInstance().setScreen(new ItemPickerScreen(parent, onSelect));
    }

    @Override
    protected void init() {
        int left = (width - 340) / 2;
        int top = (height - 284) / 2;
        searchBox = new EditBox(font, left + 10, top + 34, 320, 20, Component.literal("Поиск"));
        searchBox.setHint(Component.literal("Название предмета или ID"));
        searchBox.setResponder(value -> {
            page = 0;
            rebuildFiltered();
        });
        addRenderableWidget(searchBox);

        addRenderableWidget(Button.builder(Component.literal("Очистить слот"), button -> {
            onSelect.accept(ItemStack.EMPTY);
            Minecraft.getInstance().setScreen(parent);
        }).bounds(left + 10, top + 8, 110, 20).build());
        addRenderableWidget(Button.builder(Component.literal("←"), button -> {
            page = Math.max(0, page - 1);
        }).bounds(left + 210, top + 250, 40, 20).build());
        addRenderableWidget(Button.builder(Component.literal("→"), button -> {
            int pages = Math.max(1, (filtered.size() + PAGE_SIZE - 1) / PAGE_SIZE);
            page = Math.min(pages - 1, page + 1);
        }).bounds(left + 258, top + 250, 40, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Назад"), button -> onClose())
                .bounds(left + 302, top + 250, 38, 20).build());
        rebuildFiltered();
    }

    private void rebuildFiltered() {
        String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        filtered = BuiltInRegistries.ITEM.stream()
                .filter(item -> item != Items.AIR)
                .filter(item -> {
                    if (query.isEmpty()) return true;
                    String name = item.getDescription().getString().toLowerCase(Locale.ROOT);
                    String id = BuiltInRegistries.ITEM.getKey(item).toString().toLowerCase(Locale.ROOT);
                    return name.contains(query) || id.contains(query);
                })
                .sorted(Comparator.comparing(item -> item.getDescription().getString().toLowerCase(Locale.ROOT)))
                .toList();
    }

    private int pages() {
        return Math.max(1, (filtered.size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int left = (width - 340) / 2;
            int top = (height - 284) / 2;
            int gridX = left + 14;
            int gridY = top + 64;
            if (mouseX >= gridX && mouseX < gridX + COLUMNS * 34
                    && mouseY >= gridY && mouseY < gridY + ROWS * 34) {
                int col = (int) ((mouseX - gridX) / 34);
                int row = (int) ((mouseY - gridY) / 34);
                int index = page * PAGE_SIZE + row * COLUMNS + col;
                if (index >= 0 && index < filtered.size()) {
                    onSelect.accept(new ItemStack(filtered.get(index), 1));
                    Minecraft.getInstance().setScreen(parent);
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - 340) / 2;
        int top = (height - 284) / 2;
        graphics.fill(left, top, left + 340, top + 284, 0xF0101722);
        graphics.fill(left, top, left + 340, top + 2, 0xFF56A9E8);
        graphics.drawCenteredString(font, "ВЫБЕРИ ПРЕДМЕТ", width / 2, top + 14, 0xFFFFFF);

        int start = page * PAGE_SIZE;
        ItemStack hovered = ItemStack.EMPTY;
        for (int i = 0; i < PAGE_SIZE && start + i < filtered.size(); i++) {
            int col = i % COLUMNS;
            int row = i / COLUMNS;
            int x = left + 14 + col * 34;
            int y = top + 64 + row * 34;
            graphics.fill(x, y, x + 28, y + 28, 0x88334255);
            ItemStack stack = new ItemStack(filtered.get(start + i));
            graphics.renderItem(stack, x + 6, y + 6);
            if (mouseX >= x && mouseX < x + 28 && mouseY >= y && mouseY < y + 28) {
                hovered = stack;
            }
        }
        graphics.drawString(font, "Предметов: " + filtered.size() + " • страница "
                + (page + 1) + "/" + pages(), left + 12, top + 271, 0xAFCBE5);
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
