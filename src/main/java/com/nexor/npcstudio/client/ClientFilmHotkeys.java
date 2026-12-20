package com.nexor.npcstudio.client;

import com.nexor.npcstudio.NexorNpcStudio;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** Lightweight filming hotkeys that do not require a separate keybinding menu. */
@Mod.EventBusSubscriber(modid = NexorNpcStudio.MOD_ID, value = Dist.CLIENT)
public final class ClientFilmHotkeys {
    private ClientFilmHotkeys() {}

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS) return;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null) return;

        if (event.getKey() == GLFW.GLFW_KEY_F6) {
            minecraft.setCameraEntity(minecraft.player);
            minecraft.player.displayClientMessage(Component.literal("Камера возвращена к игроку."), true);
        } else if (event.getKey() == GLFW.GLFW_KEY_F7) {
            minecraft.options.hideGui = !minecraft.options.hideGui;
            minecraft.player.displayClientMessage(Component.literal(
                    minecraft.options.hideGui ? "Интерфейс скрыт." : "Интерфейс показан."), true);
        }
    }
}
