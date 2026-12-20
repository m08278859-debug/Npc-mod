package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.network.NetworkHandler;
import com.nexor.npcstudio.network.StageCuePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Compact production panel for actor direction, takes and set management. */
public class CinematicDirectorScreen extends Screen {
    private static final int PANEL_WIDTH = 560;
    private static final int PANEL_HEIGHT = 340;

    private final StudioNpcEntity npc;
    private final int tab;

    private CinematicDirectorScreen(StudioNpcEntity npc, int tab) {
        super(Component.literal("NEXOR — CINEMATIC DIRECTOR"));
        this.npc = npc;
        this.tab = tab;
    }

    public static void open(StudioNpcEntity npc) {
        Minecraft.getInstance().setScreen(new CinematicDirectorScreen(npc, 0));
    }

    private void openTab(int nextTab) {
        Minecraft.getInstance().setScreen(new CinematicDirectorScreen(npc, nextTab));
    }

    @Override
    protected void init() {
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;

        addRenderableWidget(Button.builder(Component.literal("Актёр / позы"), b -> openTab(0))
                .bounds(left + 16, top + 42, 168, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Съёмка / дубли"), b -> openTab(1))
                .bounds(left + 194, top + 42, 168, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Группа / транспорт"), b -> openTab(2))
                .bounds(left + 372, top + 42, 172, 22).build());

        if (tab == 0) {
            addCueGrid(left, top, new String[][]{
                    {"Нейтрально", "pose_idle"}, {"Говорит", "pose_talk"}, {"Указывает", "pose_point"},
                    {"Удивлён", "pose_surprised"}, {"Приветствует", "pose_wave"}, {"Думает", "pose_think"},
                    {"Сердится", "pose_angry"}, {"Грустит", "pose_sad"}, {"Смеётся", "pose_laugh"},
                    {"Кивает", "pose_nod"}, {"Пожимает плечами", "pose_shrug"}, {"Руки вверх", "pose_hands_up"},
                    {"HOLD — замереть", "hold"}, {"Release — отпустить", "release"}, {"Смотрит на режиссёра", "face_director"},
                    {"Подойти к режиссёру", "walk_to_director"}, {"Сохранить метку", "mark_position"}, {"Вернуться на метку", "return_to_mark"}
            });
            addRenderableWidget(Button.builder(Component.literal("Визуальная метка"), b ->
                            NetworkHandler.CHANNEL.sendToServer(new StageCuePacket(npc.getId(), "marker")))
                    .bounds(left + 196, top + 246, 168, 20).build());
        } else if (tab == 1) {
            addCue(left + 16, top + 88, 258, "НАЧАТЬ ДУБЛЬ — хлопушка", "take_start");
            addCue(left + 286, top + 88, 258, "ЗАВЕРШИТЬ ДУБЛЬ", "take_end");

            addRenderableWidget(Button.builder(Component.literal("Камера: следить за актёром"), b -> {
                Minecraft mc = Minecraft.getInstance();
                mc.setCameraEntity(npc);
                mc.setScreen(null);
            }).bounds(left + 16, top + 124, 258, 22).build());
            addRenderableWidget(Button.builder(Component.literal("Вернуться к камере игрока"), b -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) mc.setCameraEntity(mc.player);
                mc.setScreen(null);
            }).bounds(left + 286, top + 124, 258, 22).build());

            addRenderableWidget(Button.builder(Component.literal("Скрыть / показать HUD (F7)"), b -> {
                Minecraft mc = Minecraft.getInstance();
                mc.options.hideGui = !mc.options.hideGui;
                mc.setScreen(null);
            }).bounds(left + 16, top + 160, 258, 22).build());

            addRenderableWidget(Button.builder(Component.literal("Вернуться к игроку (F6)"), b -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.player != null) mc.setCameraEntity(mc.player);
                mc.setScreen(null);
            }).bounds(left + 286, top + 160, 258, 22).build());

