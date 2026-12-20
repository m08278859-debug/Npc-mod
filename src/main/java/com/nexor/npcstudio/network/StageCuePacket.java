package com.nexor.npcstudio.network;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.registry.ModItems;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.level.ClipContext;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

import net.minecraftforge.network.NetworkEvent;

import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;

/** Server-validated actor, vehicle and Minecraft-only combat cues. */
public record StageCuePacket(int entityId, String action) {
    private static final Set<String> ALLOWED = Set.of(
            "pose_idle", "pose_talk", "pose_point", "pose_surprised", "pose_wave", "pose_think", "film_aim", "film_shot",
            "vehicle_board", "vehicle_drive_to_look", "vehicle_stop", "vehicle_exit",
            "group_hold", "group_release", "group_face", "group_gather",
            "group_pose_idle", "group_pose_talk", "group_pose_wave", "group_pose_surprised",
            "group_mark_position", "group_return_to_mark",
            "hold", "release", "face_director", "walk_to_director", "clap", "marker",
            "mark_position", "return_to_mark", "take_start", "take_end"
    );

    public static void encode(StageCuePacket packet, net.minecraft.network.FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
        buffer.writeUtf(packet.action, 32);
    }

    public static StageCuePacket decode(net.minecraft.network.FriendlyByteBuf buffer) {
        return new StageCuePacket(buffer.readVarInt(), buffer.readUtf(32));
    }


