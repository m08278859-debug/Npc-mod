package com.nexor.npcstudio.network;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.registry.ModItems;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/** Server-validated synchronized scene timeline controller. */
public record SceneTimelinePacket(int entityId, String command, String script) {
    private static final Set<String> COMMANDS = Set.of("save", "play", "stop", "save_one", "play_one", "stop_one");

    public static void encode(SceneTimelinePacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
        buffer.writeUtf(packet.command, 16);
        buffer.writeUtf(packet.script == null ? "" : packet.script, 300000);
    }

    public static SceneTimelinePacket decode(FriendlyByteBuf buffer) {
        return new SceneTimelinePacket(buffer.readVarInt(), buffer.readUtf(16), buffer.readUtf(300000));
    }

    public static void handle(SceneTimelinePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null || !COMMANDS.contains(packet.command)) return;

            boolean holdingSlate = player.getMainHandItem().is(ModItems.DIRECTOR_SLATE.get())
                    || player.getOffhandItem().is(ModItems.DIRECTOR_SLATE.get());
            boolean holdingEditor = player.getMainHandItem().is(ModItems.NPC_EDITOR.get())
                    || player.getOffhandItem().is(ModItems.NPC_EDITOR.get());
            if (!holdingSlate && !holdingEditor) return;

            Entity selected = player.serverLevel().getEntity(packet.entityId);
            if (!(selected instanceof StudioNpcEntity selectedNpc)
                    || player.distanceToSqr(selected) > 24.0D * 24.0D) return;

            List<StudioNpcEntity> actors = player.serverLevel().getEntitiesOfClass(
                    StudioNpcEntity.class,
                    player.getBoundingBox().inflate(24.0D),
                    actor -> actor.isAlive() && actor.distanceToSqr(player) <= 24.0D * 24.0D
            );
            if (actors.isEmpty()) return;

            boolean stopCommand = packet.command.equals("stop") || packet.command.equals("stop_one");
            if (!stopCommand && !StudioNpcEntity.isValidSceneTimeline(packet.script)) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Не понял текст сценария. Напиши обычную фразу: «через 2 секунды помашет рукой»."), true);
                return;
            }

            if (packet.command.equals("save_one")) {
                selectedNpc.setSceneTimeline(packet.script);
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Личный сценарий сохранён: " + selectedNpc.getDisplayNameText()), true);
                return;
            }
            if (packet.command.equals("play_one")) {
                selectedNpc.setSceneTimeline(packet.script);
                selectedNpc.setSceneTimelineDestination(player.position());
                boolean started = selectedNpc.startSceneTimeline();
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        started ? "Личный сценарий запущен: " + selectedNpc.getDisplayNameText()
                                : "Не удалось запустить сценарий этого NPC."), true);
                return;
            }
            if (packet.command.equals("stop_one")) {
                selectedNpc.stopSceneTimeline();
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Личный сценарий остановлен: " + selectedNpc.getDisplayNameText()), true);
                return;
            }

            int affected = 0;
            switch (packet.command) {
                case "save" -> {
                    for (StudioNpcEntity actor : actors) {
                        actor.setSceneTimeline(packet.script);
                        affected++;
                    }
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                            "Сценарий сохранён для актёров: " + affected), true);
                }
                case "play" -> {
                    for (StudioNpcEntity actor : actors) {
                        actor.setSceneTimeline(packet.script);
                        actor.setSceneTimelineDestination(player.position());
                        if (actor.startSceneTimeline()) affected++;
                    }
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                            "Синхронный дубль запущен. Актёров: " + affected), true);
                }
                case "stop" -> {
                    for (StudioNpcEntity actor : actors) {
                        actor.stopSceneTimeline();
                        affected++;
                    }
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                            "Таймлайн остановлен у актёров: " + affected), true);
                }
                default -> { }
            }
        });
        context.setPacketHandled(true);
    }
}
