package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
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
    private EditBox nameBox, taskBox, scheduleBox, scenarioBox, textureBox;
    private String libraryStatus = "Texture library not scanned";
    private List<ResourceLocation> entityTextures = List.of();
    private int textureIndex;

    private NpcEditorScreen(StudioNpcEntity npc) {
        super(Component.literal("NEXOR NPC STUDIO"));
        this.npc = npc;
    }

    public static void open(StudioNpcEntity npc) {
        Minecraft.getInstance().setScreen(new NpcEditorScreen(npc));
    }

    @Override
    protected void init() {
        int left = (width - 390) / 2;
        int top = (height - 300) / 2;
        nameBox = field(left, top, 34, npc.getDisplayNameText(), 48);
        taskBox = field(left, top, 62, npc.getTask(), 512);
        scheduleBox = field(left, top, 90, npc.getSchedule(), 128);
        scenarioBox = field(left, top, 118, npc.getScenario(), 2048);
        textureBox = field(left, top, 146, npc.getTexturePath(), 256);

        addRenderableWidget(Button.builder(Component.literal("Scan mod textures"), b -> scanTextures())
                .bounds(left + 110, top + 174, 130, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Next entity texture"), b -> nextTexture())
                .bounds(left + 246, top + 174, 130, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Save NPC"), b -> saveNpc())
                .bounds(left + 110, top + 222, 126, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
                .bounds(left + 250, top + 222, 126, 20).build());
    }

    private EditBox field(int left, int top, int row, String value, int maxLength) {
        EditBox box = new EditBox(font, left + 110, top + row - 5, 266, 20, Component.empty());
        box.setMaxLength(maxLength);
        box.setValue(value == null ? "" : value);
        addRenderableWidget(box);
        return box;
    }

    private void scanTextures() {
        List<ResourceLocation> all = Minecraft.getInstance().getResourceManager()
                .listResources("textures", id -> id.getPath().endsWith(".png"))
                .keySet().stream().sorted(Comparator.comparing(ResourceLocation::toString)).toList();
        entityTextures = all.stream().filter(id -> id.getPath().startsWith("textures/entity/")).toList();
        libraryStatus = "Found " + all.size() + " PNG textures; " + entityTextures.size() + " entity textures";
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
                scenarioBox.getValue(), textureBox.getValue()));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int left = (width - 390) / 2;
        int top = (height - 300) / 2;
        g.drawCenteredString(font, title, width / 2, top + 10, 0xFFFFFF);
        g.drawString(font, "NPC name", left + 12, top + 40, 0xFFFFFF);
        g.drawString(font, "Task / behavior", left + 12, top + 68, 0xFFFFFF);
        g.drawString(font, "Schedule", left + 12, top + 96, 0xFFFFFF);
        g.drawString(font, "Scenario notes", left + 12, top + 124, 0xFFFFFF);
        g.drawString(font, "Texture resource", left + 12, top + 152, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
        g.drawString(font, libraryStatus, left + 12, top + 202, 0xB8D9FF);
        g.drawString(font, "Texture IDs use namespace:textures/...png", left + 12, top + 213, 0xA0A0A0);
        g.drawString(font, "Examples: ходи; открывай двери; убивай зомби",
                left + 12, top + 266, 0xA0D8A0);
        g.drawString(font, "Attack mode targets hostile Minecraft mobs only.",
                left + 12, top + 279, 0xA0A0A0);
        g.drawString(font, "Schedule example: 06:00=гуляй; 12:00=стой; 18:00=следуй",
                left + 12, top + 292, 0xA0D8A0);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
