package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.network.CameraBookmarkPacket;
import com.nexor.npcstudio.network.NetworkHandler;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Client-only detached camera for filming in a running world.
 * Camera bookmarks are stored on the NPC and saved with the world.
 */
public final class FreeCameraScreen extends Screen {
    private static final int SLOT_COUNT = 5;
    private static final int MIN_PATH_SEGMENT_TICKS = 20;
    private static final int MAX_PATH_SEGMENT_TICKS = 200;

    private final StudioNpcEntity npc;
    private final Screen returnScreen;
    private final Entity previousCamera;
    private final CameraType previousCameraType;
    private final boolean previousHideGui;
    private final CameraAnchor camera;
    private final CameraBookmark[] bookmarks;
    private final List<Button> slotButtons = new ArrayList<>();
    private int selectedSlot = -1;
    private int pathSegmentTicks = 60;
    private boolean loopPath;
    private float speed = 0.35F;
    private boolean restored;
    private boolean pathPlaying;
    private int pathSegment;
    private int pathTick;
    private int transitionAlpha;
    private int transitionTarget;
    private List<CameraBookmark> pathPoints = List.of();
    private String status = "Точки кадров загружаются из данных NPC.";

    public FreeCameraScreen(StudioNpcEntity npc, Screen returnScreen) {
        super(Component.literal("NEXOR — СВОБОДНАЯ КАМЕРА"));
        this.npc = npc;
        this.returnScreen = returnScreen;

        Minecraft minecraft = Minecraft.getInstance();
        this.previousCamera = minecraft.getCameraEntity() != null
                ? minecraft.getCameraEntity() : minecraft.player;
        this.previousCameraType = minecraft.options.getCameraType();
        this.previousHideGui = minecraft.options.hideGui;

        Level level = minecraft.level;
        if (level == null) throw new IllegalStateException("Free camera requires an active world");
        this.camera = new CameraAnchor(level);
        if (minecraft.player != null) {
            camera.setPos(minecraft.player.getX(), minecraft.player.getY(), minecraft.player.getZ());
            camera.setYRot(minecraft.player.getYRot());
            camera.setXRot(minecraft.player.getXRot());
        } else {
            camera.setPos(npc.getX(), npc.getY(), npc.getZ());
            camera.setYRot(npc.getYRot());
            camera.setXRot(npc.getXRot());
        }
        camera.yRotO = camera.getYRot();
        camera.xRotO = camera.getXRot();

        this.bookmarks = new CameraBookmark[SLOT_COUNT];
        for (int i = 0; i < SLOT_COUNT; i++) {
            bookmarks[i] = parseBookmark(npc.getCameraMarkData(i));
        }

        minecraft.setCameraEntity(camera);
        minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        minecraft.options.hideGui = true;
    }