            addRenderableWidget(Button.builder(Component.literal("СВОБОДНАЯ КАМЕРА — движение, ракурсы и 5 точек кадра"), b ->
                            Minecraft.getInstance().setScreen(new FreeCameraScreen(npc, this)))
                    .bounds(left + 16, top + 196, 528, 22).build());
        } else {
            addCueGrid(left, top, new String[][]{
                    {"Группа: замереть", "group_hold"}, {"Группа: отпустить", "group_release"},
                    {"Группа: к режиссёру", "group_face"}, {"Группа: собраться", "group_gather"},
                    {"Группа: спокойно", "group_pose_idle"}, {"Группа: говорит", "group_pose_talk"},
                    {"Группа: приветствует", "group_pose_wave"}, {"Группа: удивлена", "group_pose_surprised"},
                    {"Сохранить метки группы", "group_mark_position"}, {"Вернуть группу на метки", "group_return_to_mark"},
                    {"Посадить в транспорт", "vehicle_board"}, {"Доехать до прицела", "vehicle_drive_to_look"},
                    {"Остановить транспорт", "vehicle_stop"}, {"Высадить актёра", "vehicle_exit"}
            });
        }

        addRenderableWidget(Button.builder(Component.literal("Сценарий"), b -> SceneTimelineScreen.open(npc))
                .bounds(left + 16, top + 306, 150, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Подключённые моды"), b ->
                        ModIntegrationScreen.open(npc, this))
                .bounds(left + 176, top + 306, 205, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Закрыть"), b -> onClose())
                .bounds(left + 391, top + 306, 153, 22).build());
    }

    private void addCueGrid(int left, int top, String[][] cues) {
        int width = 168;
        int[] columns = {left + 16, left + 196, left + 376};
        int startY = top + 76;
        for (int i = 0; i < cues.length; i++) {
            int column = i % 3;
            int row = i / 3;
            addCue(columns[column], startY + row * 25, width, cues[i][0], cues[i][1]);
        }
    }

    private void addCue(int x, int y, int width, String label, String action) {
        addRenderableWidget(Button.builder(Component.literal(label), b ->
                        NetworkHandler.CHANNEL.sendToServer(new StageCuePacket(npc.getId(), action)))
                .bounds(x, y, width, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - PANEL_WIDTH) / 2;
        int top = (height - PANEL_HEIGHT) / 2;
        graphics.drawCenteredString(font, "NEXOR STUDIO — РЕЖИССЁРСКИЙ ПУЛЬТ",
                width / 2, top + 10, 0xFFFFFF);
        graphics.drawCenteredString(font, "Актёр: " + npc.getDisplayNameText()
                        + "  ·  подключено модов: " + npc.getConnectedModIds().size(),
                width / 2, top + 26, 0xA8D8FF);
        String heading = switch (tab) {
            case 0 -> "Позы, актёрская игра и сценические метки";
            case 1 -> "Дубли, наблюдение за актёром и чистый кадр";
            default -> "Групповая постановка и транспорт";
        };
        graphics.drawString(font, heading, left + 16, top + 69, 0xA0D8A0);
        if (tab == 1) {
            graphics.drawString(font, "F6 — вернуть камеру игрока · F7 — скрыть / показать интерфейс.",
                    left + 16, top + 202, 0xB8D9FF);
            graphics.drawString(font, "Счётчик хранит номер и длительность дубля по игровому времени.",
                    left + 16, top + 220, 0xAAAAAA);
            graphics.drawString(font, "Он не записывает видео — для записи используй захват экрана.",
                    left + 16, top + 238, 0xAAAAAA);
        } else if (tab == 2) {
            graphics.drawString(font, "Групповые команды действуют на актёров студии в радиусе 24 блоков.",
                    left + 16, top + 270, 0xAAAAAA);
        } else {
            graphics.drawString(font, "Метки сохраняют точки постановки отдельно для каждого актёра.",
                    left + 16, top + 270, 0xAAAAAA);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
