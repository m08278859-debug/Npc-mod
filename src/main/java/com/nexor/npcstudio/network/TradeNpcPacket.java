package com.nexor.npcstudio.network;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server-authoritative NPC trade request. */
public record TradeNpcPacket(int entityId, int offerIndex) {
    public static void encode(TradeNpcPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
        buffer.writeVarInt(packet.offerIndex);
    }

    public static TradeNpcPacket decode(FriendlyByteBuf buffer) {
        return new TradeNpcPacket(buffer.readVarInt(), buffer.readVarInt());
    }

    public static void handle(TradeNpcPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            Entity entity = player.serverLevel().getEntity(packet.entityId);
            if (!(entity instanceof StudioNpcEntity npc) || packet.offerIndex < 0
                    || player.distanceToSqr(npc) > 64.0D * 64.0D) {
                player.displayClientMessage(Component.literal("Торговец слишком далеко или недоступен."), true);
                return;
            }
            if (!npc.executeTrade(player, packet.offerIndex)) {
                player.displayClientMessage(Component.literal("Не хватает предметов для обмена."), true);
            }
        });
        context.setPacketHandled(true);
    }
}