    private static CameraBookmark parseBookmark(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String[] parts = raw.split(",", -1);
        if (parts.length != 5) return null;
        try {
            double x = Double.parseDouble(parts[0]);
            double y = Double.parseDouble(parts[1]);
            double z = Double.parseDouble(parts[2]);
            float yaw = Float.parseFloat(parts[3]);
            float pitch = Float.parseFloat(parts[4]);
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                    || !Float.isFinite(yaw) || !Float.isFinite(pitch)) return null;
            return new CameraBookmark(new Vec3(x, y, z), yaw, pitch);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    @Override
    protected void init() {
        slotButtons.clear();
        int buttonWidth = 54;
        int gap = 6;
        int totalWidth = SLOT_COUNT * buttonWidth + (SLOT_COUNT - 1) * gap;
        int left = (width - totalWidth) / 2;
        int y = height - 28;

        for (int i = 0; i < SLOT_COUNT; i++) {
            final int slot = i;
            Button button = Button.builder(slotLabel(i), b -> saveBookmark(slot))
                    .bounds(left + i * (buttonWidth + gap), y, buttonWidth, 20)
                    .build();
            slotButtons.add(button);
            addRenderableWidget(button);
        }

        String[] shotLabels = {"Крупный", "Средний", "Общий", "Из-за плеча", "Сверху"};
        int shotWidth = 84;
        int shotGap = 6;
        int shotTotal = shotLabels.length * shotWidth + (shotLabels.length - 1) * shotGap;
        int shotLeft = (width - shotTotal) / 2;
        for (int i = 0; i < shotLabels.length; i++) {
            final int shot = i;
            addRenderableWidget(Button.builder(Component.literal(shotLabels[i]), b -> applyShotPreset(shot))
                    .bounds(shotLeft + i * (shotWidth + shotGap), height - 106, shotWidth, 20).build());
        }

        int transitionWidth = 148;
        int transitionGap = 8;
        int transitionLeft = (width - (transitionWidth * 2 + transitionGap)) / 2;
        addRenderableWidget(Button.builder(Component.literal("Затемнение"), b -> fadeToBlack())
                .bounds(transitionLeft, height - 80, transitionWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Появление"), b -> fadeFromBlack())
                .bounds(transitionLeft + transitionWidth + transitionGap, height - 80,
                        transitionWidth, 20).build());

        int controlsWidth = 110 + 70 + 84 + 26 + 26 + 106 + 20;
        int x = (width - controlsWidth) / 2;
        int controlsY = height - 54;
        addRenderableWidget(Button.builder(Component.literal("▶ Пролёт (P)"), b -> startPath())
                .bounds(x, controlsY, 110, 20).build());
        x += 114;
        addRenderableWidget(Button.builder(Component.literal("■ Стоп (O)"), b -> stopPath())
                .bounds(x, controlsY, 70, 20).build());
        x += 74;
        addRenderableWidget(Button.builder(loopLabel(), b -> toggleLoop())
                .bounds(x, controlsY, 84, 20).build());
        x += 88;
        addRenderableWidget(Button.builder(Component.literal("−"), b -> adjustPathDuration(-20))
                .bounds(x, controlsY, 26, 20).build());
        x += 30;
        addRenderableWidget(Button.builder(Component.literal("+"), b -> adjustPathDuration(20))
                .bounds(x, controlsY, 26, 20).build());
        x += 30;
        addRenderableWidget(Button.builder(Component.literal("Удалить кадр"), b -> clearSelectedBookmark())
                .bounds(x, controlsY, 106, 20).build());
    }

    private Component slotLabel(int slot) {
        return Component.literal((selectedSlot == slot ? "▶ " : "") + "Кадр " + (slot + 1)
                + (bookmarks[slot] == null ? " +" : " ✓"));
    }

    private void refreshSlotLabels() {
        for (int i = 0; i < slotButtons.size(); i++) {
            slotButtons.get(i).setMessage(slotLabel(i));
        }
    }

    private Component loopLabel() {
        return Component.literal(loopPath ? "Повтор: ВКЛ" : "Повтор: ВЫКЛ");
    }

    private void toggleLoop() {
        loopPath = !loopPath;
        for (var widget : renderables) {
            if (widget instanceof Button button
                    && (button.getMessage().getString().startsWith("Повтор:"))) {
                button.setMessage(loopLabel());
                break;
            }
        }
        status = loopPath ? "Маршрут будет повторяться по кругу." : "Маршрут выполнится один раз.";
    }

    private void adjustPathDuration(int delta) {
        pathSegmentTicks = Math.max(MIN_PATH_SEGMENT_TICKS,
                Math.min(MAX_PATH_SEGMENT_TICKS, pathSegmentTicks + delta));
        status = "Длительность участка: " + (pathSegmentTicks / 20) + " сек.";
    }

    private void clearSelectedBookmark() {
        if (selectedSlot < 0 || selectedSlot >= SLOT_COUNT || bookmarks[selectedSlot] == null) {
            status = "Сначала выбери сохранённый кадр.";
            return;
        }
        stopPath();
        int slot = selectedSlot;
        bookmarks[slot] = null;
        NetworkHandler.CHANNEL.sendToServer(new CameraBookmarkPacket(npc.getId(), slot,
                true, 0.0D, 0.0D, 0.0D, 0.0F, 0.0F));
        selectedSlot = -1;
        refreshSlotLabels();
        status = "Кадр " + (slot + 1) + " отправлен на удаление из данных NPC.";
    }

    private void saveBookmark(int slot) {
        stopPath();
        CameraBookmark bookmark = new CameraBookmark(camera.position(), camera.getYRot(), camera.getXRot());
        bookmarks[slot] = bookmark;
        selectedSlot = slot;
        NetworkHandler.CHANNEL.sendToServer(new CameraBookmarkPacket(npc.getId(), slot,
                false, bookmark.position.x, bookmark.position.y, bookmark.position.z,
                bookmark.yaw, bookmark.pitch));
        refreshSlotLabels();
        status = "Кадр " + (slot + 1) + " отправлен NPC для сохранения в мире.";
    }

    private void startPath() {
        List<CameraBookmark> points = new ArrayList<>();
        for (CameraBookmark bookmark : bookmarks) {
            if (bookmark != null) points.add(bookmark);
        }
        if (points.size() < 2) {
            status = "Для пролёта сохрани минимум два кадра.";
            return;
        }
        pathPoints = List.copyOf(points);
        pathSegment = 0;
        pathTick = 0;
        if (!moveCameraSafely(pathPoints.get(0).position)) {
            status = "Нельзя перейти к первой точке: путь перекрыт блоками.";
            pathPoints = List.of();
            return;
        }
        pathPlaying = true;
        applyAngles(pathPoints.get(0));
        status = "Автоматический пролёт: " + pathPoints.size() + " точек.";
    }

    private void stopPath() {
        if (pathPlaying) status = "Пролёт остановлен.";
        pathPlaying = false;
        pathPoints = List.of();
        pathSegment = 0;
        pathTick = 0;
    }

    private void tickPath() {
        if (!pathPlaying || pathPoints.size() < 2) return;
        int nextSegment = pathSegment + 1;
        if (nextSegment >= pathPoints.size()) {
            if (!loopPath) {
                pathPlaying = false;
                status = "Пролёт завершён.";
                return;
            }
            nextSegment = 0;
        }
        CameraBookmark from = pathPoints.get(pathSegment);
        CameraBookmark to = pathPoints.get(nextSegment);
        pathTick++;
        float raw = Math.min(1.0F, pathTick / (float) pathSegmentTicks);
        float eased = raw * raw * (3.0F - 2.0F * raw);
        Vec3 position = from.position.lerp(to.position, eased);
        float yaw = from.yaw + wrappedAngleDelta(from.yaw, to.yaw) * eased;
        float pitch = from.pitch + (to.pitch - from.pitch) * eased;
        if (!moveCameraSafely(position)) {
            stopPath();
            status = "Пролёт остановлен: впереди блокирует путь.";
            return;
        }
        camera.setYRot(yaw);
        camera.setXRot(pitch);

        if (pathTick >= pathSegmentTicks) {
            pathTick = 0;
            pathSegment = nextSegment;
            if (!loopPath && pathSegment >= pathPoints.size() - 1) {
                pathPlaying = false;
                status = "Пролёт завершён.";
            }
        }
    }

    private boolean applyBookmark(CameraBookmark bookmark) {
        boolean reached = moveCameraSafely(bookmark.position);
        applyAngles(bookmark);
        return reached;
    }

    private void applyAngles(CameraBookmark bookmark) {
        camera.setYRot(bookmark.yaw);
        camera.setXRot(bookmark.pitch);
        camera.yRotO = bookmark.yaw;
        camera.xRotO = bookmark.pitch;
    }

    /** Moves the camera view volume in short collision-tested steps and slides along walls. */
    private boolean moveCameraSafely(Vec3 target) {
        Vec3 start = camera.position();
        Vec3 delta = target.subtract(start);
        if (delta.lengthSqr() < 1.0E-8D) return true;

        if (delta.length() > 200.0D) return false;
        Vec3 eyeOffset = camera.getEyePosition().subtract(camera.position());
        Vec3 eyeStart = start.add(eyeOffset);
        Vec3 eyeTarget = target.add(eyeOffset);
        HitResult trace = camera.level().clip(new ClipContext(eyeStart, eyeTarget,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, camera));
        boolean lineBlocked = trace.getType() == HitResult.Type.BLOCK;

        int steps = Math.max(1, Math.min(2000, (int) Math.ceil(delta.length() / 0.10D)));
        Vec3 step = delta.scale(1.0D / steps);
        Vec3 current = start;
        boolean blocked = false;

        for (int i = 0; i < steps; i++) {
            double dx = step.x;
            double dy = step.y;
            double dz = step.z;

            Vec3 candidate = current.add(dx, 0.0D, 0.0D);
            if (!cameraCollides(candidate)) current = candidate;
            else { dx = 0.0D; blocked = true; }

            candidate = current.add(0.0D, dy, 0.0D);
            if (!cameraCollides(candidate)) current = candidate;
            else { dy = 0.0D; blocked = true; }

            candidate = current.add(0.0D, 0.0D, dz);
            if (!cameraCollides(candidate)) current = candidate;
            else { dz = 0.0D; blocked = true; }
        }

        camera.setPos(current);
        boolean reached = current.distanceToSqr(target) < 0.025D;
        return reached && !lineBlocked && !blocked;
    }

    private boolean cameraCollides(Vec3 feetPosition) {
        Vec3 eyeOffset = camera.getEyePosition().subtract(camera.position());
        Vec3 eye = feetPosition.add(eyeOffset);
        AABB viewVolume = new AABB(
                eye.x - 0.12D, eye.y - 0.12D, eye.z - 0.12D,
                eye.x + 0.12D, eye.y + 0.12D, eye.z + 0.12D);
        return camera.level().getBlockCollisions(camera, viewVolume).iterator().hasNext();
    }

    private static float wrappedAngleDelta(float from, float to) {
        float delta = (to - from) % 360.0F;
        if (delta >= 180.0F) delta -= 360.0F;
        if (delta < -180.0F) delta += 360.0F;
        return delta;
    }

    private void applyShotPreset(int preset) {
        stopPath();
        float yawRadians = (float) Math.toRadians(npc.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yawRadians), 0.0D, Math.cos(yawRadians));
        Vec3 right = new Vec3(Math.cos(yawRadians), 0.0D, Math.sin(yawRadians));
        Vec3 focus = npc.position().add(0.0D, 1.35D, 0.0D);
        Vec3 destination;
        switch (preset) {
            case 0 -> destination = focus.add(forward.scale(2.4D)).add(0.0D, 0.10D, 0.0D);
            case 1 -> destination = focus.add(forward.scale(4.5D)).add(0.0D, 0.25D, 0.0D);
            case 2 -> destination = focus.add(forward.scale(9.0D)).add(0.0D, 0.75D, 0.0D);
            case 3 -> destination = focus.add(forward.scale(3.4D)).add(right.scale(1.05D))
                    .add(0.0D, 0.18D, 0.0D);
            default -> destination = npc.position().add(0.0D, 8.0D, 0.0D);
        }
        boolean reached = moveCameraSafely(destination);
        if (preset == 4) {
            camera.setYRot(npc.getYRot());
            camera.setXRot(86.0F);
        } else {
            pointCameraAt(focus);
        }
        camera.yRotO = camera.getYRot();
        camera.xRotO = camera.getXRot();
        status = reached ? "Кадр установлен: " + switch (preset) {
            case 0 -> "крупный план";
            case 1 -> "средний план";
            case 2 -> "общий план";
            case 3 -> "из-за плеча";
            default -> "верхний ракурс";
        } : "Ракурс установлен частично: проверь препятствия.";
    }

    private void pointCameraAt(Vec3 target) {
        Vec3 delta = target.subtract(camera.position());
        double horizontal = Math.sqrt(delta.x * delta.x + delta.z * delta.z);
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.max(0.0001D, horizontal)));
        camera.setYRot(yaw);
        camera.setXRot(Math.max(-89.0F, Math.min(89.0F, pitch)));
    }

    private void fadeToBlack() {
        transitionTarget = 255;
        status = "Переход: затемнение.";
    }

    private void fadeFromBlack() {
        transitionAlpha = 255;
        transitionTarget = 0;
        status = "Переход: появление.";
    }

    private void recallBookmark(int slot) {
        if (slot < 0 || slot >= bookmarks.length || bookmarks[slot] == null) return;
        CameraBookmark bookmark = bookmarks[slot];
        stopPath();
        selectedSlot = slot;
        refreshSlotLabels();
        boolean reached = applyBookmark(bookmark);
        status = reached ? "Перешли к кадру " + (slot + 1) + "."
                : "Переход к кадру " + (slot + 1) + " остановлен у препятствия.";
    }

    @Override
    public void tick() {
        super.tick();
        if (transitionAlpha < transitionTarget) {
            transitionAlpha = Math.min(transitionTarget, transitionAlpha + 13);
        } else if (transitionAlpha > transitionTarget) {
            transitionAlpha = Math.max(transitionTarget, transitionAlpha - 13);
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || camera.isRemoved()) {
            onClose();
            return;
        }

        camera.yRotO = camera.getYRot();
        camera.xRotO = camera.getXRot();

        long window = minecraft.getWindow().getWindow();
        Vec3 movement = Vec3.ZERO;

        float yawRadians = (float) Math.toRadians(camera.getYRot());
        Vec3 forward = new Vec3(-Math.sin(yawRadians), 0.0D, Math.cos(yawRadians));
        Vec3 right = new Vec3(Math.cos(yawRadians), 0.0D, Math.sin(yawRadians));

        if (down(window, GLFW.GLFW_KEY_W)) movement = movement.add(forward);
        if (down(window, GLFW.GLFW_KEY_S)) movement = movement.subtract(forward);
        if (down(window, GLFW.GLFW_KEY_D)) movement = movement.add(right);
        if (down(window, GLFW.GLFW_KEY_A)) movement = movement.subtract(right);
        if (down(window, GLFW.GLFW_KEY_SPACE)) movement = movement.add(0.0D, 1.0D, 0.0D);
        if (down(window, GLFW.GLFW_KEY_LEFT_SHIFT)) movement = movement.add(0.0D, -1.0D, 0.0D);

        if (movement.lengthSqr() > 0.0D) {
            stopPath();
            double multiplier = down(window, GLFW.GLFW_KEY_LEFT_CONTROL) ? 3.0D : 1.0D;
            movement = movement.normalize().scale(speed * multiplier);
            if (!moveCameraSafely(camera.position().add(movement))) {
                status = "Камера остановлена у препятствия.";
            }
        } else {
            tickPath();
        }

        // Keep the game camera attached to the local, non-spawned camera anchor.
        if (minecraft.getCameraEntity() != camera) minecraft.setCameraEntity(camera);
    }

    private static boolean down(long window, int key) {
        return GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (super.mouseDragged(mouseX, mouseY, button, dragX, dragY)) return true;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            stopPath();
            camera.setYRot(camera.getYRot() + (float) dragX * 0.22F);
            camera.setXRot(Math.max(-89.0F,
                    Math.min(89.0F, camera.getXRot() - (float) dragY * 0.22F)));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        speed = (float) Math.max(0.05D, Math.min(2.0D,
                speed * (delta > 0.0D ? 1.2D : 1.0D / 1.2D)));
        status = String.format(java.util.Locale.ROOT, "Скорость камеры: %.2f блок/тик.", speed);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_F6) {
            onClose();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_P) {
            startPath();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_O) {
            stopPath();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_L) {
            toggleLoop();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE) {
            clearSelectedBookmark();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_MINUS) {
            adjustPathDuration(-20);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_EQUAL) {
            adjustPathDuration(20);
            return true;
        }
        if (keyCode >= GLFW.GLFW_KEY_1 && keyCode <= GLFW.GLFW_KEY_5) {
            recallBookmark(keyCode - GLFW.GLFW_KEY_1);
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(8, 8, Math.min(width - 8, 430), 86, 0x99000000);
        graphics.drawString(font, "NEXOR FREE CAMERA · " + npc.getDisplayNameText(),
                16, 16, 0xFFFFFF);
        graphics.drawString(font, "Зажми ЛКМ и веди мышь — поворот · WASD — полёт",
                16, 30, 0xD8E8FF);
        graphics.drawString(font, "SPACE / SHIFT — вверх-вниз · CTRL — ускорение · колесо — скорость",
                16, 42, 0xD8E8FF);
        graphics.drawString(font, "1–5 — кадры · Backspace — удалить выбранный · P — пролёт · O — стоп",
                16, 54, 0xA8D8A8);
        graphics.drawString(font, "L — повтор · − / = — длительность участка · " 
                        + (pathSegmentTicks / 20) + " сек. · " + (loopPath ? "по кругу" : "один раз"),
                16, 68, 0xFFFFFF);
        graphics.drawString(font, String.format(java.util.Locale.ROOT, "Скорость: %.2f блок/тик", speed),
                16, 82, 0xFFFFFF);
        graphics.drawString(font, status, 16, 96, 0xE0E0E0);
        if (transitionAlpha > 0) {
            graphics.fill(0, 0, width, height, transitionAlpha << 24);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        if (!restored) {
            restored = true;
            stopPath();
            Minecraft minecraft = Minecraft.getInstance();
            Entity restore = previousCamera != null && !previousCamera.isRemoved()
                    ? previousCamera : minecraft.player;
            if (restore != null) minecraft.setCameraEntity(restore);
            minecraft.options.setCameraType(previousCameraType);
            minecraft.options.hideGui = previousHideGui;
        }
        minecraftSetReturnScreen();
    }

    private void minecraftSetReturnScreen() {
        Minecraft.getInstance().setScreen(returnScreen);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private record CameraBookmark(Vec3 position, float yaw, float pitch) { }

    /** Client-only camera anchor. It is never registered or spawned in the world. */
    private static final class CameraAnchor extends Entity {
        private CameraAnchor(Level level) {
            super(EntityType.ARMOR_STAND, level);
            noPhysics = true;
            setNoGravity(true);
        }

        @Override
        protected void defineSynchedData() { }

        @Override
        protected void readAdditionalSaveData(CompoundTag tag) { }

        @Override
        protected void addAdditionalSaveData(CompoundTag tag) { }

        @Override
        public boolean isPickable() {
            return false;
        }
    }
}
