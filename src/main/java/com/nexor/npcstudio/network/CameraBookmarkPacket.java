package com.nexor.npcstudio.network;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.registry.ModItems;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Saves or clears a camera bookmark on the NPC. */
public record CameraBookmarkPacket(int entityId, int slot, boolean clear,
                                   double x, double y, double z, float yaw, float pitch) {
    public static void encode(CameraBookmarkPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
        buffer.writeVarInt(packet.slot);
        buffer.writeBoolean(packet.clear);
        buffer.writeDouble(packet.x);
        buffer.writeDouble(packet.y);
        buffer.writeDouble(packet.z);
        buffer.writeFloat(packet.yaw);
        buffer.writeFloat(packet.pitch);
    }

    public static CameraBookmarkPacket decode(FriendlyByteBuf buffer) {
        return new CameraBookmarkPacket(buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(),
                buffer.readDouble(), buffer.readDouble(), buffer.readDouble(),
                buffer.readFloat(), buffer.readFloat());
    }

    public static void handle(CameraBookmarkPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || packet.slot < 0 || packet.slot >= 5) return;

            boolean holdingDirector = player.getMainHandItem().is(ModItems.DIRECTOR_SLATE.get())
                    || player.getOffhandItem().is(ModItems.DIRECTOR_SLATE.get());
            boolean holdingEditor = player.getMainHandItem().is(ModItems.NPC_EDITOR.get())
                    || player.getOffhandItem().is(ModItems.NPC_EDITOR.get());
            if (!holdingDirector && !holdingEditor) return;

            Entity entity = player.serverLevel().getEntity(packet.entityId);
            if (!(entity instanceof StudioNpcEntity npc)
                    || player.distanceToSqr(npc) > 24.0D * 24.0D) return;

            boolean saved = packet.clear ? npc.clearCameraMark(packet.slot)
                    : npc.setCameraMark(packet.slot, packet.x, packet.y, packet.z, packet.yaw, packet.pitch);
            String message = packet.clear
                    ? (saved ? "Кадр " + (packet.slot + 1) + " удалён из данных NPC."
                    : "Не удалось удалить кадр.")
                    : (saved ? "Кадр " + (packet.slot + 1) + " сохранён в NPC и будет доступен в этом мире."
                    : "Не удалось сохранить кадр: координаты вне допустимых границ мира.");
            player.displayClientMessage(Component.literal(message), true);
        });
        context.setPacketHandled(true);
    }
}
