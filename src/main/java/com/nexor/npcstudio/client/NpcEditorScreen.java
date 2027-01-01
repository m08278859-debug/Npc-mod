package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.role.CharacterRole;
import com.nexor.npcstudio.network.NetworkHandler;
import com.nexor.npcstudio.network.SaveNpcDataPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.Comparator;
import java.util.List;

/** Compact, tabbed actor editor. All existing fields stay available without an oversized window. */
public class NpcEditorScreen extends Screen {
    private enum Tab {
        BASIC("Основное"), APPEARANCE("Внешность"), SCENE("Сцена");
        private final String label;
        Tab(String label) { this.label = label; }
    }

    private static final int PANEL_WIDTH = 520;
    private static final int PANEL_HEIGHT = 330;
    private static final String STEVE_SKIN = "minecraft:textures/entity/player/wide/steve.png";

    private final StudioNpcEntity npc;
    private Tab tab = Tab.BASIC;
    private EditBox nameBox;
    private EditBox roleBox;
    private EditBox taskBox;
    private EditBox dialogueBox;
    private String tradesValue = "";
    private Button tradeEditorButton;
    private EditBox scheduleBox;
    private EditBox scenarioBox;
    private EditBox textureBox;
    private Button roleTypeButton;
    private Button basicTabButton;
    private Button appearanceTabButton;
    private Button sceneTabButton;
    private Button scanButton;
    private Button nextTextureButton;
    private Button modelLibraryButton;
    private Button steveButton;
    private Button vanillaButton;
    private Button modsButton;
    private Button timelineButton;
    private String libraryStatus = "Каталог пока не сканировался";
    private List<ResourceLocation> entityTextures = List.of();
    private int textureIndex;
    private String vanillaAppearance;

    private NpcEditorScreen(StudioNpcEntity npc) {
        super(Component.literal("NEXOR NPC STUDIO — РЕДАКТОР ПЕРСОНАЖА"));
        this.npc = npc;
        this.tradesValue = npc.getTradesText();
        this.vanillaAppearance = npc.getVanillaAppearance();
    }

    public static void open(StudioNpcEntity npc) {
        Minecraft.getInstance().setScreen(new NpcEditorScreen(npc));
    }

