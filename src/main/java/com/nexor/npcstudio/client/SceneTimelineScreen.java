package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.network.NetworkHandler;
import com.nexor.npcstudio.network.SceneTimelinePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Multi-line Russian text editor for long synchronized actor scenes. */
public class SceneTimelineScreen extends Screen {
    private final StudioNpcEntity npc;
    private final Screen returnScreen;
    private MultiLineEditBox scriptBox;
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
        int top = (height - 420) / 2;

        scriptBox = new MultiLineEditBox(font, left + 20, top + 68, 620, 132,
                Component.literal("Сценарий"), Component.literal("Пиши сценарий по строкам..."));
        scriptBox.setCharacterLimit(100000);
        scriptBox.setValue(npc.getSceneTimeline().isBlank()
                ? "Сразу актёр машет рукой.\nЧерез 2 секунды начинает говорить.\nЧерез 4 секунды удивляется.\nЧерез 6 секунд возвращается в обычную позу."
                : npc.getSceneTimeline());
        addRenderableWidget(scriptBox);
        scriptBox.setFocused(true);

        addRenderableWidget(Button.builder(Component.literal("Сохранить этому NPC"), b -> send("save_one"))
                .bounds(left + 20, top + 212, 195, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Запустить этому NPC"), b -> send("play_one"))
                .bounds(left + 232, top + 212, 195, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Сохранить группе"), b -> send("save"))
                .bounds(left + 445, top + 212, 195, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Запустить группе"), b -> send("play"))
                .bounds(left + 20, top + 239, 195, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Остановить этого NPC"), b -> send("stop_one"))
                .bounds(left + 232, top + 239, 195, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Остановить группу"), b -> send("stop"))
                .bounds(left + 445, top + 239, 195, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Привет"), b ->
                        scriptBox.setValue("Сразу актёр машет рукой.\nЧерез 2 секунды начинает говорить.\nЧерез 5 секунд возвращается в обычную позу."))
                .bounds(left + 20, top + 272, 116, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Спор"), b ->
                        scriptBox.setValue("Сразу актёр сердится.\nЧерез 2 секунды указывает пальцем.\nЧерез 4 секунды громко говорит.\nЧерез 6 секунд пожимает плечами."))
                .bounds(left + 146, top + 272, 116, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Диалог"), b ->
                        scriptBox.setValue("Сразу Иван подходит к Алексу.\\nЧерез 2 секунды Иван говорит: «Привет, Алекс!»\\nЧерез 4 секунды Алекс отвечает: «Привет! Что случилось?»\\nЧерез 7 секунд Иван говорит: «Нужно обсудить план.»\\nЧерез 10 секунд Иван разговаривает с Алексом 1 минуту."))
                .bounds(left + 272, top + 272, 116, 22).build());
        addRenderableWidget(Button.builder(Component.literal("Подход"), b ->
                        scriptBox.setValue("Сразу актёр подходит к режиссёру.\nЧерез 3 секунды замирает на месте.\nЧерез 4 секунды приветствует."))
                .bounds(left + 398, top + 272, 116, 22).build());
        addRenderableWidget(Button.builder(Component.literal("На метку"), b ->
                        scriptBox.setValue("Сразу актёр возвращается на метку.\nЧерез 2 секунды начинает говорить.\nЧерез 4 секунды машет рукой."))
                .bounds(left + 524, top + 272, 116, 22).build());

        addRenderableWidget(Button.builder(Component.literal("Назад"), b -> onClose())
                .bounds(left + 265, top + 382, 130, 22).build());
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
    public void tick() {
        super.tick();
        if (scriptBox != null) scriptBox.tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - 660) / 2;
        int top = (height - 420) / 2;
        graphics.drawCenteredString(font, "СЦЕНАРИЙ СЪЁМКИ — " + npc.getDisplayNameText(),
                width / 2, top + 14, 0xFFFFFF);
        graphics.drawString(font, "Пиши обычными русскими фразами. Каждую сцену можно начинать с новой строки.",
                left + 20, top + 38, 0xB8D9FF);
        graphics.drawString(font, "Для группы: «Иван говорит: Привет!», «Алекс отвечает: Да!», «Иван подходит к Алексу».",
                left + 20, top + 52, 0xB8D9FF);
        graphics.drawString(font, "До 10 000 действий • до 24 часов • до 100 000 символов.",
                left + 20, top + 310, 0xAAAAAA);
        graphics.drawString(font, "Имена должны совпадать с именами NPC. Общий сценарий запускай кнопкой «Запустить группе».",
                left + 20, top + 326, 0xA0D8A0);
        graphics.drawString(font, "Для действия «На метку» сначала сохрани точку актёра в режиссёрском пульте.",
                left + 20, top + 342, 0xB8D9FF);
        graphics.drawString(font, status, left + 20, top + 360, 0xE0E0E0);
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
