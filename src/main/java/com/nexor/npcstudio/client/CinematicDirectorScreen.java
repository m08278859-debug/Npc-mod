package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.network.NetworkHandler;
import com.nexor.npcstudio.network.StageCuePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** A compact offline director panel for actor blocking and non-violent performance cues. */
public class CinematicDirectorScreen extends Screen {
    private final StudioNpcEntity npc;

    private CinematicDirectorScreen(StudioNpcEntity npc) {
        super(Component.literal("NEXOR — CINEMATIC DIRECTOR"));
        this.npc = npc;
    }

    public static void open(StudioNpcEntity npc) {
        Minecraft.getInstance().setScreen(new CinematicDirectorScreen(npc));
    }

    @Override
    protected void init() {
        int left = (width - 440) / 2;
        int top = (height - 450) / 2;
        int col1 = left + 24;
        int col2 = left + 226;
        int w = 190;
        int y = top + 64;

        addCue(col1, y, w, "Neutral pose", "pose_idle");
        addCue(col2, y, w, "Talking", "pose_talk");
        addCue(col1, y + 28, w, "Point / indicate", "pose_point");
        addCue(col2, y + 28, w, "Surprised", "pose_surprised");
        addCue(col1, y + 56, w, "Wave hello", "pose_wave");
        addCue(col2, y + 56, w, "Thinking", "pose_think");
        addCue(col1, y + 96, w, "HOLD — freeze actor", "hold");
        addCue(col2, y + 96, w, "Release actor", "release");
        addCue(col1, y + 124, w, "Face the camera", "face_director");
        addCue(col2, y + 124, w, "Walk to director", "walk_to_director");
        addCue(col1, y + 164, w, "CLAP — take cue", "clap");
        addCue(col2, y + 164, w, "Mark actor position", "marker");
        addCue(col1, y + 192, w, "Cinematic aim", "film_aim");
        addCue(col2, y + 192, w, "Film shot — real damage", "film_shot");
        addCue(col1, y + 220, w, "Board nearby mod car", "vehicle_board");
        addCue(col2, y + 220, w, "Drive to crosshair point", "vehicle_drive_to_look");
        addCue(col1, y + 248, w, "Stop car", "vehicle_stop");
        addCue(col2, y + 248, w, "Exit vehicle", "vehicle_exit");

        addCue(col1, y + 284, w, "GROUP: Hold all actors", "group_hold");
        addCue(col2, y + 284, w, "GROUP: Release all", "group_release");
        addCue(col1, y + 312, w, "GROUP: Face director", "group_face");
        addCue(col2, y + 312, w, "GROUP: Gather here", "group_gather");

        addRenderableWidget(Button.builder(Component.literal("Сценарий"), b -> SceneTimelineScreen.open(npc))
                .bounds(left + 24, top + 424, 120, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Подключённые моды"), b ->
                        ModIntegrationScreen.open(npc, this))
                .bounds(left + 155, top + 424, 175, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> onClose())
                .bounds(left + 342, top + 424, 100, 20).build());
    }

    private void addCue(int x, int y, int width, String label, String action) {
        addRenderableWidget(Button.builder(Component.literal(label), b ->
                        NetworkHandler.CHANNEL.sendToServer(new StageCuePacket(npc.getId(), action)))
                .bounds(x, y, width, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - 440) / 2;
        int top = (height - 450) / 2;
        graphics.drawCenteredString(font, "NEXOR CINEMATIC DIRECTOR", width / 2, top + 16, 0xFFFFFF);
        graphics.drawCenteredString(font, "Actor: " + npc.getDisplayNameText(), width / 2, top + 34, 0xA8D8FF);
        graphics.drawString(font, "Performance", left + 24, top + 52, 0xA0D8A0);
        graphics.drawString(font, "Blocking, effects & transport", left + 24, top + 180, 0xA0D8A0);
        graphics.drawString(font, "Group commands affect studio actors within 24 blocks.", left + 24, top + 408, 0xAAAAAA);
        graphics.drawString(font, "Подключено модов: " + npc.getConnectedModIds().size(), left + 24, top + 392, 0xA8D8FF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
