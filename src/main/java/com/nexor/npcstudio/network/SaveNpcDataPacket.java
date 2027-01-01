package com.nexor.npcstudio.network;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.registry.ModItems;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record SaveNpcDataPacket(int entityId, String name, String task, String schedule,
                                String scenario, String texture, String role, String dialogue, String trades,
                                String vanillaAppearance) {
    public static void encode(SaveNpcDataPacket p, FriendlyByteBuf b) {
        b.writeVarInt(p.entityId);
        b.writeUtf(p.name, 48);
        b.writeUtf(p.task, 512);
        b.writeUtf(p.schedule, 128);
        b.writeUtf(p.scenario, 2048);
        b.writeUtf(p.texture, 256);
        b.writeUtf(p.role, 32);
        b.writeUtf(p.dialogue, 1024);
        b.writeUtf(p.trades, 16384);
        b.writeUtf(p.vanillaAppearance, 128);
    }

    public static SaveNpcDataPacket decode(FriendlyByteBuf b) {
        return new SaveNpcDataPacket(b.readVarInt(), b.readUtf(48), b.readUtf(512),
                b.readUtf(128), b.readUtf(2048), b.readUtf(256),
                b.readUtf(32), b.readUtf(1024), b.readUtf(16384), b.readUtf(128));
    }

    public static void handle(SaveNpcDataPacket p, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context ctx = supplier.get();
        ctx.enqueueWork(() -> {
            ServerPlayer player = ctx.getSender();
            if (player == null) return;
            boolean holdingEditor = player.getMainHandItem().is(ModItems.NPC_EDITOR.get())
                    || player.getOffhandItem().is(ModItems.NPC_EDITOR.get());
            if (!holdingEditor) return;
            Entity entity = player.serverLevel().getEntity(p.entityId);
            if (entity instanceof StudioNpcEntity npc && player.distanceToSqr(npc) <= 64.0D * 64.0D) {
                npc.setProfile(p.name, p.task, p.schedule, p.scenario, p.texture,
                        p.role, p.dialogue, p.trades);
                npc.setVanillaAppearance(p.vanillaAppearance);
            }
        });
        ctx.setPacketHandled(true);
    }
}
