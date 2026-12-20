package com.nexor.npcstudio.network;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.registry.ModItems;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.Set;
import java.util.function.Supplier;

/** Server-validated film-set cues. No combat or damage actions are exposed here. */
public record StageCuePacket(int entityId, String action) {
    private static final Set<String> ALLOWED = Set.of(
            "pose_idle", "pose_talk", "pose_point", "pose_surprised", "pose_wave", "pose_think",
            "hold", "release", "face_director", "walk_to_director", "clap", "marker"
    );

    public static void encode(StageCuePacket packet, net.minecraft.network.FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
        buffer.writeUtf(packet.action, 32);
    }

    public static StageCuePacket decode(net.minecraft.network.FriendlyByteBuf buffer) {
        return new StageCuePacket(buffer.readVarInt(), buffer.readUtf(32));
    }

    public static void handle(StageCuePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || !ALLOWED.contains(packet.action)) return;
            boolean holdingSlate = player.getMainHandItem().is(ModItems.DIRECTOR_SLATE.get())
                    || player.getOffhandItem().is(ModItems.DIRECTOR_SLATE.get());
            if (!holdingSlate) return;

            Entity entity = player.serverLevel().getEntity(packet.entityId);
            if (!(entity instanceof StudioNpcEntity npc) || player.distanceToSqr(npc) > 24.0D * 24.0D) return;

            switch (packet.action) {
                case "pose_idle" -> npc.setStagePose("idle");
                case "pose_talk" -> npc.setStagePose("talk");
                case "pose_point" -> npc.setStagePose("point");
                case "pose_surprised" -> npc.setStagePose("surprised");
                case "pose_wave" -> npc.setStagePose("wave");
                case "pose_think" -> npc.setStagePose("think");
                case "hold" -> {
                    npc.setStagePose("idle");
                    npc.setStageLocked(true);
                }
                case "release" -> npc.setStageLocked(false);
                case "face_director" -> npc.lookAt(EntityAnchorArgument.Anchor.EYES, player.getEyePosition());
                case "walk_to_director" -> {
                    npc.setStageLocked(false);
                    npc.setStagePose("walk");
                    npc.getNavigation().moveTo(player, 0.85D);
                }
                case "clap" -> player.serverLevel().playSound(null, npc.blockPosition(),
                        SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.PLAYERS, 1.0F, 0.72F);
                case "marker" -> player.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        npc.getX(), npc.getY() + 1.4D, npc.getZ(), 8, 0.35D, 0.45D, 0.35D, 0.0D);
                default -> { }
            }
        });
        context.setPacketHandled(true);
    }
}
