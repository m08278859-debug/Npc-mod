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
    private final Screen returnScreen;
    private EditBox scriptBox;
    private String status = "Готов к редактированию";

    private SceneTimelineScreen(StudioNpcEntity npc, Screen returnScreen) {
        super(Component.literal("NEXOR — СЦЕНАРИЙ СЪЁМКИ"));
        this.npc = npc;
        this.returnScreen = returnScreen;
    }

    public static void open(StudioNpcEntity npc) {
        Minecraft.getInstance().setScreen(new SceneTimelineScreen(npc, null));
    }

    public static void openFromEditor(StudioNpcEntity npc, Screen editor) {
        Minecraft.getInstance().setScreen(new SceneTimelineScreen(npc, editor));
    }

    @Override
    protected void init() {
        int left = (width - 660) / 2;
        int top = (height - 300) / 2;

        scriptBox = new EditBox(font, left + 20, top + 78, 620, 24, Component.literal("Текст сценария"));
        scriptBox.setMaxLength(100000);
        scriptBox.setValue(npc.getSceneTimeline().isBlank()
                ? "Сразу актёр машет рукой. Через 2 секунды начинает говорить. Через 4 секунды удивляется. Через 6 секунд возвращается в обычную позу."
                : npc.getSceneTimeline());
        addRenderableWidget(scriptBox);

        addRenderableWidget(Button.builder(Component.literal("Сохранить этому NPC"), b -> send("save_one"))
                .bounds(left + 20, top + 116, 195, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Запустить этому NPC"), b -> send("play_one"))
                .bounds(left + 232, top + 116, 195, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Сохранить группе"), b -> send("save"))
                .bounds(left + 445, top + 116, 195, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Запустить группе"), b -> send("play"))
                .bounds(left + 20, top + 143, 195, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Остановить этого NPC"), b -> send("stop_one"))
                .bounds(left + 232, top + 143, 195, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Остановить группу"), b -> send("stop"))
                .bounds(left + 445, top + 143, 195, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Привет"), b ->
                        scriptBox.setValue("Сразу актёр машет рукой. Через 2 секунды начинает говорить. Через 5 секунд возвращается в обычную позу."))
                .bounds(left + 20, top + 176, 116, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Спор"), b ->
                        scriptBox.setValue("Сразу актёр сердится. Через 2 секунды указывает пальцем. Через 4 секунды громко говорит. Через 6 секунд пожимает плечами."))
                .bounds(left + 146, top + 176, 116, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Реакция"), b ->
                        scriptBox.setValue("Сразу актёр задумался. Через 2 секунды удивляется. Через 4 секунды смеётся. Через 6 секунд кивает."))
                .bounds(left + 272, top + 176, 116, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Подход"), b ->
                        scriptBox.setValue("Сразу актёр подходит к режиссёру. Через 3 секунды замирает на месте. Через 4 секунды приветствует."))
                .bounds(left + 398, top + 176, 116, 22).build());
        addRenderableWidget(Button.builder(Component.literal("На метку"), b ->
                        scriptBox.setValue("Сразу актёр возвращается на метку. Через 2 секунды начинает говорить. Через 4 секунды машет рукой."))
                .bounds(left + 524, top + 176, 116, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Назад"), b -> onClose())
                .bounds(left + 265, top + 258, 130, 22).build());
    }

    private void send(String command) {
        NetworkHandler.CHANNEL.sendToServer(new SceneTimelinePacket(
                npc.getId(), command, scriptBox.getValue()));
        status = switch (command) {
            case "save", "save_one" -> "Команда сохранения отправлена";
            case "play", "play_one" -> "Команда запуска отправлена";
            case "stop", "stop_one" -> "Команда остановки отправлена";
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
        graphics.drawString(font, "Личный сценарий сохраняется только у выбранного NPC; групповые кнопки применяют его ко всем рядом.",
                left + 20, top + 204, 0xA0D8A0);
        graphics.drawString(font, "Для кнопки «На метку» сначала сохрани точку актёра в режиссёрском пульте.",
                left + 20, top + 216, 0xB8D9FF);
        graphics.drawString(font, "До 10 000 действий, длительность до 24 часов, до 100 000 символов. Старый формат с тиками тоже работает.",
                left + 20, top + 220, 0xAAAAAA);
        graphics.drawString(font, "Действия: говорить, махать, указывать, удивляться, думать, злиться, грустить, смеяться.",
                left + 20, top + 234, 0xAAAAAA);
        graphics.drawString(font, status, left + 20, top + 246, 0xE0E0E0);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        if (returnScreen != null) Minecraft.getInstance().setScreen(returnScreen);
        else CinematicDirectorScreen.open(npc);
    }
}
