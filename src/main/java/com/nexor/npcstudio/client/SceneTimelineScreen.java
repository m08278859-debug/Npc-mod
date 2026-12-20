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

/** Plain Russian text editor for longer synchronized actor scenes. */
public class SceneTimelineScreen extends Screen {
    private final StudioNpcEntity npc;
    private EditBox scriptBox;
    private String status = "Готов к редактированию";

    private SceneTimelineScreen(StudioNpcEntity npc) {
        super(Component.literal("NEXOR — СЦЕНАРИЙ СЪЁМКИ"));
        this.npc = npc;
    }

    public static void open(StudioNpcEntity npc) {
        Minecraft.getInstance().setScreen(new SceneTimelineScreen(npc));
    }

    @Override
    protected void init() {
        int left = (width - 660) / 2;
        int top = (height - 300) / 2;

        scriptBox = new EditBox(font, left + 20, top + 78, 620, 24, Component.literal("Текст сценария"));
        scriptBox.setMaxLength(4096);
        scriptBox.setValue(npc.getSceneTimeline().isBlank()
                ? "Сразу актёр машет рукой. Через 2 секунды начинает говорить. Через 4 секунды удивляется. Через 6 секунд возвращается в обычную позу."
                : npc.getSceneTimeline());
        addRenderableWidget(scriptBox);

        addRenderableWidget(Button.builder(Component.literal("Сохранить для группы"), b -> send("save"))
                .bounds(left + 20, top + 116, 195, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Запустить дубль"), b -> send("play"))
                .bounds(left + 232, top + 116, 195, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Остановить"), b -> send("stop"))
                .bounds(left + 445, top + 116, 195, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Приветствие"), b ->
                        scriptBox.setValue("Сразу актёр машет рукой. Через 2 секунды начинает говорить. Через 5 секунд возвращается в обычную позу."))
                .bounds(left + 20, top + 154, 145, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Спор"), b ->
                        scriptBox.setValue("Сразу актёр сердится. Через 2 секунды указывает пальцем. Через 4 секунды громко говорит. Через 6 секунд пожимает плечами."))
                .bounds(left + 178, top + 154, 145, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Реакция"), b ->
                        scriptBox.setValue("Сразу актёр задумался. Через 2 секунды удивляется. Через 4 секунды смеётся. Через 6 секунд кивает."))
                .bounds(left + 335, top + 154, 145, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Подход"), b ->
                        scriptBox.setValue("Сразу актёр подходит к режиссёру. Через 3 секунды замирает на месте. Через 4 секунды приветствует."))
                .bounds(left + 493, top + 154, 147, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Назад"), b -> onClose())
                .bounds(left + 265, top + 258, 130, 22).build());
    }

    private void send(String command) {
        NetworkHandler.CHANNEL.sendToServer(new SceneTimelinePacket(
                npc.getId(), command, scriptBox.getValue()));
        status = switch (command) {
            case "save" -> "Команда сохранения отправлена";
            case "play" -> "Команда запуска отправлена";
            case "stop" -> "Команда остановки отправлена";
            default -> "";
        };
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - 660) / 2;
        int top = (height - 300) / 2;
        graphics.drawCenteredString(font, "СЦЕНАРИЙ СЪЁМКИ — " + npc.getDisplayNameText(),
                width / 2, top + 14, 0xFFFFFF);
        graphics.drawString(font, "Пиши обычными русскими фразами. Разделяй действия точкой или точкой с запятой.",
                left + 20, top + 38, 0xB8D9FF);
        graphics.drawString(font, "Например: «Сразу машет рукой. Через 2 секунды говорит. Потом удивляется».",
                left + 20, top + 54, 0xB8D9FF);
        graphics.drawString(font, "До 100 действий, длительность до 60 минут. Старый формат с тиками тоже работает.",
                left + 20, top + 188, 0xA0D8A0);
        graphics.drawString(font, "Действия: говорить, махать, указывать, удивляться, думать, злиться, грустить, смеяться.",
                left + 20, top + 207, 0xAAAAAA);
        graphics.drawString(font, "Также: кивнуть, пожать плечами, поднять руки, прыгнуть, замереть, подойти к режиссёру.",
                left + 20, top + 224, 0xAAAAAA);
        graphics.drawString(font, status, left + 20, top + 240, 0xE0E0E0);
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
