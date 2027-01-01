package com.nexor.npcstudio.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Browser of registered item models. Rendering ItemStacks uses the actual baked
 * item model and its linked texture, including items supplied by loaded mods.
 */
public final class ModelTextureLibraryScreen extends Screen {
    private static final int PANEL_WIDTH = 720;
    private static final int PANEL_HEIGHT = 360;
    private static final int PAGE_SIZE = 10;
    private static final int CARD_WIDTH = 204;
    private static final int CARD_HEIGHT = 42;

    private record Entry(ResourceLocation id, Item item) { }

    private final Screen parent;
    private final List<Entry> allItems;
    private EditBox searchBox;
    private int page;
    private ResourceLocation selectedId;

    private ModelTextureLibraryScreen(Screen parent) {
        super(Component.literal("NEXOR — КАТАЛОГ 3D-МОДЕЛЕЙ И ТЕКСТУР"));
        this.parent = parent;
        this.allItems = scanItems();
        this.selectedId = allItems.stream()
                .filter(entry -> entry.id().toString().equals("minecraft:diamond_sword"))
                .map(Entry::id).findFirst()
                .orElse(allItems.isEmpty() ? null : allItems.get(0).id());
    }

    public static void open(Screen parent) {
        Minecraft.getInstance().setScreen(new ModelTextureLibraryScreen(parent));
    }

    private static List<Entry> scanItems() {
        List<Entry> entries = new ArrayList<>();
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
            Item item = BuiltInRegistries.ITEM.get(id);
            if (item == null || item == net.minecraft.world.item.Items.AIR) continue;
            entries.add(new Entry(id, item));
        }
        entries.sort(Comparator
                .comparing((Entry entry) -> entry.item().getDescription().getString(),
                        String.CASE_INSENSITIVE_ORDER)
                .thenComparing(entry -> entry.id().toString()));
        return List.copyOf(entries);
    }

    private List<Entry> filteredItems() {
        String query = searchBox == null ? "" : searchBox.getValue().trim().toLowerCase(Locale.ROOT);
        if (query.isBlank()) return allItems;
        return allItems.stream().filter(entry ->
                entry.id().toString().toLowerCase(Locale.ROOT).contains(query)
                        || entry.item().getDescription().getString().toLowerCase(Locale.ROOT).contains(query))
                .toList();
    }

    private int pageCount() {
        return Math.max(1, (filteredItems().size() + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    @Override
    protected void init() {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;

        searchBox = new EditBox(font, left + 18, top + 40, 350, 20,
                Component.literal("Поиск предмета или мода"));
        searchBox.setMaxLength(100);
        searchBox.setHint(Component.literal("Поиск предмета или namespace..."));
        searchBox.setResponder(value -> page = 0);
        addRenderableWidget(searchBox);

        addRenderableWidget(Button.builder(Component.literal("←"), button -> {
            page = Math.max(0, page - 1);
        }).bounds(left + 18, top + 320, 42, 22).build());
        addRenderableWidget(Button.builder(Component.literal("→"), button -> {
            page = Math.min(pageCount() - 1, page + 1);
        }).bounds(left + 68, top + 320, 42, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Назад"), button -> onClose())
                .bounds(left + PANEL_WIDTH - 128, top + 320, 110, 22).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xE8101722);
        graphics.fill(left, top, left + PANEL_WIDTH, top + 2, 0xFF56A9E8);
        graphics.drawCenteredString(font, title, width / 2, top + 10, 0xFFFFFF);

        List<Entry> visible = filteredItems();
        int pages = Math.max(1, (visible.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        page = Math.min(page, pages - 1);
        graphics.drawString(font, "Предметов найдено: " + visible.size()
                + "   Страница " + (page + 1) + "/" + pages,
                left + 18, top + 65, 0xB8D9FF);

        int start = page * PAGE_SIZE;
        for (int local = 0; local < PAGE_SIZE && start + local < visible.size(); local++) {
            Entry entry = visible.get(start + local);
            int column = local % 2;
            int row = local / 2;
            int cardX = left + 18 + column * (CARD_WIDTH + 12);
            int cardY = top + 82 + row * 46;
            boolean selected = entry.id().equals(selectedId);
            graphics.fill(cardX, cardY, cardX + CARD_WIDTH, cardY + CARD_HEIGHT,
                    selected ? 0xFF294663 : 0xFF1A2735);
            graphics.fill(cardX, cardY, cardX + 2, cardY + CARD_HEIGHT,
                    selected ? 0xFF70C4FF : 0xFF40536A);
            ItemStack stack = new ItemStack(entry.item());
            graphics.renderItem(stack, cardX + 8, cardY + 12);
            String name = font.plainSubstrByWidth(entry.item().getDescription().getString(), CARD_WIDTH - 42);
            graphics.drawString(font, name, cardX + 34, cardY + 8, 0xFFFFFF);
            String idText = font.plainSubstrByWidth(entry.id().toString(), CARD_WIDTH - 42);
            graphics.drawString(font, idText, cardX + 34, cardY + 23, 0x9FB6CA);
        }

        int previewX = left + 456;
        int previewY = top + 78;
        graphics.fill(previewX, previewY, left + PANEL_WIDTH - 18, top + 306, 0xFF1A2735);
        graphics.drawString(font, "ПРЕДПРОСМОТР", previewX + 12, previewY + 10, 0xB8D9FF);

        Entry selected = visible.stream().filter(entry -> entry.id().equals(selectedId))
                .findFirst().orElse(null);
        if (selected == null && !visible.isEmpty()) {
            selected = visible.get(0);
            selectedId = selected.id();
        }
        if (selected != null) {
            graphics.pose().pushPose();
            graphics.pose().translate(previewX + 78.0D, previewY + 58.0D, 100.0D);
            graphics.pose().scale(4.0F, 4.0F, 4.0F);
            graphics.renderItem(new ItemStack(selected.item()), 0, 0);
            graphics.pose().popPose();

            String name = font.plainSubstrByWidth(selected.item().getDescription().getString(), 210);
            graphics.drawCenteredString(font, name, previewX + 120, previewY + 165, 0xFFFFFF);
            graphics.drawString(font, "ID: " + selected.id(), previewX + 12, previewY + 190, 0xAFCBE5);
            String modelId = selected.id().getNamespace() + ":item/" + selected.id().getPath();
            graphics.drawString(font, "Модель: " + font.plainSubstrByWidth(modelId, 190),
                    previewX + 12, previewY + 208, 0xAFCBE5);
            graphics.drawString(font, "Текстура отображается в модели",
                    previewX + 12, previewY + 228, 0x8FCFA8);
        } else {
            graphics.drawString(font, "Ничего не найдено", previewX + 16, previewY + 80, 0xFFFFFF);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int left = (width - PANEL_WIDTH) / 2;
            int top = (height - PANEL_HEIGHT) / 2;
            List<Entry> visible = filteredItems();
            int start = page * PAGE_SIZE;
            for (int local = 0; local < PAGE_SIZE && start + local < visible.size(); local++) {
                int column = local % 2;
                int row = local / 2;
                int cardX = left + 18 + column * (CARD_WIDTH + 12);
                int cardY = top + 82 + row * 46;
                if (mouseX >= cardX && mouseX <= cardX + CARD_WIDTH
                        && mouseY >= cardY && mouseY <= cardY + CARD_HEIGHT) {
                    selectedId = visible.get(start + local).id();
                    return true;
                }
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
