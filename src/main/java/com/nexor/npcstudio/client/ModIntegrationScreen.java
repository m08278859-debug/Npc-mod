package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.network.ConnectNpcModPacket;
import com.nexor.npcstudio.network.NetworkHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Browser for every mod already loaded by this Forge instance. */
public class ModIntegrationScreen extends Screen {
    private enum Filter {
        ALL("Все моды"),
        TEXTURES("Текстуры"),
        VEHICLES("Транспорт"),
        ENTITIES("Сущности"),
        ITEMS("Предметы");

        private final String label;
        Filter(String label) { this.label = label; }
        Filter next() { return values()[(ordinal() + 1) % values().length]; }
    }

    private record ModEntry(String namespace, String name, int entityTextures,
                            int entities, int vehicles, int items) { }

    private final StudioNpcEntity npc;
    private final Screen parent;
    private final List<ModEntry> allMods;
    private Filter filter = Filter.ALL;
    private int page;
    private String selectedNamespace = "";
    private String status = "Список включает все моды, загруженные в текущий Minecraft.";

    private ModIntegrationScreen(StudioNpcEntity npc, Screen parent) {
        super(Component.literal("NEXOR — ПОДКЛЮЧЕНИЕ МОДОВ"));
        this.npc = npc;
        this.parent = parent;
        this.allMods = scanInstalledMods();
        npc.getConnectedModIds().stream().findFirst().ifPresent(id -> selectedNamespace = id);
    }

    public static void open(StudioNpcEntity npc, Screen parent) {
        Minecraft.getInstance().setScreen(new ModIntegrationScreen(npc, parent));
    }

