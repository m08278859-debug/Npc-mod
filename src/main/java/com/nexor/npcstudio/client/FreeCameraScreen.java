package com.nexor.npcstudio.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.nexor.npcstudio.entity.StudioNpcEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Client-only detached camera for filming in a running world.
 * Camera bookmarks are kept locally for the current client session and dimension.
 */
public final class FreeCameraScreen extends Screen {
    private static final int SLOT_COUNT = 5;
    private static final Map<String, CameraBookmark[]> BOOKMARKS = new HashMap<>();

    private final StudioNpcEntity npc;
    private final Screen returnScreen;
    private final Entity previousCamera;
    private final CameraType previousCameraType;
    private final boolean previousHideGui;
    private final CameraAnchor camera;
    private final CameraBookmark[] bookmarks;
    private final List<Button> slotButtons = new ArrayList<>();
    private float speed = 0.35F;
    private boolean restored;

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

        String bookmarkKey = level.dimension().location() + ":" + npc.getUUID();
        this.bookmarks = BOOKMARKS.computeIfAbsent(bookmarkKey, ignored -> new CameraBookmark[SLOT_COUNT]);

        minecraft.setCameraEntity(camera);
        minecraft.options.setCameraType(CameraType.FIRST_PERSON);
        minecraft.options.hideGui = true;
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
    }

    private Component slotLabel(int slot) {
        return Component.literal("Кадр " + (slot + 1) + (bookmarks[slot] == null ? " +" : " ✓"));
    }

    private void saveBookmark(int slot) {
        bookmarks[slot] = new CameraBookmark(camera.position(), camera.getYRot(), camera.getXRot());
        if (slot < slotButtons.size()) slotButtons.get(slot).setMessage(slotLabel(slot));
    }

    private void recallBookmark(int slot) {
        if (slot < 0 || slot >= bookmarks.length || bookmarks[slot] == null) return;
        CameraBookmark bookmark = bookmarks[slot];
        camera.setPos(bookmark.position.x, bookmark.position.y, bookmark.position.z);
        camera.setYRot(bookmark.yaw);
        camera.setXRot(bookmark.pitch);
        camera.yRotO = bookmark.yaw;
        camera.xRotO = bookmark.pitch;
    }

    @Override
    public void tick() {
        super.tick();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null || camera.isRemoved()) {
            onClose();
            return;
        }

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
            double multiplier = down(window, GLFW.GLFW_KEY_LEFT_CONTROL) ? 3.0D : 1.0D;
            movement = movement.normalize().scale(speed * multiplier);
            camera.setPos(camera.position().add(movement));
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
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_F6) {
            onClose();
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
        graphics.fill(8, 8, Math.min(width - 8, 410), 68, 0x99000000);
        graphics.drawString(font, "NEXOR FREE CAMERA · " + npc.getDisplayNameText(),
                16, 16, 0xFFFFFF);
        graphics.drawString(font, "Зажми ЛКМ и веди мышь — поворот · WASD — полёт",
                16, 30, 0xD8E8FF);
        graphics.drawString(font, "SPACE / SHIFT — вверх-вниз · CTRL — ускорение · колесо — скорость",
                16, 42, 0xD8E8FF);
        graphics.drawString(font, "1–5 — перейти к сохранённому кадру · кнопки внизу — сохранить точку · ESC — выход",
                16, 54, 0xA8D8A8);
        graphics.fill(8, height - 34, width - 8, height - 4, 0x99000000);
        graphics.drawString(font, String.format(java.util.Locale.ROOT, "Скорость: %.2f блок/тик", speed),
                14, height - 48, 0xFFFFFF);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public void onClose() {
        if (!restored) {
            restored = true;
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
