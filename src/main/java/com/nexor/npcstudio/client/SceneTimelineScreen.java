package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.network.NetworkHandler;
import com.nexor.npcstudio.network.SceneTimelinePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Simple text-based timeline editor for synchronized actor scenes. */
public class SceneTimelineScreen extends Screen {
    private final StudioNpcEntity npc;
    private EditBox scriptBox;
    private String status = "20 ticks = 1 second";

    private SceneTimelineScreen(StudioNpcEntity npc) {
        super(Component.literal("NEXOR — SCENE TIMELINE"));
        this.npc = npc;
    }

    public static void open(StudioNpcEntity npc) {
        Minecraft.getInstance().setScreen(new SceneTimelineScreen(npc));
    }

    @Override
    protected void init() {
        int left = (width - 520) / 2;
        int top = (height - 230) / 2;

        scriptBox = new EditBox(font, left + 20, top + 70, 480, 20, Component.literal("Timeline"));
        scriptBox.setMaxLength(512);
        scriptBox.setValue(npc.getSceneTimeline().isBlank()
                ? "0:pose_talk;40:pose_point;80:pose_wave;120:pose_idle"
                : npc.getSceneTimeline());
        addRenderableWidget(scriptBox);

        addRenderableWidget(Button.builder(Component.literal("Save for group"), b -> send("save"))
                .bounds(left + 20, top + 108, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Play group"), b -> send("play"))
                .bounds(left + 185, top + 108, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Stop group"), b -> send("stop"))
                .bounds(left + 350, top + 108, 150, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Sample: greeting"), b ->
                        scriptBox.setValue("0:pose_idle;20:pose_wave;60:pose_talk;100:pose_idle"))
                .bounds(left + 20, top + 142, 235, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Sample: reaction"), b ->
                        scriptBox.setValue("0:pose_think;40:pose_surprised;80:pose_point;120:pose_idle"))
                .bounds(left + 265, top + 142, 235, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Back"), b -> onClose())
                .bounds(left + 200, top + 184, 120, 20).build());
    }

    private void send(String command) {
        NetworkHandler.CHANNEL.sendToServer(new SceneTimelinePacket(
                npc.getId(), command, scriptBox.getValue()));
        status = switch (command) {
            case "save" -> "Save command sent to nearby actors";
            case "play" -> "Play command sent to nearby actors";
            case "stop" -> "Stop command sent to nearby actors";
            default -> "";
        };
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - 520) / 2;
        int top = (height - 230) / 2;
        graphics.drawCenteredString(font, "SCENE TIMELINE — " + npc.getDisplayNameText(),
                width / 2, top + 18, 0xFFFFFF);
        graphics.drawString(font, "Format: tick:cue;tick:cue  |  maximum 24 events, 12,000 ticks",
                left + 20, top + 48, 0xB8D9FF);
        graphics.drawString(font, "Cues: pose_idle, pose_talk, pose_point, pose_surprised, pose_wave, pose_think",
                left + 20, top + 96, 0xA0D8A0);
        graphics.drawString(font, "Also: hold, release, clap, marker  |  " + status,
                left + 20, top + 170, 0xAAAAAA);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        CinematicDirectorScreen.open(npc);
    }
}