    private static List<ModEntry> scanInstalledMods() {
        Map<String, Integer> entityTextures = new HashMap<>();
        Minecraft.getInstance().getResourceManager()
                .listResources("textures", id -> id.getPath().startsWith("textures/entity/")
                        && id.getPath().endsWith(".png"))
                .keySet().forEach(id -> entityTextures.merge(id.getNamespace(), 1, Integer::sum));

        Map<String, Integer> entities = new HashMap<>();
        Map<String, Integer> vehicles = new HashMap<>();
        for (ResourceLocation id : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            entities.merge(id.getNamespace(), 1, Integer::sum);
            String path = id.getPath().toLowerCase(java.util.Locale.ROOT);
            if (isVehiclePath(path)) vehicles.merge(id.getNamespace(), 1, Integer::sum);
        }

        Map<String, Integer> items = new HashMap<>();
        for (ResourceLocation id : BuiltInRegistries.ITEM.keySet()) {
            items.merge(id.getNamespace(), 1, Integer::sum);
        }

        List<ModEntry> entries = new ArrayList<>();
        ModList.get().getMods().forEach(info -> {
            String namespace = info.getNamespace();
            if (namespace == null || namespace.equals("minecraft") || namespace.equals("forge")) return;
            entries.add(new ModEntry(namespace, info.getDisplayName(),
                    entityTextures.getOrDefault(namespace, 0),
                    entities.getOrDefault(namespace, 0),
                    vehicles.getOrDefault(namespace, 0),
                    items.getOrDefault(namespace, 0)));
        });
        entries.sort(Comparator.comparing(ModEntry::name, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(entries);
    }

    private static boolean isVehiclePath(String path) {
        return path.contains("car") || path.contains("vehicle") || path.contains("jeep")
                || path.contains("truck") || path.contains("bus") || path.contains("bike")
                || path.contains("motor") || path.contains("van") || path.contains("plane")
                || path.contains("aircraft") || path.contains("tractor") || path.contains("racing")
                || path.contains("sedan") || path.contains("suv");
    }

    private List<ModEntry> filteredMods() {
        return allMods.stream().filter(entry -> switch (filter) {
            case ALL -> true;
            case TEXTURES -> entry.entityTextures() > 0;
            case VEHICLES -> entry.vehicles() > 0;
            case ENTITIES -> entry.entities() > 0;
            case ITEMS -> entry.items() > 0;
        }).toList();
    }

    @Override
    protected void init() {
        int left = (width - 620) / 2;
        int top = (height - 380) / 2;
        addRenderableWidget(Button.builder(Component.literal("Категория: " + filter.label), button -> {
            filter = filter.next();
            page = 0;
            button.setMessage(Component.literal("Категория: " + filter.label));
            rebuildWidgets();
        }).bounds(left + 20, top + 34, 190, 20).build());

        addRenderableWidget(Button.builder(Component.literal("←"), button -> {
            page = Math.max(0, page - 1);
            rebuildWidgets();
        }).bounds(left + 500, top + 34, 42, 20).build());
        addRenderableWidget(Button.builder(Component.literal("→"), button -> {
            int pages = Math.max(1, (filteredMods().size() + 5) / 6);
            page = Math.min(pages - 1, page + 1);
            rebuildWidgets();
        }).bounds(left + 550, top + 34, 42, 20).build());

        List<ModEntry> visible = filteredMods();
        int pages = Math.max(1, (visible.size() + 5) / 6);
        page = Math.min(page, pages - 1);
        int start = page * 6;
        for (int i = start; i < Math.min(start + 6, visible.size()); i++) {
            ModEntry entry = visible.get(i);
            boolean connected = npc.isModConnected(entry.namespace());
            String marker = connected ? "  [ПОДКЛЮЧЁН]" : "";
            String label = entry.name() + " (" + entry.namespace() + ")"
                    + "  Т:" + entry.entityTextures()
                    + "  С:" + entry.entities()
                    + "  А:" + entry.vehicles()
                    + "  П:" + entry.items() + marker;
            addRenderableWidget(Button.builder(Component.literal(label), button -> {
                selectedNamespace = entry.namespace();
                status = "Выбран мод: " + entry.name();
                rebuildWidgets();
            }).bounds(left + 20, top + 62 + (i - start) * 25, 580, 22).build());
        }

        ModEntry selected = visible.stream().filter(entry -> entry.namespace().equals(selectedNamespace))
                .findFirst().orElse(null);
        String selectedName = selected == null ? selectedNamespace : selected.name();
        addRenderableWidget(Button.builder(Component.literal(
                        npc.isModConnected(selectedNamespace) ? "Отключить выбранный мод" : "Подключить выбранный мод"),
                button -> {
                    if (selectedNamespace.isBlank() || selected == null) return;
                    NetworkHandler.CHANNEL.sendToServer(new ConnectNpcModPacket(
                            npc.getId(), selectedNamespace, !npc.isModConnected(selectedNamespace)));
                    status = "Запрос отправлен: " + selectedName;
                }).bounds(left + 20, top + 228, 250, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Назад"), button -> onClose())
                .bounds(left + 490, top + 328, 110, 22).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - 620) / 2;
        int top = (height - 380) / 2;
        graphics.drawCenteredString(font, title, width / 2, top + 12, 0xFFFFFF);
        List<ModEntry> visible = filteredMods();
        int pages = Math.max(1, (visible.size() + 5) / 6);
        graphics.drawString(font, "Загружено модов: " + allMods.size()
                + "   Найдено в категории: " + visible.size()
                + "   Страница " + (page + 1) + "/" + pages, left + 20, top + 58, 0xB8D9FF);
        graphics.drawString(font, selectedNamespace.isBlank()
                ? "Выбери мод из списка." : "Выбран: " + selectedNamespace,
                left + 20, top + 208, 0xA0D8A0);
        graphics.drawString(font, "Т — текстуры, С — сущности, А — транспорт, П — предметы.",
                left + 20, top + 258, 0xAAAAAA);
        graphics.drawString(font, status, left + 20, top + 280, 0xE0E0E0);
        graphics.drawString(font, "Подключение сохраняется отдельно для этого NPC.", left + 20, top + 300, 0xAAAAAA);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }
}
