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
    private EditBox nameBox, roleBox, taskBox, dialogueBox, tradesBox;
    private EditBox scheduleBox, scenarioBox, textureBox;
    private String libraryStatus = "Texture library not scanned";
    private List<ResourceLocation> entityTextures = List.of();
    private int textureIndex;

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
        roleBox = field(left, top, 60, npc.getRole(), 32);
        taskBox = field(left, top, 86, npc.getTask(), 512);
        dialogueBox = field(left, top, 112, npc.getDialogue(), 1024);
        tradesBox = field(left, top, 138, npc.getTradesText(), 2048);
        scheduleBox = field(left, top, 164, npc.getSchedule(), 128);
        scenarioBox = field(left, top, 190, npc.getScenario(), 2048);
        textureBox = field(left, top, 216, npc.getTexturePath(), 256);

        addRenderableWidget(Button.builder(Component.literal("Scan mod textures"), b -> scanTextures())
                .bounds(left + 130, top + 246, 145, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Next entity texture"), b -> nextTexture())
                .bounds(left + 282, top + 246, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Save character"), b -> saveNpc())
                .bounds(left + 160, top + 278, 115, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), b -> onClose())
                .bounds(left + 282, top + 278, 115, 20).build());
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
                scenarioBox.getValue(), textureBox.getValue(), roleBox.getValue(),
                dialogueBox.getValue(), tradesBox.getValue()));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        int left = (width - 560) / 2;
        int top = (height - 390) / 2;
        g.drawCenteredString(font, title, width / 2, top + 10, 0xFFFFFF);
        g.drawString(font, "Name", left + 12, top + 40, 0xFFFFFF);
        g.drawString(font, "Role", left + 12, top + 66, 0xFFFFFF);
        g.drawString(font, "Task / behavior", left + 12, top + 92, 0xFFFFFF);
        g.drawString(font, "Dialogue", left + 12, top + 118, 0xFFFFFF);
        g.drawString(font, "Legacy text offers (optional)", left + 12, top + 144, 0xFFFFFF);
        g.drawString(font, "Schedule", left + 12, top + 170, 0xFFFFFF);
        g.drawString(font, "Scene notes", left + 12, top + 196, 0xFFFFFF);
        g.drawString(font, "Skin / texture ID", left + 12, top + 222, 0xFFFFFF);
        super.render(g, mouseX, mouseY, partialTick);
        g.drawString(font, libraryStatus, left + 12, top + 274, 0xB8D9FF);
        g.drawString(font, "Roles: actor, extra, merchant, questgiver, companion", left + 12, top + 310, 0xA0D8A0);
        g.drawString(font, "Dialogue: separate lines with |", left + 12, top + 324, 0xA0D8A0);
        g.drawString(font, "SHIFT + right-click NPC with editor: visual trade slots", left + 12, top + 338, 0xA0D8A0);
        g.drawString(font, "Three rows: item to pay + optional second item + item to receive.", left + 12, top + 352, 0xA0A0A0);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
