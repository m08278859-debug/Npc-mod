package com.nexor.npcstudio.network;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.registry.ModItems;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Links an already installed mod namespace to one NPC profile. */
public record ConnectNpcModPacket(int entityId, String namespace, boolean connect) {
    public static void encode(ConnectNpcModPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
        buffer.writeUtf(packet.namespace, 64);
        buffer.writeBoolean(packet.connect);
    }

    public static ConnectNpcModPacket decode(FriendlyByteBuf buffer) {
        return new ConnectNpcModPacket(buffer.readVarInt(), buffer.readUtf(64), buffer.readBoolean());
    }

    public static void handle(ConnectNpcModPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || packet.namespace == null
                    || !packet.namespace.matches("[a-z0-9_.-]{1,64}")) return;

            boolean holdingEditor = player.getMainHandItem().is(ModItems.NPC_EDITOR.get())
                    || player.getOffhandItem().is(ModItems.NPC_EDITOR.get());
            boolean holdingSlate = player.getMainHandItem().is(ModItems.DIRECTOR_SLATE.get())
                    || player.getOffhandItem().is(ModItems.DIRECTOR_SLATE.get());
            if (!holdingEditor && !holdingSlate) return;

            Entity selected = player.serverLevel().getEntity(packet.entityId);
            if (!(selected instanceof StudioNpcEntity npc) || player.distanceToSqr(npc) > 64.0D * 64.0D) return;

            boolean installed = ModList.get().getMods().stream()
                    .anyMatch(info -> info.getNamespace().equals(packet.namespace));
            ResourceLocation probe = ResourceLocation.tryParse(packet.namespace + ":integration_probe");
            if (!installed || probe == null || !probe.getNamespace().equals(packet.namespace)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Этот мод не найден в текущей загрузке Minecraft."), true);
                return;
            }

            npc.setModConnected(packet.namespace, packet.connect);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    (packet.connect ? "Мод подключён к NPC: " : "Мод отключён от NPC: ") + packet.namespace), true);
        });
        context.setPacketHandled(true);
    }
}
