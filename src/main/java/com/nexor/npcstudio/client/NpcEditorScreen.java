package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.role.CharacterRole;
import com.nexor.npcstudio.client.ModIntegrationScreen;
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

public class NpcEditorScreen extends Screen {
    private final StudioNpcEntity npc;
    private EditBox nameBox, roleBox, taskBox, dialogueBox, tradesBox;
    private EditBox scheduleBox, scenarioBox, textureBox;
    private Button roleTypeButton;
    private String libraryStatus = "Texture library not scanned";
    private List<ResourceLocation> entityTextures = List.of();
    private int textureIndex;
    private String vanillaAppearance;

    private NpcEditorScreen(StudioNpcEntity npc) {
        super(Component.literal("NEXOR NPC STUDIO — CHARACTER EDITOR"));
        this.npc = npc;
    }

    public static void open(StudioNpcEntity npc) { Minecraft.getInstance().setScreen(new NpcEditorScreen(npc)); }

    @Override
    protected void init() {
        int left = (width - 560) / 2;
        int top = (height - 390) / 2;
        nameBox = field(left, top, 34, npc.getDisplayNameText(), 48);
        roleBox = new EditBox(font, left + 130, top + 55, 250, 20, Component.literal("Тип персонажа"));
        roleBox.setMaxLength(32);
        roleBox.setValue(npc.getRole());
        addRenderableWidget(roleBox);
        roleTypeButton = Button.builder(roleTypeMessage(), b -> {
            roleBox.setValue(CharacterRole.nextKey(roleBox.getValue()));
            b.setMessage(roleTypeMessage());
        }).bounds(left + 390, top + 55, 140, 20).build();
        addRenderableWidget(roleTypeButton);
        taskBox = field(left, top, 86, npc.getTask(), 512);
        dialogueBox = field(left, top, 112, npc.getDialogue(), 1024);
        tradesBox = field(left, top, 138, npc.getTradesText(), 2048);
        scheduleBox = field(left, top, 164, npc.getSchedule(), 128);
        scenarioBox = field(left, top, 190, npc.getScenario(), 2048);
        textureBox = field(left, top, 216, npc.getTexturePath(), 256);
        vanillaAppearance = npc.getVanillaAppearance();

        addRenderableWidget(Button.builder(Component.literal("Сканировать"), b -> scanTextures())
                .bounds(left + 10, top + 246, 120, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Следующая"), b -> nextTexture())
                .bounds(left + 140, top + 246, 120, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Ванильный моб"), b ->
                        VanillaMobPickerScreen.open(this, vanillaAppearance, selected -> {
                            vanillaAppearance = selected;
                            libraryStatus = selected.isBlank()
                                    ? "Обычная модель NPC"
                                    : "Ванильный облик выбран: " + selected;
                        }))
                .bounds(left + 270, top + 246, 120, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Подключить моды"), b ->
                        ModIntegrationScreen.open(npc, this))
                .bounds(left + 400, top + 246, 130, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Сценарий"), b ->
                        SceneTimelineScreen.openFromEditor(npc, this))
                .bounds(left + 22, top + 278, 125, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Сохранить"), b -> saveNpc())
                .bounds(left + 165, top + 278, 115, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> onClose())
                .bounds(left + 298, top + 278, 105, 20).build());
    }

    private Component roleTypeMessage() {
        return Component.literal("Тип: " + CharacterRole.labelOf(roleBox == null ? npc.getRole() : roleBox.getValue()) + " →");
    }

    private EditBox field(int left, int top, int row, String value, int maxLength) {
        EditBox box = new EditBox(font, left + 130, top + row - 5, 400, 20, Component.empty());
        box.setMaxLength(maxLength);
        box.setValue(value == null ? "" : value);
        addRenderableWidget(box);
        return box;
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
                ? "Текстуры: " + entityTextures.size() + " (все установленные моды)"
                : "Текстуры подключённых модов: " + entityTextures.size();
        textureIndex = 0;
    }

    private void nextTexture() {
        if (entityTextures.isEmpty()) scanTextures();
        if (entityTextures.isEmpty()) {
            libraryStatus = "No entity textures found in loaded mods/resource packs";
            return;
        }
        ResourceLocation selected = entityTextures.get(textureIndex++ % entityTextures.size());
        textureBox.setValue(selected.toString());
        libraryStatus = "Selected: " + selected;
    }

    private void saveNpc() {
        NetworkHandler.CHANNEL.sendToServer(new SaveNpcDataPacket(
                npc.getId(), nameBox.getValue(), taskBox.getValue(), scheduleBox.getValue(),
                scenarioBox.getValue(), textureBox.getValue(), roleBox.getValue(),
                dialogueBox.getValue(), tradesBox.getValue(), vanillaAppearance));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int left = (width - 560) / 2;
        int top = (height - 390) / 2;
        g.drawCenteredString(font, title, width / 2, top + 10, 0xFFFFFF);
        g.drawString(font, "Name", left + 12, top + 40, 0xFFFFFF);
        g.drawString(font, "Role / Тип", left + 12, top + 66, 0xFFFFFF);
        if (roleTypeButton != null) roleTypeButton.setMessage(roleTypeMessage());
        g.drawString(font, "Task / behavior", left + 12, top + 92, 0xFFFFFF);
        g.drawString(font, "Dialogue", left + 12, top + 118, 0xFFFFFF);
        g.drawString(font, "Legacy text offers (optional)", left + 12, top + 144, 0xFFFFFF);
        g.drawString(font, "Schedule", left + 12, top + 170, 0xFFFFFF);
        g.drawString(font, "Scene notes", left + 12, top + 196, 0xFFFFFF);
        g.drawString(font, "Skin / texture ID", left + 12, top + 222, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
        g.drawString(font, libraryStatus, left + 12, top + 274, 0xB8D9FF);
        g.drawString(font, "Внешний вид: " + (vanillaAppearance == null || vanillaAppearance.isBlank()
                ? "модель NEXOR NPC" : vanillaAppearance), left + 12, top + 296, 0xA8D8FF);
        g.drawString(font, "Типы: обычный, жертва, злодей, герой, помощники, добрый/злой", left + 12, top + 318, 0xA0D8A0);
        g.drawString(font, "Также: под прикрытием, предатель, агент, детектив, свидетель и другие", left + 12, top + 332, 0xA0D8A0);
        g.drawString(font, "Роль не ограничивает сценарий, задачи или реплики персонажа.", left + 12, top + 346, 0xA0D8A0);
        g.drawString(font, "Ванильный облик меняет модель и стандартную текстуру моба.", left + 12, top + 360, 0xA0D8A0);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