    private static void playFilmShot(ServerPlayer director, StudioNpcEntity npc) {
        if (!npc.consumeCinematicShotCooldown()) {
            director.displayClientMessage(net.minecraft.network.chat.Component.literal("Перезарядка: подожди немного."), true);
            return;
        }

        // The director's crosshair determines the in-game shot direction.
        npc.setStagePose("recoil");
        Vec3 direction = director.getLookAngle().normalize();
        Vec3 muzzle = npc.getEyePosition().add(direction.scale(0.55D)).add(0.0D, -0.18D, 0.0D);
        ServerLevel serverLevel = (ServerLevel) npc.level();
        serverLevel.playSound(null, npc.blockPosition(), SoundEvents.CROSSBOW_SHOOT,
                SoundSource.PLAYERS, 0.8F, 0.9F + npc.getRandom().nextFloat() * 0.2F);
        serverLevel.sendParticles(ParticleTypes.FLASH, muzzle.x, muzzle.y, muzzle.z,
                1, 0.02D, 0.02D, 0.02D, 0.0D);
        serverLevel.sendParticles(ParticleTypes.SMOKE, muzzle.x, muzzle.y, muzzle.z,
                5, 0.04D, 0.04D, 0.04D, 0.01D);

        Vec3 rayEnd = muzzle.add(direction.scale(24.0D));
        HitResult blockResult = serverLevel.clip(new ClipContext(muzzle, rayEnd,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, npc));
        double maxDistanceSqr = blockResult.getType() == HitResult.Type.BLOCK
                ? muzzle.distanceToSqr(blockResult.getLocation()) : 24.0D * 24.0D;

        EntityHitResult entityResult = ProjectileUtil.getEntityHitResult(
                npc, muzzle, rayEnd,
                npc.getBoundingBox().expandTowards(direction.scale(24.0D)).inflate(1.0D),
                target -> target instanceof LivingEntity living
                        && target != npc && target != director
                        && !(target instanceof StudioNpcEntity)
                        && target.isAlive()
                        && (!(living instanceof Player targetPlayer)
                            || (!targetPlayer.isCreative() && !targetPlayer.isSpectator())),
                maxDistanceSqr
        );

        if (entityResult != null
                && entityResult.getLocation().distanceToSqr(muzzle) <= maxDistanceSqr) {
            LivingEntity target = (LivingEntity) entityResult.getEntity();
            boolean damaged = target.hurt(npc.damageSources().mobAttack(npc), 6.0F);
            if (damaged) {
                target.knockback(0.28D, -direction.x, -direction.z);
                Vec3 point = entityResult.getLocation();
                serverLevel.sendParticles(ParticleTypes.CRIT, point.x, point.y, point.z,
                        9, 0.08D, 0.08D, 0.08D, 0.02D);
                serverLevel.sendParticles(ParticleTypes.SMOKE, point.x, point.y, point.z,
                        4, 0.06D, 0.06D, 0.06D, 0.01D);
                director.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "Попадание: цель получила 6 единиц игрового урона."), true);
            }
        } else if (blockResult.getType() == HitResult.Type.BLOCK
                && blockResult instanceof BlockHitResult blockHit) {
            Vec3 point = blockHit.getLocation();
            serverLevel.sendParticles(ParticleTypes.CRIT, point.x, point.y, point.z,
                    8, 0.08D, 0.08D, 0.08D, 0.02D);
            serverLevel.sendParticles(ParticleTypes.SMOKE, point.x, point.y, point.z,
                    4, 0.06D, 0.06D, 0.06D, 0.01D);
        }
    }

    private static void boardNearestModVehicle(ServerPlayer player, StudioNpcEntity npc) {
        if (npc.isPassenger()) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("Персонаж уже находится в транспорте."), true);
            return;
        }
        Entity vehicle = player.serverLevel().getEntities(npc, npc.getBoundingBox().inflate(12.0D),
                        candidate -> isLikelyModVehicle(candidate, npc) && candidate.isAlive()
                                && !candidate.isPassenger() && candidate.getPassengers().isEmpty())
                .stream().min(java.util.Comparator.comparingDouble(npc::distanceToSqr)).orElse(null);
        if (vehicle == null || !npc.startRiding(vehicle, true)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "Рядом нет транспорта, который разрешает посадку NPC. У некоторых модов водитель поддерживает только игрока."), true);
            return;
        }
        npc.setStagePose("idle");
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                "Персонаж сел в транспорт. Для движения укажи точку прицелом."), true);
    }

    private static boolean isLikelyModVehicle(Entity entity, StudioNpcEntity npc) {
        if (entity instanceof StudioNpcEntity || entity instanceof net.minecraft.world.entity.LivingEntity
                || entity instanceof net.minecraft.world.entity.item.ItemEntity
                || entity instanceof net.minecraft.world.entity.projectile.Projectile) return false;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        if (id == null || id.getNamespace().equals("minecraft")) return false;
        Set<String> connectedMods = npc.getConnectedModIds();
        if (!connectedMods.isEmpty() && !connectedMods.contains(id.getNamespace())) return false;
        String path = id.getPath().toLowerCase(java.util.Locale.ROOT);
        return path.contains("car") || path.contains("vehicle") || path.contains("jeep")
                || path.contains("truck") || path.contains("bus") || path.contains("bike")
                || path.contains("motor") || path.contains("van") || path.contains("plane")
                || path.contains("aircraft") || path.contains("tractor") || path.contains("racing")
                || path.contains("sedan") || path.contains("suv");
    }

    private static void driveVehicleToLook(ServerPlayer player, StudioNpcEntity npc) {
        if (!npc.isPassenger() || npc.getVehicle() == null) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal("Сначала посади NPC в машину."), true);
            return;
        }
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(32.0D));
        HitResult hit = player.serverLevel().clip(new ClipContext(start, end,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        Vec3 destination = hit.getType() == HitResult.Type.BLOCK
                ? hit.getLocation() : end;
        if (npc.startVehicleDriveTo(destination)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "Команда движения передана. Универсальное управление зависит от физики конкретного мода транспорта."), true);
        }
    }


    private static void applyGroupCue(ServerPlayer director, String action) {
        var actors = director.serverLevel().getEntitiesOfClass(
                StudioNpcEntity.class,
                director.getBoundingBox().inflate(24.0D),
                actor -> actor.isAlive() && actor.distanceToSqr(director) <= 24.0D * 24.0D
        );

        int affected = 0;
        for (StudioNpcEntity actor : actors) {
            switch (action) {
                case "group_hold" -> {
                    actor.setStagePose("idle");
                    actor.setStageLocked(true);
                }
                case "group_release" -> actor.setStageLocked(false);
                case "group_face" -> {
                    actor.setStageLocked(false);
                    actor.lookAt(EntityAnchorArgument.Anchor.EYES, director.getEyePosition());
                }
                case "group_gather" -> {
                    actor.setStageLocked(false);
                    actor.setStagePose("walk");
                    actor.getNavigation().moveTo(director, 0.9D);
                }
                case "group_pose_idle" -> actor.setStagePose("idle");
                case "group_pose_talk" -> actor.setStagePose("talk");
                case "group_pose_wave" -> actor.setStagePose("wave");
                case "group_pose_surprised" -> actor.setStagePose("surprised");
                case "group_mark_position" -> {
                    actor.saveSceneMark();
                    director.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            actor.getX(), actor.getY() + 1.4D, actor.getZ(),
                            5, 0.25D, 0.35D, 0.25D, 0.0D);
                }
                case "group_return_to_mark" -> actor.returnToSceneMark();
                default -> { }
            }
            affected++;
        }

        String message = switch (action) {
            case "group_hold" -> "Группа остановлена: ";
            case "group_release" -> "Группа освобождена: ";
            case "group_face" -> "Группа повернулась к режиссёру: ";
            case "group_gather" -> "Актёры собираются у режиссёра: ";
            case "group_pose_idle", "group_pose_talk", "group_pose_wave", "group_pose_surprised" -> "Поза назначена актёрам: ";
            case "group_mark_position" -> "Метки сохранены актёрам: ";
            case "group_return_to_mark" -> "Актёры возвращаются на метки: ";
            default -> "Групповая команда: ";
        };
        director.displayClientMessage(
                net.minecraft.network.chat.Component.literal(message + affected), true);
    }

    private static void startTake(ServerPlayer player) {
        var data = player.getPersistentData();
        if (data.getBoolean("NexorFilmTakeActive")) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "Дубль уже идёт. Заверши его перед следующим."), true);
            return;
        }
        int takeNumber = data.getInt("NexorFilmTakeNumber") + 1;
        data.putInt("NexorFilmTakeNumber", takeNumber);
        data.putLong("NexorFilmTakeStart", player.serverLevel().getGameTime());
        data.putBoolean("NexorFilmTakeActive", true);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.WOODEN_BUTTON_CLICK_ON,
                SoundSource.PLAYERS, 1.0F, 0.72F);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                "Дубль №" + takeNumber + " начат. Это счётчик дублей, не запись видео."), false);
    }

    private static void endTake(ServerPlayer player) {
        var data = player.getPersistentData();
        if (!data.getBoolean("NexorFilmTakeActive")) {
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "Сначала начни дубль."), true);
            return;
        }
        long elapsed = Math.max(0L, player.serverLevel().getGameTime() - data.getLong("NexorFilmTakeStart"));
        int takeNumber = data.getInt("NexorFilmTakeNumber");
        data.putBoolean("NexorFilmTakeActive", false);
        player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.WOODEN_BUTTON_CLICK_ON,
                SoundSource.PLAYERS, 1.0F, 0.92F);
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                "Дубль №" + takeNumber + " завершён · " +
                        String.format(Locale.ROOT, "%.1f", elapsed / 20.0D) + " сек. игрового времени."), false);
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

            if (packet.action.startsWith("group_")) {
                applyGroupCue(player, packet.action);
                return;
            }

            switch (packet.action) {
                case "pose_idle" -> npc.setStagePose("idle");
                case "pose_talk" -> npc.setStagePose("talk");
                case "pose_point" -> npc.setStagePose("point");
                case "pose_surprised" -> npc.setStagePose("surprised");
                case "pose_wave" -> npc.setStagePose("wave");
                case "pose_think" -> npc.setStagePose("think");
                case "film_aim" -> npc.setStagePose("aim");
                case "film_shot" -> playFilmShot(player, npc);
                case "vehicle_board" -> boardNearestModVehicle(player, npc);
                case "vehicle_drive_to_look" -> driveVehicleToLook(player, npc);
                case "vehicle_stop" -> npc.stopVehicleDrive();
                case "vehicle_exit" -> {
                    npc.stopVehicleDrive();
                    if (npc.isPassenger()) npc.stopRiding();
                }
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
                case "mark_position" -> {
                    npc.saveSceneMark();
                    player.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            npc.getX(), npc.getY() + 1.4D, npc.getZ(), 8, 0.35D, 0.45D, 0.35D, 0.0D);
                    player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                            "Сценическая метка сохранена для " + npc.getDisplayNameText()), true);
                }
                case "return_to_mark" -> player.displayClientMessage(
                        net.minecraft.network.chat.Component.literal(npc.returnToSceneMark()
                                ? "Актёр возвращается на свою метку."
                                : "У этого актёра ещё нет сохранённой метки."), true);
                case "take_start" -> startTake(player);
                case "take_end" -> endTake(player);
                case "marker" -> player.serverLevel().sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        npc.getX(), npc.getY() + 1.4D, npc.getZ(), 8, 0.35D, 0.45D, 0.35D, 0.0D);
                default -> { }
            }
        });
        context.setPacketHandled(true);
    }
}
