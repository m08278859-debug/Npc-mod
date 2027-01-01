package com.nexor.npcstudio.entity;

import com.nexor.npcstudio.behavior.BehaviorMode;
import com.nexor.npcstudio.behavior.NpcBehaviorEngine;
import com.nexor.npcstudio.behavior.NpcScheduleEngine;
import com.nexor.npcstudio.client.NpcInteractionScreen;
import com.nexor.npcstudio.registry.ModEntities;
import com.nexor.npcstudio.registry.ModItems;
import com.nexor.npcstudio.trade.NpcTradeOffer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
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
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StudioNpcEntity extends PathfinderMob {
    private static final String DEFAULT_TEXTURE = "minecraft:textures/entity/player/wide/steve.png";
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
    private static final EntityDataAccessor<String> ROLE =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> DIALOGUE =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> TRADES =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> TRADE_PREVIEW =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> TRADE_EDITOR_DATA =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> STAGE_POSE =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> STAGE_LOCKED =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<String> SCENE_TIMELINE =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SPEECH_TEXT =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> CONNECTED_MODS =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> VANILLA_APPEARANCE =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> CAMERA_MARKS =
            SynchedEntityData.defineId(StudioNpcEntity.class, EntityDataSerializers.STRING);
    private static final Set<String> TIMELINE_ACTIONS = Set.of(
            "pose_idle", "pose_talk", "pose_point", "pose_surprised", "pose_wave", "pose_think",
            "pose_angry", "pose_sad", "pose_laugh", "pose_nod", "pose_shrug", "pose_hands_up",
            "hold", "release", "clap", "marker", "jump", "walk_to_director",
            "mark_position", "return_to_mark", "face_camera", "cut"
    );

    private static final Pattern TIMELINE_RELATIVE_TIME = Pattern.compile(
            "через\\s+(\\d+)\\s*(секунд[а-я]*|сек\\.?|с\\b|минут[а-я]*|мин\\.?|час[а-я]*|ч\\.?)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TIMELINE_CONVERSATION = Pattern.compile(
            "(?iu)(?:разговаривает|разговаривают|общается|общаются|беседует|беседуют|поговорить|разговаривай|общаться)\\s+(?:с|со)\\s+(.+?)\\s+(?:в течение\\s+)?(\\d+)\\s*(секунд[а-я]*|сек\\.?|с\\b|минут[а-я]*|мин\\.?|час[а-я]*|ч\\.?)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TIMELINE_NAMED_SPEECH = Pattern.compile(
            "(?iu)^(.+?)\\s+(?:говорит|отвечает|произносит|кричит|шепчет)\\s*[:：]\\s*(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TIMELINE_NAMED_CONVERSATION = Pattern.compile(
            "(?iu)^(.+?)\\s+(?:разговаривает|общается|беседует)\\s+(?:с|со)\\s+(.+?)\\s+(?:в течение\\s+)?(\\d+)\\s*(секунд[а-я]*|сек\\.?|с\\b|минут[а-я]*|мин\\.?|час[а-я]*|ч\\.?)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TIMELINE_NAMED_APPROACH = Pattern.compile(
            "(?iu)^(.+?)\\s+(?:подходит к|идёт к|идет к|направляется к|следует за)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TIMELINE_NAMED_LOOK = Pattern.compile(
            "(?iu)^(.+?)\\s+(?:смотрит на|смотрит к|поворачивается к|оборачивается к)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TIMELINE_DIRECTED_SPEECH = Pattern.compile(
            "(?iu)^(?:говорит|обращается\\s+к|кричит|шепчет)\\s+(.+?)\\s*[:：]\\s*(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TIMELINE_LOOK_AT = Pattern.compile(
            "(?iu)^(?:смотрит|посмотри|повернись|обернись)\\s+(?:на|к)\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TIMELINE_DURATION = Pattern.compile(
            "(?iu)\\s+(?:на\\s+|в течение\\s+)?(\\d+)\\s*(секунд[а-я]*|сек\\.?|с\\b|минут[а-я]*|мин\\.?|час[а-я]*|ч\\.?)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    private static final Pattern TIMELINE_SPLIT = Pattern.compile(
            "(?<=[.!?])\\s+|[;\\n]+|,\\s*(?=через\\s|затем\\b|потом\\b|после этого\\b|далее\\b)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    // Up to 30 offers, each represented by two payment slots and one result slot.
    private final SimpleContainer tradeContainer = new SimpleContainer(90) {
        @Override
        public void setChanged() {
            super.setChanged();
            if (!StudioNpcEntity.this.level().isClientSide
                    && StudioNpcEntity.this.level().hasChunkAt(StudioNpcEntity.this.blockPosition())) {
                StudioNpcEntity.this.level().getChunkAt(StudioNpcEntity.this.blockPosition()).setUnsaved(true);
                StudioNpcEntity.this.syncTradePreview();
            }
        }
    };

    private BehaviorMode behaviorMode = BehaviorMode.WANDER;
    private Vec3 stageVehicleTarget;
    private boolean stageVehicleDriving;
    private long lastCinematicShotGameTime = -100L;
    private int speechTicksRemaining;
    private boolean sceneTimelineActive;
    private long sceneTimelineStartGameTime;
    private int sceneTimelineIndex;
    private List<TimelineCue> sceneTimelineCues = List.of();
    private Vec3 sceneTimelineDestination;
    private Vec3 sceneMarkPosition;
    private int conversationPartnerId = -1;
    private int conversationRemainingTicks;
    private int conversationBeatTicks;
    private int conversationTurn;
    private boolean conversationLeader;

    private static final String[] CONVERSATION_LEAD_LINES = {
            "Нужно обсудить наш план.", "У меня появилась одна идея.",
            "Как думаешь, что нам делать дальше?", "Я хотел кое-что уточнить.",
            "Кажется, мы забыли одну важную деталь.", "Давай попробуем другой вариант.",
            "Хорошо, тогда договорились.", "Мне кажется, всё получится.",
            "Есть ещё один вопрос.", "Давай сначала всё проверим."
    };
    private static final String[] CONVERSATION_REPLY_LINES = {
            "Я слушаю, продолжай.", "Звучит интересно.", "Думаю, это хорошая мысль.",
            "Согласен, так будет лучше.", "Давай проверим на месте.",
            "Я как раз хотел предложить то же самое.", "Хорошо, я понял.",
            "Тогда решено.", "Не уверен, но можем попробовать.",
            "Отлично, приступим."
    };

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
        entityData.define(ROLE, "actor");
        entityData.define(DIALOGUE, "");
        entityData.define(TRADES, "");
        entityData.define(TRADE_PREVIEW, "");
        entityData.define(TRADE_EDITOR_DATA, "");
        entityData.define(STAGE_POSE, "idle");
        entityData.define(STAGE_LOCKED, false);
        entityData.define(SCENE_TIMELINE, "");
        entityData.define(SPEECH_TEXT, "");
        entityData.define(CONNECTED_MODS, "");
        entityData.define(VANILLA_APPEARANCE, "");
        entityData.define(CAMERA_MARKS, ";;;;");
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
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.getItemInHand(hand).is(ModItems.NPC_EDITOR.get())) return InteractionResult.PASS;
        if (level().isClientSide) {
            net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                    () -> () -> NpcInteractionScreen.open(this));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            tickStageVehicleDriver();
            tickSceneTimeline();
            tickConversation();
            tickSpeechBubble();
        }
        if (!level().isClientSide && tickCount % 20 == 0) {
            BehaviorMode scheduledMode = NpcScheduleEngine.resolve(getSchedule(), level().getDayTime());
            behaviorMode = scheduledMode != null ? scheduledMode : NpcBehaviorEngine.interpret(getTask());
        }
    }

    public void setProfile(String name, String task, String schedule, String scenario, String texture,
                           String role, String dialogue, String trades) {
        setDisplayName(name);
        setTask(task);
        entityData.set(SCHEDULE, clean(schedule, 128, ""));
        entityData.set(SCENARIO, clean(scenario, 2048, ""));
        setTexturePath(texture);
        setRole(role);
        entityData.set(DIALOGUE, clean(dialogue, 1024, ""));
        String safeTrades = clean(trades, 16384, "");
        entityData.set(TRADES, safeTrades);
        tradeContainer.clearContent();
        List<NpcTradeOffer> parsedOffers = NpcTradeOffer.parseAll(safeTrades);
        for (int i = 0; i < Math.min(30, parsedOffers.size()); i++) {
            NpcTradeOffer offer = parsedOffers.get(i);
            tradeContainer.setItem(i * 3, offer.paymentOne().copy());
            tradeContainer.setItem(i * 3 + 1, offer.paymentTwo().copy());
            tradeContainer.setItem(i * 3 + 2, offer.result().copy());
        }
        syncTradePreview();
    }

    public void setProfile(String name, String task, String schedule, String scenario, String texture) {
        setProfile(name, task, schedule, scenario, texture, "actor", "", "");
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

    public void setRole(String value) {
        String safe = clean(value, 32, "actor");
        entityData.set(ROLE, safe.isBlank() ? "actor" : safe);
    }
    public String getRole() { return entityData.get(ROLE); }

    /** Empty means the built-in NEXOR actor model; otherwise a vanilla mob is rendered as a visual disguise. */
    public String getVanillaAppearance() { return entityData.get(VANILLA_APPEARANCE); }

    public void setVanillaAppearance(String value) {
        String raw = value == null ? "" : value.trim();
        if (raw.isEmpty()) {
            entityData.set(VANILLA_APPEARANCE, "");
            refreshDimensions();
            return;
        }
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null || !"minecraft".equals(id.getNamespace())) return;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        if (type == null || type.getCategory() == MobCategory.MISC) return;
        entityData.set(VANILLA_APPEARANCE, id.toString());
        refreshDimensions();
    }

    public EntityType<?> getVanillaAppearanceType() {
        ResourceLocation id = ResourceLocation.tryParse(getVanillaAppearance());
        if (id == null || !"minecraft".equals(id.getNamespace())) return null;
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
        return type != null && type.getCategory() != MobCategory.MISC ? type : null;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose) {
        EntityType<?> disguise = getVanillaAppearanceType();
        return disguise == null ? super.getDimensions(pose) : disguise.getDimensions();
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (VANILLA_APPEARANCE.equals(key)) refreshDimensions();
    }

    /** Namespaces explicitly linked to this actor through the in-game mod browser. */
    public Set<String> getConnectedModIds() {
        Set<String> result = new LinkedHashSet<>();
        String stored = entityData.get(CONNECTED_MODS);
        if (stored == null || stored.isBlank()) return result;
        for (String value : stored.split(";")) {
            String namespace = value.trim();
            if (namespace.matches("[a-z0-9_.-]{1,64}")) result.add(namespace);
        }
        return result;
    }

    public boolean isModConnected(String namespace) {
        return namespace != null && getConnectedModIds().contains(namespace);
    }

    public void setModConnected(String namespace, boolean connected) {
        if (namespace == null || !namespace.matches("[a-z0-9_.-]{1,64}")) return;
        Set<String> namespaces = getConnectedModIds();
        if (connected) namespaces.add(namespace);
        else namespaces.remove(namespace);
        if (namespaces.size() > 64) return;
        entityData.set(CONNECTED_MODS, String.join(";", namespaces));
        if (!level().isClientSide && level().hasChunkAt(blockPosition())) {
            level().getChunkAt(blockPosition()).setUnsaved(true);
        }
    }

    public String getDialogue() { return entityData.get(DIALOGUE); }
    public String getTradesText() { return entityData.get(TRADES); }
    public String getTradeEditorData() { return entityData.get(TRADE_EDITOR_DATA); }
    public SimpleContainer getTradeContainer() { return tradeContainer; }

    public String getStagePose() { return entityData.get(STAGE_POSE); }
    public void setStagePose(String value) {
        String pose = switch (value == null ? "" : value) {
            case "talk", "point", "surprised", "wave", "think", "walk", "aim", "recoil",
                    "angry", "sad", "laugh", "nod", "shrug", "hands_up" -> value;
            default -> "idle";
        };
        entityData.set(STAGE_POSE, pose);
    }
    public boolean isStageLocked() { return entityData.get(STAGE_LOCKED); }
    public void setStageLocked(boolean locked) {
        entityData.set(STAGE_LOCKED, locked);
        setNoAi(locked);
        if (locked) getNavigation().stop();
    }

    /** Stores this actor's blocking position for repeatable takes. */
    public boolean saveSceneMark() {
        if (level().isClientSide) return false;
        sceneMarkPosition = position();
        if (level().hasChunkAt(blockPosition())) {
            level().getChunkAt(blockPosition()).setUnsaved(true);
        }
        return true;
    }

    /** Sends this actor back to its saved blocking mark. */
    public boolean returnToSceneMark() {
        if (level().isClientSide || sceneMarkPosition == null) return false;
        setStageLocked(false);
        setStagePose("walk");
        return getNavigation().moveTo(sceneMarkPosition.x, sceneMarkPosition.y,
                sceneMarkPosition.z, 0.9D);
    }

    public boolean hasSceneMark() {
        return sceneMarkPosition != null;
    }

    /** Returns one shared camera bookmark as x,y,z,yaw,pitch or an empty string. */
    public String getCameraMarkData(int slot) {
        if (slot < 0 || slot >= 5) return "";
        String[] entries = entityData.get(CAMERA_MARKS).split(";", -1);
        return entries.length > slot ? entries[slot] : "";
    }

    /** Stores a shot mark in synced entity data so it is saved with the world and shared with trackers. */
    public boolean setCameraMark(int slot, double x, double y, double z, float yaw, float pitch) {
        if (level().isClientSide || slot < 0 || slot >= 5
                || !Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                || !Float.isFinite(yaw) || !Float.isFinite(pitch)
                || Math.abs(x) > 29_999_984.0D || Math.abs(z) > 29_999_984.0D
                || y < level().getMinBuildHeight() || y > level().getMaxBuildHeight()) {
            return false;
        }
        String[] entries = entityData.get(CAMERA_MARKS).split(";", -1);
        if (entries.length != 5) entries = new String[]{"", "", "", "", ""};
        entries[slot] = Double.toString(x) + "," + Double.toString(y) + ","
                + Double.toString(z) + "," + Float.toString(yaw) + "," + Float.toString(pitch);
        entityData.set(CAMERA_MARKS, String.join(";", entries));
        markCameraDataDirty();
        return true;
    }

    /** Clears a saved camera mark on the server. */
    public boolean clearCameraMark(int slot) {
        if (level().isClientSide || slot < 0 || slot >= 5) return false;
        String[] entries = entityData.get(CAMERA_MARKS).split(";", -1);
        if (entries.length != 5) entries = new String[]{"", "", "", "", ""};
        entries[slot] = "";
        entityData.set(CAMERA_MARKS, String.join(";", entries));
        markCameraDataDirty();
        return true;
    }

    private void markCameraDataDirty() {
        if (level().hasChunkAt(blockPosition())) {
            level().getChunkAt(blockPosition()).setUnsaved(true);
        }
    }


    /** Starts a generic cinematic driver fallback for rideable mod entities. */
    public boolean startVehicleDriveTo(Vec3 target) {
        if (level().isClientSide || target == null || !isPassenger() || getVehicle() == null) return false;
        stageVehicleTarget = new Vec3(target.x, getVehicle().getY(), target.z);
        stageVehicleDriving = true;
        setStageLocked(false);
        return true;
    }

    public void stopVehicleDrive() {
        stageVehicleDriving = false;
        stageVehicleTarget = null;
        Entity vehicle = getVehicle();
        if (vehicle != null) {
            Vec3 velocity = vehicle.getDeltaMovement();
            vehicle.setDeltaMovement(0.0D, velocity.y, 0.0D);
        }
    }

    private void tickStageVehicleDriver() {
        if (!stageVehicleDriving) return;
        Entity vehicle = getVehicle();
        if (vehicle == null || stageVehicleTarget == null || !vehicle.isAlive()) {
            stopVehicleDrive();
            return;
        }
        Vec3 delta = stageVehicleTarget.subtract(vehicle.position());
        Vec3 flat = new Vec3(delta.x, 0.0D, delta.z);
        double distance = flat.length();
        if (distance < 1.8D) {
            stopVehicleDrive();
            return;
        }
        Vec3 direction = flat.normalize();
        float yaw = (float) (Math.atan2(-direction.x, direction.z) * (180.0D / Math.PI));
        vehicle.setYRot(yaw);
        vehicle.setDeltaMovement(direction.x * 0.18D, vehicle.getDeltaMovement().y,
                direction.z * 0.18D);
    }


    /** Server-side rate limit for theatrical firing commands. */
    public boolean consumeCinematicShotCooldown() {
        long now = level().getGameTime();
        if (now - lastCinematicShotGameTime < 10L) return false;
        lastCinematicShotGameTime = now;
        return true;
    }


    public String getSceneTimeline() {
        return entityData.get(SCENE_TIMELINE);
    }

    /** Current short subtitle line, synchronised from the server to nearby clients. */
    public String getSpeechText() {
        return entityData.get(SPEECH_TEXT);
    }

    private void showSpeechLine(String line) {
        String visible = clean(line, 96, "");
        if (visible.isBlank()) return;
        entityData.set(SPEECH_TEXT, visible);
        speechTicksRemaining = Math.max(60, Math.min(240, visible.length() * 2));
    }

    private void tickSpeechBubble() {
        if (speechTicksRemaining > 0 && --speechTicksRemaining == 0) {
            entityData.set(SPEECH_TEXT, "");
        }
    }

    /** Finds the closest studio actor by display name in the same scene area. */
    private StudioNpcEntity findNearbyNpc(String rawName) {
        if (rawName == null || rawName.isBlank()) return null;
        String requested = rawName.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[.!?,;:：]+$", "");
        return level().getEntitiesOfClass(StudioNpcEntity.class, getBoundingBox().inflate(24.0D),
                        actor -> actor != this && actor.isAlive()
                                && actor.distanceToSqr(this) <= 24.0D * 24.0D)
                .stream()
                .filter(actor -> {
                    String candidate = actor.getDisplayNameText().toLowerCase(Locale.ROOT);
                    return candidate.equals(requested) || requested.startsWith(candidate)
                            || candidate.startsWith(requested);
                })
                .min(Comparator.<StudioNpcEntity>comparingInt(actor ->
                                actor.getDisplayNameText().equalsIgnoreCase(requested) ? 0 : 1)
                        .thenComparingDouble(this::distanceToSqr))
                .orElse(null);
    }

    private static int parseDurationTicks(String amountText, String unitText) {
        try {
            int amount = Integer.parseInt(amountText);
            if (amount < 1) return -1;
            String unit = unitText.toLowerCase(Locale.ROOT);
            int multiplier = unit.startsWith("час") || unit.startsWith("ч") ? 3600
                    : unit.startsWith("мин") ? 60 : 1;
            long ticks = Math.multiplyExact(Math.multiplyExact((long) amount, multiplier), 20L);
            return ticks > 1728000L ? -1 : (int) ticks;
        } catch (ArithmeticException | NumberFormatException exception) {
            return -1;
        }
    }

    private static void broadcastDialogue(StudioNpcEntity speaker, String line) {
        if (!(speaker.level() instanceof ServerLevel serverLevel)) return;
        speaker.showSpeechLine(line);
        Component message = Component.literal(speaker.getDisplayNameText() + ": " + line);
        for (net.minecraft.server.level.ServerPlayer viewer : serverLevel.players()) {
            if (viewer.distanceToSqr(speaker) <= 24.0D * 24.0D) {
                viewer.displayClientMessage(message, false);
            }
        }
    }

    private boolean startConversationWith(String targetName, int durationTicks) {
        if (level().isClientSide || durationTicks < 1 || durationTicks > 1728000) return false;
        StudioNpcEntity partner = findNearbyNpc(targetName);
        if (partner == null) {
            showSpeechLine("Рядом не найден NPC: " + clean(targetName, 32, ""));
            return false;
        }

        clearConversation(false);
        partner.clearConversation(false);
        conversationPartnerId = partner.getId();
        conversationRemainingTicks = durationTicks;
        conversationBeatTicks = 1;
        conversationTurn = 0;
        conversationLeader = true;

        partner.conversationPartnerId = getId();
        partner.conversationRemainingTicks = durationTicks;
        partner.conversationBeatTicks = 0;
        partner.conversationTurn = 0;
        partner.conversationLeader = false;

        if (isStageLocked()) setStageLocked(false);
        if (partner.isStageLocked()) partner.setStageLocked(false);
        getNavigation().stop();
        partner.getNavigation().stop();
        setStagePose("talk");
        partner.setStagePose("talk");
        getLookControl().setLookAt(partner, 30.0F, 30.0F);
        partner.getLookControl().setLookAt(this, 30.0F, 30.0F);
        showSpeechLine("Начинает разговор с " + partner.getDisplayNameText());
        return true;
    }

    private void speakToNpc(String targetName, String line) {
        StudioNpcEntity partner = findNearbyNpc(targetName);
        if (partner == null) {
            showSpeechLine("Не найден NPC: " + clean(targetName, 32, ""));
            return;
        }
        getNavigation().stop();
        partner.getNavigation().stop();
        setStagePose("talk");
        partner.setStagePose("talk");
        getLookControl().setLookAt(partner, 30.0F, 30.0F);
        partner.getLookControl().setLookAt(this, 30.0F, 30.0F);
        broadcastDialogue(this, line);
        partner.showSpeechLine("Слушает " + getDisplayNameText());
    }

    private void tickConversation() {
        if (!conversationLeader || !(level() instanceof ServerLevel serverLevel)) return;
        Entity entity = serverLevel.getEntity(conversationPartnerId);
        if (!(entity instanceof StudioNpcEntity partner) || !partner.isAlive()) {
            clearConversation(false);
            return;
        }
        if (conversationRemainingTicks <= 0) {
            clearConversation(true);
            return;
        }

        getLookControl().setLookAt(partner, 30.0F, 30.0F);
        partner.getLookControl().setLookAt(this, 30.0F, 30.0F);
        if (--conversationBeatTicks <= 0) {
            boolean leaderSpeaks = conversationTurn % 2 == 0;
            StudioNpcEntity speaker = leaderSpeaks ? this : partner;
            String[] lines = leaderSpeaks ? CONVERSATION_LEAD_LINES : CONVERSATION_REPLY_LINES;
            String line = lines[(conversationTurn / 2) % lines.length];
            broadcastDialogue(speaker, line);
            conversationTurn++;
            conversationBeatTicks = 60;
        }
        conversationRemainingTicks--;
        partner.conversationRemainingTicks = conversationRemainingTicks;
        if (conversationRemainingTicks <= 0) {
            clearConversation(true);
        }
    }

    private void clearConversation(boolean resetPose) {
        int previousPartnerId = conversationPartnerId;
        boolean hadConversation = previousPartnerId >= 0;
        conversationPartnerId = -1;
        conversationRemainingTicks = 0;
        conversationBeatTicks = 0;
        conversationTurn = 0;
        conversationLeader = false;

        if (previousPartnerId >= 0 && level() instanceof ServerLevel serverLevel) {
            Entity previous = serverLevel.getEntity(previousPartnerId);
            if (previous instanceof StudioNpcEntity partner
                    && partner.conversationPartnerId == getId()) {
                partner.conversationPartnerId = -1;
                partner.conversationRemainingTicks = 0;
                partner.conversationBeatTicks = 0;
                partner.conversationTurn = 0;
                partner.conversationLeader = false;
                if (resetPose) {
                    if (partner.isStageLocked()) partner.setStageLocked(false);
                    partner.setStagePose("idle");
                    partner.showSpeechLine("Разговор окончен");
                }
            }
        }
        if (resetPose && hadConversation) {
            if (isStageLocked()) setStageLocked(false);
            setStagePose("idle");
            showSpeechLine("Разговор окончен");
        }
    }

    public static boolean isValidSceneTimeline(String script) {
        List<TimelineCue> parsed = parseSceneTimeline(script);
        return parsed != null && !parsed.isEmpty();
    }

    public boolean setSceneTimeline(String script) {
        List<TimelineCue> parsed = parseSceneTimeline(script);
        if (parsed == null) return false;
        List<TimelineCue> sorted = new ArrayList<>(parsed);
        sorted.sort(Comparator.comparingInt(TimelineCue::tick));
        sceneTimelineCues = List.copyOf(sorted);
        sceneTimelineIndex = 0;
        sceneTimelineActive = false;
        // Keep the readable original text so it opens in the editor exactly as written.
        entityData.set(SCENE_TIMELINE, clean(script, 100000, ""));
        if (!level().isClientSide && level().hasChunkAt(blockPosition())) {
            level().getChunkAt(blockPosition()).setUnsaved(true);
        }
        return true;
    }

    public void setSceneTimelineDestination(Vec3 destination) {
        if (!level().isClientSide) sceneTimelineDestination = destination;
    }

    public boolean startSceneTimeline() {
        if (level().isClientSide) return false;
        List<TimelineCue> parsed = parseSceneTimeline(getSceneTimeline());
        if (parsed == null || parsed.isEmpty()) return false;
        List<TimelineCue> sorted = new ArrayList<>(parsed);
        sorted.sort(Comparator.comparingInt(TimelineCue::tick));
        sceneTimelineCues = List.copyOf(sorted);
        sceneTimelineIndex = 0;
        sceneTimelineStartGameTime = level().getGameTime();
        sceneTimelineActive = true;
        setStageLocked(false);
        return true;
    }

    public void stopSceneTimeline() {
        sceneTimelineActive = false;
        sceneTimelineIndex = 0;
        clearConversation(true);
        if (isStageLocked()) setStageLocked(false);
        getNavigation().stop();
    }

    private void tickSceneTimeline() {
        if (!sceneTimelineActive) return;
        long elapsed = level().getGameTime() - sceneTimelineStartGameTime;
        while (sceneTimelineActive && sceneTimelineIndex < sceneTimelineCues.size()
                && sceneTimelineCues.get(sceneTimelineIndex).tick() <= elapsed) {
            applySceneTimelineCue(sceneTimelineCues.get(sceneTimelineIndex).action());
            sceneTimelineIndex++;
        }
        if (sceneTimelineIndex >= sceneTimelineCues.size()) {
            sceneTimelineActive = false;
        }
    }

    private void applySceneTimelineCue(String action) {
        if (action.startsWith("actor_say:")) {
            int separator = action.indexOf('|', "actor_say:".length());
            if (separator > "actor_say:".length()
                    && isThisActorNamed(action.substring("actor_say:".length(), separator))) {
                runNamedDialogue(action.substring(separator + 1));
            }
            return;
        }
        if (action.startsWith("actor_action:")) {
            String[] parts = action.substring("actor_action:".length()).split("\\|", 3);
            if (parts.length >= 2 && isThisActorNamed(parts[0])) {
                applySceneTimelineCue(parts[1]);
            }
            return;
        }
        if (action.startsWith("actor_conversation:")) {
            String[] parts = action.substring("actor_conversation:".length()).split("\\|", 3);
            if (parts.length == 3 && isThisActorNamed(parts[0])) {
                try {
                    int duration = Integer.parseInt(parts[2]);
                    if (!startConversationWith(parts[1], duration)) {
                        showSpeechLine("Не удалось начать разговор с " + clean(parts[1], 32, ""));
                    }
                } catch (NumberFormatException exception) {
                    showSpeechLine("Ошибка длительности разговора");
                }
            }
            return;
        }
        if (action.startsWith("actor_walk_to_director:")) {
            String actorName = action.substring("actor_walk_to_director:".length());
            if (isThisActorNamed(actorName)) {
                setStageLocked(false);
                setStagePose("walk");
                if (sceneTimelineDestination != null) {
                    getNavigation().moveTo(sceneTimelineDestination.x, sceneTimelineDestination.y,
                            sceneTimelineDestination.z, 0.9D);
                }
            }
            return;
        }
        if (action.startsWith("actor_approach:")) {
            int separator = action.indexOf('|', "actor_approach:".length());
            if (separator > "actor_approach:".length()
                    && isThisActorNamed(action.substring("actor_approach:".length(), separator))) {
                runNamedApproach(action.substring(separator + 1));
            }
            return;
        }
        if (action.startsWith("actor_look:")) {
            int separator = action.indexOf('|', "actor_look:".length());
            if (separator > "actor_look:".length()
                    && isThisActorNamed(action.substring("actor_look:".length(), separator))) {
                runNamedLook(action.substring(separator + 1));
            }
            return;
        }
        if (action.startsWith("conversation:")) {
            int separator = action.lastIndexOf(':');
            if (separator > "conversation:".length()) {
                String target = action.substring("conversation:".length(), separator);
                try {
                    int duration = Integer.parseInt(action.substring(separator + 1));
                    if (!startConversationWith(target, duration)) {
                        showSpeechLine("Не удалось начать разговор с " + clean(target, 32, ""));
                    }
                } catch (NumberFormatException exception) {
                    showSpeechLine("Ошибка длительности разговора");
                }
            }
            return;
        }
        if (action.startsWith("say_to:")) {
            int separator = action.indexOf('|', "say_to:".length());
            if (separator > "say_to:".length()) {
                speakToNpc(action.substring("say_to:".length(), separator),
                        action.substring(separator + 1));
            }
            return;
        }
        if (action.startsWith("look_at:")) {
            StudioNpcEntity target = findNearbyNpc(action.substring("look_at:".length()));
            if (target != null) {
                getNavigation().stop();
                getLookControl().setLookAt(target, 30.0F, 30.0F);
            } else {
                showSpeechLine("Не найден NPC для взгляда");
            }
            return;
        }
        if (action.startsWith("say:")) {
            String line = clean(action.substring(4), 240, "");
            if (!line.isBlank() && level() instanceof ServerLevel serverLevel) {
                showSpeechLine(line);
                Component message = Component.literal(getDisplayNameText() + ": " + line);
                for (net.minecraft.server.level.ServerPlayer viewer : serverLevel.players()) {
                    if (viewer.distanceToSqr(this) <= 24.0D * 24.0D) {
                        viewer.displayClientMessage(message, false);
                    }
                }
            }
            setStagePose("talk");
            return;
        }
        switch (action) {
            case "pose_idle" -> setStagePose("idle");
            case "pose_talk" -> setStagePose("talk");
            case "pose_point" -> setStagePose("point");
            case "pose_surprised" -> setStagePose("surprised");
            case "pose_wave" -> setStagePose("wave");
            case "pose_think" -> setStagePose("think");
            case "pose_angry" -> setStagePose("angry");
            case "pose_sad" -> setStagePose("sad");
            case "pose_laugh" -> setStagePose("laugh");
            case "pose_nod" -> setStagePose("nod");
            case "pose_shrug" -> setStagePose("shrug");
            case "pose_hands_up" -> setStagePose("hands_up");
            case "hold" -> {
                setStagePose("idle");
                setStageLocked(true);
            }
            case "release" -> setStageLocked(false);
            case "walk_to_director" -> {
                setStageLocked(false);
                setStagePose("walk");
                if (sceneTimelineDestination != null) {
                    getNavigation().moveTo(sceneTimelineDestination.x, sceneTimelineDestination.y,
                            sceneTimelineDestination.z, 0.9D);
                }
            }
            case "face_camera" -> {
                if (sceneTimelineDestination != null) {
                    getNavigation().stop();
                    getLookControl().setLookAt(sceneTimelineDestination.x,
                            sceneTimelineDestination.y + 1.5D, sceneTimelineDestination.z, 30.0F, 30.0F);
                }
            }
            case "cut" -> {
                sceneTimelineActive = false;
                sceneTimelineIndex = sceneTimelineCues.size();
                getNavigation().stop();
                clearConversation(true);
                if (isStageLocked()) setStageLocked(false);
                setStagePose("idle");
            }
            case "jump" -> getJumpControl().jump();
            case "clap" -> level().playSound(null, blockPosition(),
                    SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.PLAYERS, 1.0F, 0.72F);
            case "mark_position" -> saveSceneMark();
            case "return_to_mark" -> returnToSceneMark();
            case "marker" -> {
                if (level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                            getX(), getY() + 1.4D, getZ(), 8, 0.35D, 0.45D, 0.35D, 0.0D);
                }
            }
            default -> { }
        }
    }

    /** Splits scene actions without breaking punctuation inside quoted dialogue. */
    private static String[] splitSceneTimelineEntries(String script) {
        List<String> entries = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        char quoteEnd = 0;
        for (int i = 0; i < script.length(); i++) {
            char ch = script.charAt(i);
            if (quoteEnd != 0) {
                current.append(ch);
                if (ch == quoteEnd) quoteEnd = 0;
                continue;
            }

            if (ch == '«') {
                quoteEnd = '»';
                current.append(ch);
                continue;
            }
            if (ch == '“') {
                quoteEnd = '”';
                current.append(ch);
                continue;
            }
            if (ch == '"') {
                quoteEnd = '"';
                current.append(ch);
                continue;
            }

            if (ch == '\n' || ch == '\r' || ch == ';') {
                if (!current.toString().isBlank()) entries.add(current.toString().trim());
                current.setLength(0);
                if (ch == '\r' && i + 1 < script.length() && script.charAt(i + 1) == '\n') i++;
                continue;
            }

            if (ch == ',') {
                String tail = script.substring(i + 1).stripLeading().toLowerCase(Locale.ROOT);
                if (tail.startsWith("через ") || tail.startsWith("затем ")
                        || tail.startsWith("потом ") || tail.startsWith("после этого ")
                        || tail.startsWith("далее ")) {
                    if (!current.toString().isBlank()) entries.add(current.toString().trim());
                    current.setLength(0);
                    continue;
                }
            }

            if (ch == '.' && (current.toString().toLowerCase(Locale.ROOT).endsWith("сек")
                    || current.toString().toLowerCase(Locale.ROOT).endsWith("мин")
                    || current.toString().toLowerCase(Locale.ROOT).endsWith("ч"))) {
                current.append(ch);
                continue;
            }

            if (ch == '.' || ch == '!' || ch == '?') {
                if (!current.toString().isBlank()) entries.add(current.toString().trim());
                current.setLength(0);
                continue;
            }
            current.append(ch);
        }
        if (!current.toString().isBlank()) entries.add(current.toString().trim());
        return entries.toArray(String[]::new);
    }

    private static List<TimelineCue> parseSceneTimeline(String script) {
        if (script == null || script.isBlank()) return List.of();
        String cleaned = clean(script, 100000, "");
        String[] parts = splitSceneTimelineEntries(cleaned);
        if (parts.length > 10000) return null;

        List<TimelineCue> cues = new ArrayList<>();
        int nextAutomaticTick = 0;
        for (String part : parts) {
            String entry = part.trim();
            if (entry.isEmpty()) continue;

            int tick;
            String actionText = entry;
            // Keep the original tick:action format supported by earlier builds.
            Matcher legacy = Pattern.compile("^(\\d+)\\s*[:=]\\s*(.+)$").matcher(entry);
            if (legacy.matches()) {
                try {
                    tick = Integer.parseInt(legacy.group(1));
                } catch (NumberFormatException exception) {
                    return null;
                }
                actionText = legacy.group(2).trim();
            } else {
                Matcher timed = TIMELINE_RELATIVE_TIME.matcher(entry);
                if (timed.find()) {
                    try {
                        int amount = Integer.parseInt(timed.group(1));
                        String unit = timed.group(2).toLowerCase(Locale.ROOT);
                        int multiplier = unit.startsWith("час") || unit.startsWith("ч") ? 3600 : unit.startsWith("мин") ? 60 : 1;
                        tick = Math.multiplyExact(Math.multiplyExact(amount, multiplier), 20);
                    } catch (ArithmeticException | NumberFormatException exception) {
                        return null;
                    }
                    actionText = timed.replaceFirst(" ").trim();
                } else if (entry.toLowerCase(Locale.ROOT).matches("^(сразу|в начале|с самого начала).*$")) {
                    tick = 0;
                    actionText = entry.replaceFirst("(?iu)^\\s*(сразу|в начале|с самого начала)[,:\\s—-]*", "").trim();
                } else {
                    tick = cues.isEmpty() ? 0 : nextAutomaticTick + 40;
                    actionText = entry.replaceFirst("(?iu)^\\s*(затем|потом|далее|после этого)[,:\\s—-]*", "").trim();
                }
            }

            String action = detectTimelineAction(actionText);
            if (action == null) return null;

            int actionDurationTicks = -1;
            if (action.startsWith("actor_action:")) {
                String[] partsForDuration = action.substring("actor_action:".length()).split("\\|", 3);
                if (partsForDuration.length == 3) {
                    try {
                        actionDurationTicks = Integer.parseInt(partsForDuration[2]);
                    } catch (NumberFormatException exception) {
                        return null;
                    }
                    if (actionDurationTicks < 1 || actionDurationTicks > 1728000) return null;
                }
            }
            if (action.startsWith("actor_conversation:")) {
                String[] partsForDuration = action.substring("actor_conversation:".length()).split("\\|", 3);
                if (partsForDuration.length != 3) return null;
                try {
                    actionDurationTicks = Integer.parseInt(partsForDuration[2]);
                } catch (NumberFormatException exception) {
                    return null;
                }
                if (actionDurationTicks < 1 || actionDurationTicks > 1728000) return null;
            }
            if (action.startsWith("conversation:")) {
                int separator = action.lastIndexOf(':');
                try {
                    actionDurationTicks = Integer.parseInt(action.substring(separator + 1));
                } catch (NumberFormatException exception) {
                    return null;
                }
                if (actionDurationTicks < 1 || actionDurationTicks > 1728000) return null;
            }
            if (action.startsWith("pose_") || action.equals("hold")) {
                Matcher duration = TIMELINE_DURATION.matcher(actionText);
                if (duration.find()) {
                    actionDurationTicks = parseDurationTicks(duration.group(1), duration.group(2));
                    if (actionDurationTicks < 1) return null;
                    actionText = actionText.substring(0, duration.start()).trim();
                    action = detectTimelineAction(actionText);
                    if (action == null) return null;
                }
            }
            if (tick < 0 || tick > 1728000) return null;
            cues.add(new TimelineCue(tick, action));
            if (actionDurationTicks > 0) {
                long resetTick = (long) tick + actionDurationTicks;
                if (resetTick > 1728000L) return null;
                // Conversations manage both participants and their end poses themselves.
                if (!action.startsWith("actor_conversation:") && !action.startsWith("conversation:")) {
                    String resetAction = action.equals("hold") ? "release" : "pose_idle";
                    if (action.startsWith("actor_action:")) {
                        int actorSeparator = action.indexOf('|', "actor_action:".length());
                        if (actorSeparator > "actor_action:".length()) {
                            String actorName = action.substring("actor_action:".length(), actorSeparator);
                            String nestedAction = action.substring(actorSeparator + 1);
                            if (nestedAction.indexOf('|') >= 0) {
                                nestedAction = nestedAction.substring(0, nestedAction.indexOf('|'));
                            }
                            resetAction = "actor_action:" + actorName + "|"
                                    + (nestedAction.equals("hold") ? "release" : "pose_idle");
                        }
                    }
                    cues.add(new TimelineCue((int) resetTick, resetAction));
                }
            }
            nextAutomaticTick = Math.max(nextAutomaticTick,
                    tick + Math.max(actionDurationTicks, 0));
        }

        return cues.size() > 10000 ? null : cues;
    }

    private boolean isThisActorNamed(String requestedName) {
        if (requestedName == null || requestedName.isBlank()) return false;
        String requested = requestedName.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[.!?,;:：]+$", "");
        String ownName = getDisplayNameText().trim().toLowerCase(Locale.ROOT);
        return ownName.equals(requested);
    }

    private void runNamedDialogue(String rawLine) {
        String line = clean(rawLine, 240, "");
        if (line.isBlank()) return;
        setStagePose("talk");
        broadcastDialogue(this, line);
    }

    private void runNamedApproach(String targetName) {
        StudioNpcEntity target = findNearbyNpc(targetName);
        if (target == null) {
            showSpeechLine("Не найден актёр: " + clean(targetName, 32, ""));
            return;
        }
        setStageLocked(false);
        target.setStageLocked(false);
        setStagePose("walk");
        getNavigation().moveTo(target, 0.9D);
    }

    private void runNamedLook(String targetName) {
        StudioNpcEntity target = findNearbyNpc(targetName);
        if (target == null) {
            showSpeechLine("Не найден актёр: " + clean(targetName, 32, ""));
            return;
        }
        getNavigation().stop();
        getLookControl().setLookAt(target, 30.0F, 30.0F);
    }

    private static String detectTimelineAction(String source) {
        if (source == null || source.isBlank()) return null;
        String value = source.trim().toLowerCase(Locale.ROOT);

        if (TIMELINE_ACTIONS.contains(value)) return value;

        Matcher namedConversation = TIMELINE_NAMED_CONVERSATION.matcher(source.trim());
        if (namedConversation.matches()) {
            int duration = parseDurationTicks(namedConversation.group(3), namedConversation.group(4));
            if (duration > 0) {
                return "actor_conversation:" + namedConversation.group(1).trim()
                        + "|" + namedConversation.group(2).trim() + "|" + duration;
            }
        }

        Matcher namedSpeech = TIMELINE_NAMED_SPEECH.matcher(source.trim());
        if (namedSpeech.matches()) {
            return "actor_say:" + namedSpeech.group(1).trim() + "|" + namedSpeech.group(2).trim();
        }

        Matcher namedApproach = TIMELINE_NAMED_APPROACH.matcher(source.trim());
        if (namedApproach.matches()) {
            String actorName = namedApproach.group(1).trim();
            String targetName = namedApproach.group(2).trim();
            if (targetName.toLowerCase(Locale.ROOT).contains("режисс")) {
                return "actor_walk_to_director:" + actorName;
            }
            return "actor_approach:" + actorName + "|" + targetName;
        }

        Matcher namedLook = TIMELINE_NAMED_LOOK.matcher(source.trim());
        if (namedLook.matches()) {
            return "actor_look:" + namedLook.group(1).trim() + "|" + namedLook.group(2).trim();
        }

        Matcher namedAction = Pattern.compile("(?iu)^(.+?)\\s+(.+)$").matcher(source.trim());
        if (namedAction.matches()) {
            String actorName = namedAction.group(1).trim();
            String actorActionText = namedAction.group(2).trim();
            int actorActionDuration = -1;
            Matcher duration = TIMELINE_DURATION.matcher(actorActionText);
            if (duration.find()) {
                actorActionDuration = parseDurationTicks(duration.group(1), duration.group(2));
                if (actorActionDuration > 0) {
                    actorActionText = actorActionText.substring(0, duration.start()).trim();
                }
            }
            String nestedAction = detectTimelineAction(actorActionText);
            if (nestedAction != null && (nestedAction.startsWith("pose_")
                    || nestedAction.equals("hold") || nestedAction.equals("release")
                    || nestedAction.equals("jump") || nestedAction.equals("clap")
                    || nestedAction.equals("mark_position") || nestedAction.equals("return_to_mark"))) {
                String normalizedActor = actorName.toLowerCase(Locale.ROOT);
                boolean genericActor = Set.of("актёр", "актер", "персонаж", "npc", "нпс",
                        "он", "она", "все", "всё", "все актёры", "все актеры",
                        "все персонажи", "группа").contains(normalizedActor);
                return genericActor ? nestedAction : "actor_action:" + actorName + "|" + nestedAction
                        + (actorActionDuration > 0 ? "|" + actorActionDuration : "");
            }
        }

        Matcher conversation = TIMELINE_CONVERSATION.matcher(source.trim());
        if (conversation.find()) {
            int duration = parseDurationTicks(conversation.group(2), conversation.group(3));
            if (duration > 0) {
                String target = conversation.group(1).trim();
                return "conversation:" + target + ":" + duration;
            }
        }

        Matcher directed = TIMELINE_DIRECTED_SPEECH.matcher(source.trim());
        if (directed.matches()) {
            return "say_to:" + directed.group(1).trim() + "|" + directed.group(2).trim();
        }

        Matcher lookAt = TIMELINE_LOOK_AT.matcher(source.trim());
        if (lookAt.matches()) return "look_at:" + lookAt.group(1).trim();

        Matcher spoken = Pattern.compile("(?iu)^(?:реплика\\s*[:：]|говорит\\s*[:：]|скажи(?:\\s+)?[:：]?\\s+|произнеси(?:\\s+)?[:：]?\\s+)(.+)$").matcher(source.trim());
        if (spoken.matches()) return "say:" + spoken.group(1).trim();

        if (value.equals("снято") || value.contains("стоп камера") || value.contains("конец сцены")
                || value.contains("снять дубль") || value.contains("режиссёр сказал стоп")) return "cut";

        if (value.contains("замри") || value.contains("замереть") || value.contains("не двигайся")
                || value.contains("остановись") || value.contains("останавлива") || value.contains("зафиксируй")) return "hold";
        if (value.contains("продолж") || value.contains("освобод") || value.contains("снова двиг")
                || value.contains("начинает двиг")) return "release";
        if (value.contains("подойди к режисс") || value.contains("подходит к режисс")
                || value.contains("идёт к режисс") || value.contains("иди к режисс")
                || value.contains("подойти к режисс") || value.contains("выйти к режисс")) return "walk_to_director";
        if (value.contains("смотри в камеру") || value.contains("посмотри в камеру")
                || value.contains("взгляд в камеру") || value.contains("повернись к камере")
                || value.contains("смотрит на камеру") || value.contains("смотрит в камеру")
                || value.contains("глядит в камеру")) return "face_camera";
        if (value.contains("прыг")) return "jump";
        if (value.contains("хлопуш") || value.contains("сигнал дубля") || value.contains("хлопни")) return "clap";
        if (value.contains("метк") && (value.contains("вернись") || value.contains("возвращ")
                || value.contains("иди на") || value.contains("подойди"))) return "return_to_mark";
        if (value.contains("метк") && (value.contains("сохрани") || value.contains("запомни")
                || value.contains("поставь"))) return "mark_position";
        if (value.contains("поставь метку") || value.contains("отметь место") || value.contains("метка")) return "marker";
        if (value.contains("руки вверх") || value.contains("подними руки") || value.contains("поднимает руки")) return "pose_hands_up";
        if (value.contains("пожим") || value.contains("пожать плеч")) return "pose_shrug";
        if (value.contains("кивает") || value.contains("кивни") || value.contains("кивнуть")) return "pose_nod";
        if (value.contains("сме") || value.contains("хохоч") || value.contains("рассме")) return "pose_laugh";
        if (value.contains("груст") || value.contains("печал") || value.contains("опечал")) return "pose_sad";
        if (value.contains("злится") || value.contains("сердит") || value.contains("разозл") || value.contains("гнев")) return "pose_angry";
        if (value.contains("удив") || value.contains("испуг") || value.contains("в шоке") || value.contains("поражён")) return "pose_surprised";
        if (value.contains("маш") || value.contains("привет") || value.contains("помах") || value.contains("здравств")) return "pose_wave";
        if (value.contains("указ") || value.contains("покаж") || value.contains("указывает")) return "pose_point";
        if (value.contains("дум") || value.contains("размыш") || value.contains("задум")) return "pose_think";
        if (value.contains("говор") || value.contains("разговор") || value.contains("скажи") || value.contains("сказать")
                || value.contains("произнос") || value.contains("расска")) return "pose_talk";
        if (value.contains("обычн") || value.contains("спокой") || value.contains("нейтрал")
                || value.contains("вернись в исходное") || value.contains("стоит")) return "pose_idle";
        return null;
    }

    private record TimelineCue(int tick, String action) { }


    public boolean isStageVehicleDriving() { return stageVehicleDriving; }

    private void syncTradePreview() {
        List<String> labels = new ArrayList<>();
        StringBuilder editorData = new StringBuilder();
        for (int slot = 0; slot < 90; slot++) {
            if (slot > 0) editorData.append(';');
            ItemStack stack = tradeContainer.getItem(slot);
            if (!stack.isEmpty()) {
                ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
                editorData.append(itemId).append('*').append(stack.getCount());
            }
        }
        for (int row = 0; row < 30; row++) {
            ItemStack first = tradeContainer.getItem(row * 3);
            ItemStack second = tradeContainer.getItem(row * 3 + 1);
            ItemStack result = tradeContainer.getItem(row * 3 + 2);
            if (!first.isEmpty() && !result.isEmpty()) {
                labels.add(new NpcTradeOffer(first, second, result).displayText());
            }
        }
        entityData.set(TRADE_PREVIEW, String.join("\n", labels));
        entityData.set(TRADE_EDITOR_DATA, editorData.toString());
    }

    public List<String> getTradeOfferLabels() {
        if (level().isClientSide) {
            String preview = entityData.get(TRADE_PREVIEW);
            if (!preview.isBlank()) return List.of(preview.split("\\R"));
        }
        return getTradeOffers().stream().map(NpcTradeOffer::displayText).toList();
    }

    public List<NpcTradeOffer> getTradeOffers() {
        List<NpcTradeOffer> offers = new ArrayList<>();
        for (int row = 0; row < 30; row++) {
            ItemStack first = tradeContainer.getItem(row * 3);
            ItemStack second = tradeContainer.getItem(row * 3 + 1);
            ItemStack result = tradeContainer.getItem(row * 3 + 2);
            if (!first.isEmpty() && !result.isEmpty()) {
                offers.add(new NpcTradeOffer(first, second, result));
            }
        }
        // Keep old text-based offers working for existing worlds.
        return offers.isEmpty() ? NpcTradeOffer.parseAll(getTradesText()) : offers;
    }

    public boolean executeTrade(Player player, int offerIndex) {
        if (level().isClientSide || !isAlive() || player == null || player.isSpectator()
                || player.distanceToSqr(this) > 64.0D * 64.0D) return false;

        List<NpcTradeOffer> offers = getTradeOffers();
        if (offerIndex < 0 || offerIndex >= offers.size()) return false;
        NpcTradeOffer offer = offers.get(offerIndex);
        Inventory inventory = player.getInventory();

        if (!hasPayment(inventory, offer.paymentOne(), offer.paymentTwo())) return false;
        removePayment(inventory, offer.paymentOne());
        if (!offer.paymentTwo().isEmpty()) removePayment(inventory, offer.paymentTwo());

        ItemStack result = offer.result().copy();
        if (!inventory.add(result)) player.drop(result, false);
        player.displayClientMessage(Component.literal("Обмен выполнен: " + offer.displayText()), true);
        return true;
    }

    private static boolean hasPayment(Inventory inventory, ItemStack first, ItemStack second) {
        int firstCount = countMatching(inventory, first);
        int secondCount = second.isEmpty() ? 0 : countMatching(inventory, second);
        if (!second.isEmpty() && ItemStack.isSameItemSameTags(first, second)) {
            return firstCount >= first.getCount() + second.getCount();
        }
        return firstCount >= first.getCount() && (second.isEmpty() || secondCount >= second.getCount());
    }

    private static int countMatching(Inventory inventory, ItemStack wanted) {
        int count = 0;
        for (ItemStack stack : inventory.items) {
            if (ItemStack.isSameItemSameTags(stack, wanted)) count += stack.getCount();
        }
        return count;
    }

    private static void removePayment(Inventory inventory, ItemStack payment) {
        int remaining = payment.getCount();
        for (int slot = 0; slot < inventory.items.size() && remaining > 0; slot++) {
            ItemStack stack = inventory.items.get(slot);
            if (!ItemStack.isSameItemSameTags(stack, payment)) continue;
            int removed = Math.min(remaining, stack.getCount());
            stack.shrink(removed);
            remaining -= removed;
            if (stack.isEmpty()) inventory.items.set(slot, ItemStack.EMPTY);
        }
        inventory.setChanged();
    }

    public boolean shouldAttackHostiles() { return NpcBehaviorEngine.shouldAttackHostiles(getTask()); }
    public boolean shouldOpenWoodenDoors() { return NpcBehaviorEngine.shouldOpenWoodenDoors(getTask()); }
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
        String result = value.replaceAll("[\\\\p{Cntrl}&&[^\\\\n\\\\t]]", "").trim();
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
        tag.putString("NexorRole", getRole());
        tag.putString("NexorDialogue", getDialogue());
        tag.putString("NexorTrades", getTradesText());
        tag.putString("NexorStagePose", getStagePose());
        tag.putBoolean("NexorStageLocked", isStageLocked());
        tag.putString("NexorSceneTimeline", getSceneTimeline());
        tag.putString("NexorConnectedMods", String.join(";", getConnectedModIds()));
        tag.putString("NexorVanillaAppearance", getVanillaAppearance());
        tag.putString("NexorCameraMarks", entityData.get(CAMERA_MARKS));
        tag.putBoolean("NexorHasSceneMark", sceneMarkPosition != null);
        if (sceneMarkPosition != null) {
            tag.putDouble("NexorSceneMarkX", sceneMarkPosition.x);
            tag.putDouble("NexorSceneMarkY", sceneMarkPosition.y);
            tag.putDouble("NexorSceneMarkZ", sceneMarkPosition.z);
        }
        for (int i = 0; i < tradeContainer.getContainerSize(); i++) {
            tag.put("NexorTradeSlot" + i, tradeContainer.getItem(i).save(new CompoundTag()));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setSceneTimeline(tag.getString("NexorSceneTimeline"));
        sceneMarkPosition = tag.getBoolean("NexorHasSceneMark")
                ? new Vec3(tag.getDouble("NexorSceneMarkX"),
                        tag.getDouble("NexorSceneMarkY"), tag.getDouble("NexorSceneMarkZ"))
                : null;
        entityData.set(CONNECTED_MODS, "");
        for (String namespace : tag.getString("NexorConnectedMods").split(";")) {
            setModConnected(namespace, true);
        }
        setVanillaAppearance(tag.getString("NexorVanillaAppearance"));
        entityData.set(CAMERA_MARKS, clean(tag.getString("NexorCameraMarks"), 2048, ";;;;"));
        setProfile(tag.getString("NexorDisplayName"), tag.getString("NexorTask"),
                tag.getString("NexorSchedule"), tag.getString("NexorScenario"),
                tag.getString("NexorTexture"), tag.getString("NexorRole"),
                tag.getString("NexorDialogue"), tag.getString("NexorTrades"));
        for (int i = 0; i < tradeContainer.getContainerSize(); i++) {
            String key = "NexorTradeSlot" + i;
            tradeContainer.setItem(i, tag.contains(key) ? ItemStack.of(tag.getCompound(key)) : ItemStack.EMPTY);
        }
        syncTradePreview();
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
                            npc::canAttack).stream()
                    .min(Comparator.comparingDouble(mob -> npc.distanceToSqr(mob))).orElse(null);
            return target != null;
        }
        @Override
        public boolean canContinueToUse() {
            return npc.shouldAttackHostiles() && npc.canAttack(target) && npc.distanceToSqr(target) < 256.0D;
        }
        @Override
        public void start() { attackCooldown = 0; }
        @Override
        public void tick() {
            if (target == null) return;
            npc.getLookControl().setLookAt(target, 30.0F, 30.0F);
            if (npc.distanceToSqr(target) > 3.2D) npc.getNavigation().moveTo(target, 1.1D);
            else {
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
        public void stop() { target = null; npc.getNavigation().stop(); }
    }

    private static final class OpenWoodenDoorsGoal extends Goal {
        private final StudioNpcEntity npc;
        private OpenWoodenDoorsGoal(StudioNpcEntity npc) { this.npc = npc; }
        @Override
        public boolean canUse() { return npc.shouldOpenWoodenDoors(); }
        @Override
        public boolean canContinueToUse() { return npc.shouldOpenWoodenDoors(); }
        @Override
        public void tick() {
            if (npc.tickCount % 10 != 0) return;
            BlockPos origin = npc.blockPosition();
            for (BlockPos pos : BlockPos.betweenClosed(origin.offset(-1, -1, -1), origin.offset(1, 1, 1))) {
                BlockState state = npc.level().getBlockState(pos);
                if (!(state.getBlock() instanceof DoorBlock door) || !state.is(BlockTags.WOODEN_DOORS)
                        || state.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER || door.isOpen(state)
                        || npc.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 4.0D) continue;
                door.setOpen(npc, npc.level(), state, pos, true);
            }
        }
    }

    private static final class FollowPlayerGoal extends Goal {
        private final StudioNpcEntity npc;
        private Player target;
        private FollowPlayerGoal(StudioNpcEntity npc) { this.npc = npc; setFlags(EnumSet.of(Flag.MOVE)); }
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
        public void tick() { if (target != null) npc.getNavigation().moveTo(target, 1.05D); }
        @Override
        public void stop() { target = null; npc.getNavigation().stop(); }
    }

    private static final class ControlledWanderGoal extends WaterAvoidingRandomStrollGoal {
        private final StudioNpcEntity npc;
        private ControlledWanderGoal(StudioNpcEntity npc, double speed) { super(npc, speed); this.npc = npc; }
        @Override
        public boolean canUse() { return npc.behaviorMode == BehaviorMode.WANDER && super.canUse(); }
        @Override
        public boolean canContinueToUse() { return npc.behaviorMode == BehaviorMode.WANDER && super.canContinueToUse(); }
    }
}
