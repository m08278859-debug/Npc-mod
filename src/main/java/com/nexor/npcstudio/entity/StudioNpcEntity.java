package com.nexor.npcstudio.entity;

import com.nexor.npcstudio.behavior.BehaviorMode;
import com.nexor.npcstudio.behavior.NpcBehaviorEngine;
import com.nexor.npcstudio.behavior.NpcScheduleEngine;
import com.nexor.npcstudio.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.Comparator;
import java.util.EnumSet;

public class StudioNpcEntity extends PathfinderMob {
    private static final String DEFAULT_TEXTURE = "minecraft:textures/entity/villager/villager.png";
    private static final EntityDataAccessor<String> DISPLAY_NAME =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> TASK =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SCHEDULE =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SCENARIO =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> TEXTURE =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);

    private BehaviorMode behaviorMode = BehaviorMode.WANDER;

    public StudioNpcEntity(EntityType<? extends PathfinderMob> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, 4.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    public static void registerAttributes(net.minecraftforge.event.entity.EntityAttributeCreationEvent event) {
        event.put(ModEntities.STUDIO_NPC.get(), createAttributes().build());
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        entityData.define(DISPLAY_NAME, "NPC");
        entityData.define(TASK, "");
        entityData.define(SCHEDULE, "");
        entityData.define(SCENARIO, "");
        entityData.define(TEXTURE, DEFAULT_TEXTURE);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AttackHostilesGoal(this));
        goalSelector.addGoal(2, new FollowPlayerGoal(this));
        goalSelector.addGoal(3, new OpenWoodenDoorsGoal(this));
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(5, new RandomLookAroundGoal(this));
        goalSelector.addGoal(6, new ControlledWanderGoal(this, 0.8D));
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide && tickCount % 20 == 0) {
            BehaviorMode scheduledMode = NpcScheduleEngine.resolve(getSchedule(), level().getDayTime());
            behaviorMode = scheduledMode != null ? scheduledMode : NpcBehaviorEngine.interpret(getTask());
        }
    }

    public void setProfile(String name, String task, String schedule, String scenario, String texture) {
        setDisplayName(name);
        setTask(task);
        entityData.set(SCHEDULE, clean(schedule, 128, ""));
        entityData.set(SCENARIO, clean(scenario, 2048, ""));
        setTexturePath(texture);
    }

    public void setDisplayName(String value) {
        String safe = clean(value, 48, "NPC");
        entityData.set(DISPLAY_NAME, safe);
        setCustomName(Component.literal(safe));
        setCustomNameVisible(true);
    }

    public String getDisplayNameText() { return entityData.get(DISPLAY_NAME); }

    public void setTask(String value) {
        String safe = clean(value, 512, "");
        entityData.set(TASK, safe);
        behaviorMode = NpcBehaviorEngine.interpret(safe);
    }

    public String getTask() { return entityData.get(TASK); }
    public String getSchedule() { return entityData.get(SCHEDULE); }
    public String getScenario() { return entityData.get(SCENARIO); }

    public boolean shouldAttackHostiles() {
        return NpcBehaviorEngine.shouldAttackHostiles(getTask());
    }

    public boolean shouldOpenWoodenDoors() {
        return NpcBehaviorEngine.shouldOpenWoodenDoors(getTask());
    }

    public boolean canAttack(Monster target) {
        return target != null && target.isAlive()
                && NpcBehaviorEngine.matchesHostileTarget(getTask(), target);
    }

    public void setTexturePath(String value) {
        ResourceLocation id = ResourceLocation.tryParse(value == null ? "" : value.trim());
        if (id == null || !id.getPath().startsWith("textures/") || !id.getPath().endsWith(".png")) {
            id = ResourceLocation.tryParse(DEFAULT_TEXTURE);
        }
        entityData.set(TEXTURE, id == null ? DEFAULT_TEXTURE : id.toString());
    }

    public String getTexturePath() { return entityData.get(TEXTURE); }

    public ResourceLocation getTextureLocation() {
        ResourceLocation id = ResourceLocation.tryParse(getTexturePath());
        return id == null ? ResourceLocation.tryParse(DEFAULT_TEXTURE) : id;
    }

    public BehaviorMode getBehaviorMode() { return behaviorMode; }

    private static String clean(String value, int max, String fallback) {
        if (value == null) return fallback;
        String result = value.replaceAll("[\\p{Cntrl}&&[^\\n\\t]]", "").trim();
        return result.length() > max ? result.substring(0, max) : result;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("NexorDisplayName", getDisplayNameText());
        tag.putString("NexorTask", getTask());
        tag.putString("NexorSchedule", getSchedule());
        tag.putString("NexorScenario", getScenario());
        tag.putString("NexorTexture", getTexturePath());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setProfile(tag.getString("NexorDisplayName"), tag.getString("NexorTask"),
                tag.getString("NexorSchedule"), tag.getString("NexorScenario"), tag.getString("NexorTexture"));
    }

    private static final class AttackHostilesGoal extends Goal {
        private final StudioNpcEntity npc;
        private Monster target;
        private int attackCooldown;

        private AttackHostilesGoal(StudioNpcEntity npc) {
            this.npc = npc;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            if (!npc.shouldAttackHostiles()) return false;
            target = npc.level().getEntitiesOfClass(Monster.class, npc.getBoundingBox().inflate(16.0D),
                            npc::canAttack)
                    .stream()
                    .min(Comparator.comparingDouble(mob -> npc.distanceToSqr(mob)))
                    .orElse(null);
            return target != null;
        }

        @Override
        public boolean canContinueToUse() {
            return npc.shouldAttackHostiles() && npc.canAttack(target)
                    && npc.distanceToSqr(target) < 256.0D;
        }

        @Override
        public void start() {
            attackCooldown = 0;
        }

        @Override
        public void tick() {
            if (target == null) return;
            npc.getLookControl().setLookAt(target, 30.0F, 30.0F);
            double distance = npc.distanceToSqr(target);
            if (distance > 3.2D) {
                npc.getNavigation().moveTo(target, 1.1D);
            } else {
                npc.getNavigation().stop();
                if (attackCooldown > 0) attackCooldown--;
                if (attackCooldown <= 0 && npc.hasLineOfSight(target)) {
                    npc.swing(InteractionHand.MAIN_HAND);
                    npc.doHurtTarget(target);
                    attackCooldown = 20;
                }
            }
        }

        @Override
        public void stop() {
            target = null;
            npc.getNavigation().stop();
        }
    }

    private static final class OpenWoodenDoorsGoal extends Goal {
        private final StudioNpcEntity npc;

        private OpenWoodenDoorsGoal(StudioNpcEntity npc) {
            this.npc = npc;
        }

        @Override
        public boolean canUse() {
            return npc.shouldOpenWoodenDoors();
        }

        @Override
        public boolean canContinueToUse() {
            return npc.shouldOpenWoodenDoors();
        }

        @Override
        public void tick() {
            if (npc.tickCount % 10 != 0) return;
            BlockPos origin = npc.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(
                    origin.offset(-1, -1, -1), origin.offset(1, 1, 1))) {
                BlockState state = npc.level().getBlockState(pos);
                if (!(state.getBlock() instanceof DoorBlock door)
                        || !state.is(BlockTags.WOODEN_DOORS)
                        || state.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER
                        || door.isOpen(state)
                        || npc.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 4.0D) {
                    continue;
                }
                door.setOpen(npc, npc.level(), state, pos, true);
            }
        }
    }

    private static final class FollowPlayerGoal extends Goal {
        private final StudioNpcEntity npc;
        private Player target;

        private FollowPlayerGoal(StudioNpcEntity npc) {
            this.npc = npc;
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            if (npc.behaviorMode != BehaviorMode.FOLLOW) return false;
            target = npc.level().getNearestPlayer(npc, 16.0D);
            return target != null && target.isAlive() && !target.isSpectator();
        }

        @Override
        public boolean canContinueToUse() {
            return npc.behaviorMode == BehaviorMode.FOLLOW && target != null && target.isAlive()
                    && npc.distanceToSqr(target) > 2.25D && npc.distanceToSqr(target) < 400.0D;
        }

        @Override
        public void tick() {
            if (target != null) npc.getNavigation().moveTo(target, 1.05D);
        }

        @Override
        public void stop() {
            target = null;
            npc.getNavigation().stop();
        }
    }

    private static final class ControlledWanderGoal extends WaterAvoidingRandomStrollGoal {
        private final StudioNpcEntity npc;

        private ControlledWanderGoal(StudioNpcEntity npc, double speed) {
            super(npc, speed);
            this.npc = npc;
        }

        @Override
        public boolean canUse() {
            return npc.behaviorMode == BehaviorMode.WANDER && super.canUse();
        }

        @Override
        public boolean canContinueToUse() {
            return npc.behaviorMode == BehaviorMode.WANDER && super.canContinueToUse();
        }
    }
}