    @Override
    protected void init() {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;

        nameBox = field(left + 112, top + 67, 392, npc.getDisplayNameText(), 48);
        roleBox = field(left + 112, top + 99, 245, npc.getRole(), 32);
        taskBox = field(left + 112, top + 131, 392, npc.getTask(), 512);
        dialogueBox = field(left + 112, top + 163, 392, npc.getDialogue(), 1024);
        tradeEditorButton = Button.builder(Component.literal("Открыть визуальную настройку сделок (до 30)"), button ->
                        NpcTradeEditorScreen.open(npc, this, tradesValue, value -> tradesValue = value))
                .bounds(left + 112, top + 195, 392, 20).build();
        addRenderableWidget(tradeEditorButton);
        scheduleBox = field(left + 112, top + 83, 392, npc.getSchedule(), 128);
        scenarioBox = field(left + 112, top + 115, 392, npc.getScenario(), 2048);
        textureBox = field(left + 112, top + 72, 392, npc.getTexturePath(), 256);

        basicTabButton = tabButton(left + 12, top + 34, Tab.BASIC);
        appearanceTabButton = tabButton(left + 174, top + 34, Tab.APPEARANCE);
        sceneTabButton = tabButton(left + 336, top + 34, Tab.SCENE);

        roleTypeButton = Button.builder(roleTypeMessage(), button -> {
            roleBox.setValue(CharacterRole.nextKey(roleBox.getValue()));
            button.setMessage(roleTypeMessage());
        }).bounds(left + 365, top + 99, 139, 20).build();
        addRenderableWidget(roleTypeButton);

        scanButton = Button.builder(Component.literal("Найти текстуры"), button -> scanTextures())
                .bounds(left + 12, top + 105, 150, 22).build();
        addRenderableWidget(scanButton);
        nextTextureButton = Button.builder(Component.literal("Следующая"), button -> nextTexture())
                .bounds(left + 170, top + 105, 110, 22).build();
        addRenderableWidget(nextTextureButton);
        modelLibraryButton = Button.builder(Component.literal("Предметы и 3D-модели"), button ->
                        ModelTextureLibraryScreen.open(this))
                .bounds(left + 12, top + 141, 238, 24).build();
        addRenderableWidget(modelLibraryButton);
        steveButton = Button.builder(Component.literal("Скин Стива"), button -> {
            vanillaAppearance = "";
            textureBox.setValue(STEVE_SKIN);
            libraryStatus = "Стандартный Стив выбран";
        }).bounds(left + 260, top + 141, 110, 24).build();
        addRenderableWidget(steveButton);
        vanillaButton = Button.builder(Component.literal("Модель моба"), button ->
                        VanillaMobPickerScreen.open(this, vanillaAppearance, selected -> {
                            vanillaAppearance = selected;
                            libraryStatus = selected.isBlank()
                                    ? "Модель игрока — Стив"
                                    : "Выбран облик: " + selected;
                        }))
                .bounds(left + 380, top + 141, 124, 24).build();
        addRenderableWidget(vanillaButton);
        modsButton = Button.builder(Component.literal("Подключить моды"), button ->
                        ModIntegrationScreen.open(npc, this))
                .bounds(left + 12, top + 177, 180, 24).build();
        addRenderableWidget(modsButton);

        timelineButton = Button.builder(Component.literal("Открыть редактор сценария"), button ->
                        SceneTimelineScreen.openFromEditor(npc, this))
                .bounds(left + 12, top + 159, 230, 24).build();
        addRenderableWidget(timelineButton);

        addRenderableWidget(Button.builder(Component.literal("Сохранить"), button -> saveNpc())
                .bounds(left + 286, top + 282, 105, 24).build());
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), button -> onClose())
                .bounds(left + 402, top + 282, 105, 24).build());

        updateTabVisibility();
    }

    private Button tabButton(int x, int y, Tab value) {
        Button button = Button.builder(Component.literal(value.label), ignored -> {
            tab = value;
            updateTabVisibility();
        }).bounds(x, y, 150, 22).build();
        addRenderableWidget(button);
        return button;
    }

    private EditBox field(int x, int y, int fieldWidth, String value, int maxLength) {
        EditBox box = new EditBox(font, x, y, fieldWidth, 20, Component.empty());
        box.setMaxLength(maxLength);
        box.setValue(value == null ? "" : value);
        addRenderableWidget(box);
        return box;
    }

    private void updateTabVisibility() {
        if (basicTabButton == null) return;
        basicTabButton.setMessage(Component.literal(tab == Tab.BASIC ? "● Основное" : "Основное"));
        appearanceTabButton.setMessage(Component.literal(tab == Tab.APPEARANCE ? "● Внешность" : "Внешность"));
        sceneTabButton.setMessage(Component.literal(tab == Tab.SCENE ? "● Сцена" : "Сцена"));

        setVisible(nameBox, tab == Tab.BASIC);
        setVisible(roleBox, tab == Tab.BASIC);
        setVisible(taskBox, tab == Tab.BASIC);
        setVisible(dialogueBox, tab == Tab.BASIC);
        setVisible(tradeEditorButton, tab == Tab.BASIC);
        setVisible(roleTypeButton, tab == Tab.BASIC);

        setVisible(textureBox, tab == Tab.APPEARANCE);
        setVisible(scanButton, tab == Tab.APPEARANCE);
        setVisible(nextTextureButton, tab == Tab.APPEARANCE);
        setVisible(modelLibraryButton, tab == Tab.APPEARANCE);
        setVisible(steveButton, tab == Tab.APPEARANCE);
        setVisible(vanillaButton, tab == Tab.APPEARANCE);
        setVisible(modsButton, tab == Tab.APPEARANCE);

        setVisible(scheduleBox, tab == Tab.SCENE);
        setVisible(scenarioBox, tab == Tab.SCENE);
        setVisible(timelineButton, tab == Tab.SCENE);
    }

    private static void setVisible(net.minecraft.client.gui.components.AbstractWidget widget, boolean visible) {
        widget.visible = visible;
        widget.active = visible;
    }

    private Component roleTypeMessage() {
        return Component.literal("Тип: " + CharacterRole.labelOf(roleBox == null ? npc.getRole() : roleBox.getValue()) + " →");
    }

    private void scanTextures() {
        List<ResourceLocation> all = Minecraft.getInstance().getResourceManager()
                .listResources("textures", id -> id.getPath().endsWith(".png"))
                .keySet().stream().sorted(Comparator.comparing(ResourceLocation::toString)).toList();
        java.util.Set<String> connectedMods = npc.getConnectedModIds();
        entityTextures = all.stream()
                .filter(id -> id.getPath().startsWith("textures/entity/"))
                .filter(id -> connectedMods.isEmpty() || connectedMods.contains(id.getNamespace()))
                .toList();
        libraryStatus = connectedMods.isEmpty()
                ? "Текстуры сущностей: " + entityTextures.size() + " (все моды)"
                : "Текстуры подключённых модов: " + entityTextures.size();
        textureIndex = 0;
    }

    private void nextTexture() {
        if (entityTextures.isEmpty()) scanTextures();
        if (entityTextures.isEmpty()) {
            libraryStatus = "Текстуры сущностей не найдены";
            return;
        }
        ResourceLocation selected = entityTextures.get(textureIndex++ % entityTextures.size());
        textureBox.setValue(selected.toString());
        libraryStatus = "Выбрана текстура: " + selected;
    }

    private void saveNpc() {
        NetworkHandler.CHANNEL.sendToServer(new SaveNpcDataPacket(
                npc.getId(), nameBox.getValue(), taskBox.getValue(), scheduleBox.getValue(),
                scenarioBox.getValue(), textureBox.getValue(), roleBox.getValue(),
                dialogueBox.getValue(), tradesValue, vanillaAppearance));
        onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xE8101722);
        graphics.fill(left, top, left + PANEL_WIDTH, top + 2, 0xFF56A9E8);
        graphics.drawCenteredString(font, title, width / 2, top + 10, 0xFFFFFF);

        if (tab == Tab.BASIC) {
            graphics.drawString(font, "Имя", left + 14, top + 72, 0xFFFFFF);
            graphics.drawString(font, "Роль", left + 14, top + 104, 0xFFFFFF);
            graphics.drawString(font, "Поведение / задача", left + 14, top + 136, 0xFFFFFF);
            graphics.drawString(font, "Диалоги", left + 14, top + 168, 0xFFFFFF);
            graphics.drawString(font, "Торговля — предметы и количество выбираются мышкой.", left + 14, top + 200, 0xFFFFFF);
            graphics.drawString(font, "Коды предметов и команды вводить не нужно.",
                    left + 14, top + 238, 0xAFCBE5);
        } else if (tab == Tab.APPEARANCE) {
            graphics.drawString(font, "Скин / текстура", left + 14, top + 77, 0xFFFFFF);
            graphics.drawString(font, "Внешний вид: " + (vanillaAppearance == null || vanillaAppearance.isBlank()
                    ? "игрок — Стив" : vanillaAppearance), left + 14, top + 216, 0xA8D8FF);
            graphics.drawString(font, libraryStatus, left + 14, top + 253, 0xB8D9FF);
            graphics.drawString(font, "Предметы открывают отдельный каталог игровых 3D-моделей.",
                    left + 14, top + 274, 0xAFCBE5);
        } else {
            graphics.drawString(font, "Расписание", left + 14, top + 88, 0xFFFFFF);
            graphics.drawString(font, "Заметки сцены", left + 14, top + 120, 0xFFFFFF);
            graphics.drawString(font, "В редакторе сценария доступны таймлайн, реплики и действия по имени NPC.",
                    left + 14, top + 208, 0xAFCBE5);
        }

        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
