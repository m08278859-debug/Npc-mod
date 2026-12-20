package com.nexor.npcstudio.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

/** Lets the user choose any registered vanilla mob as the NPC's visual model and texture. */
public final class VanillaMobPickerScreen extends Screen {
    private record Entry(ResourceLocation id, EntityType<?> type) { }

    private final Screen parent;
    private final Consumer<String> onSelect;
    private final String current;
    private final List<Entry> mobs;
    private int page;

    private VanillaMobPickerScreen(Screen parent, String current, Consumer<String> onSelect) {
        super(Component.literal("NEXOR — ВАНИЛЬНЫЕ ОБЛИКИ"));
        this.parent = parent;
        this.current = current == null ? "" : current;
        this.onSelect = onSelect;
        this.mobs = scanVanillaMobs();
    }

    public static void open(Screen parent, String current, Consumer<String> onSelect) {
        Minecraft.getInstance().setScreen(new VanillaMobPickerScreen(parent, current, onSelect));
    }

    private static List<Entry> scanVanillaMobs() {
        List<Entry> entries = new ArrayList<>();
        for (ResourceLocation id : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            if (!"minecraft".equals(id.getNamespace())) continue;
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(id);
            if (type == null || type.getCategory() == MobCategory.MISC) continue;
            entries.add(new Entry(id, type));
        }
        entries.sort(Comparator.comparing(entry -> entry.type().getDescription().getString(),
                String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(entries);
    }

    @Override
    protected void init() {
        int left = (width - 620) / 2;
        int top = (height - 360) / 2;
        addRenderableWidget(Button.builder(Component.literal("Обычный NPC — сбросить облик"), button -> select(""))
                .bounds(left + 20, top + 34, 300, 22).build());
        addRenderableWidget(Button.builder(Component.literal("←"), button -> {
            page = Math.max(0, page - 1);
            rebuildWidgets();
        }).bounds(left + 500, top + 34, 42, 22).build());
        addRenderableWidget(Button.builder(Component.literal("→"), button -> {
            int pages = Math.max(1, (mobs.size() + 7) / 8);
            page = Math.min(pages - 1, page + 1);
            rebuildWidgets();
        }).bounds(left + 550, top + 34, 42, 22).build());

        int pages = Math.max(1, (mobs.size() + 7) / 8);
        page = Math.min(page, pages - 1);
        int start = page * 8;
        for (int i = start; i < Math.min(start + 8, mobs.size()); i++) {
            Entry entry = mobs.get(i);
            String suffix = entry.id().toString().equals(current) ? "  [ВЫБРАН]" : "";
            String label = entry.type().getDescription().getString() + "  —  " + entry.id() + suffix;
            addRenderableWidget(Button.builder(Component.literal(label), button -> select(entry.id().toString()))
                    .bounds(left + 20, top + 64 + (i - start) * 28, 580, 24).build());
        }
        addRenderableWidget(Button.builder(Component.literal("Назад"), button -> onClose())
                .bounds(left + 490, top + 324, 110, 22).build());
    }

    private void select(String id) {
        onSelect.accept(id);
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - 620) / 2;
        int top = (height - 360) / 2;
        int pages = Math.max(1, (mobs.size() + 7) / 8);
        graphics.drawCenteredString(font, title, width / 2, top + 12, 0xFFFFFF);
        graphics.drawString(font, "Найдено ванильных мобов: " + mobs.size()
                + "   Страница " + (page + 1) + "/" + pages, left + 20, top + 58, 0xB8D9FF);
        graphics.drawString(font, "Выбор меняет 3D-модель и стандартную текстуру, а не только картинку.",
                left + 20, top + 298, 0xA0D8A0);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
