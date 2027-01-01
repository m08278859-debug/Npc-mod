package com.nexor.npcstudio.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nexor.npcstudio.entity.StudioNpcEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

import java.util.HashMap;
import java.util.Map;

/** Player-shaped film actor with optional vanilla-mob disguises. */
public class StudioNpcRenderer extends MobRenderer<StudioNpcEntity, StudioNpcRenderer.CinematicPlayerModel> {
    public StudioNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new CinematicPlayerModel(context.bakeLayer(ModelLayers.PLAYER)), 0.5F);
        addLayer(new VanillaMobDisguiseLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(StudioNpcEntity entity) {
        return entity.getTextureLocation();
    }

    /** Steve-shaped body with simple cinematic acting poses layered over Minecraft's player animation. */
    static final class CinematicPlayerModel extends PlayerModel<StudioNpcEntity> {
        CinematicPlayerModel(ModelPart root) {
            super(root, false);
        }

        @Override
        public void setupAnim(StudioNpcEntity entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            String pose = entity.getStagePose();
            switch (pose) {
                case "talk" -> {
                    rightArm.xRot = -0.22F + (float) Math.sin(ageInTicks * 0.22F) * 0.08F;
                    leftArm.xRot = -0.18F - (float) Math.sin(ageInTicks * 0.22F) * 0.05F;
                    head.yRot += (float) Math.sin(ageInTicks * 0.12F) * 0.045F;
                }
                case "point" -> {
                    rightArm.xRot = -0.92F;
                    rightArm.yRot = -0.16F;
                    head.xRot -= 0.06F;
                }
                case "surprised" -> {
                    rightArm.xRot = -0.90F;
                    leftArm.xRot = -0.90F;
                    head.xRot -= 0.22F;
                }
                case "wave" -> {
                    rightArm.xRot = -1.32F;
                    rightArm.zRot = -0.12F + (float) Math.sin(ageInTicks * 0.35F) * 0.24F;
                }
                case "aim" -> {
                    rightArm.xRot = -1.18F;
                    leftArm.xRot = -1.08F;
                    rightArm.yRot = -0.08F;
                    leftArm.yRot = 0.08F;
                    head.xRot -= 0.04F;
                }
                case "recoil" -> {
                    rightArm.xRot = -1.05F;
                    leftArm.xRot = -0.85F;
                    head.xRot += 0.08F;
                }
                case "think" -> {
                    rightArm.xRot = -0.52F;
                    rightArm.yRot = -0.18F;
                    head.xRot += 0.12F;
                    head.yRot -= 0.16F;
                }
                case "angry" -> {
                    head.xRot -= 0.12F;
                    rightArm.xRot = -0.28F;
                    leftArm.xRot = -0.28F;
                }
                case "sad" -> {
                    head.xRot += 0.22F;
                    rightArm.xRot = 0.12F;
                    leftArm.xRot = 0.12F;
                }
                case "laugh" -> {
                    head.xRot += (float) Math.sin(ageInTicks * 0.38F) * 0.12F;
                    rightArm.xRot = -0.28F;
                    leftArm.xRot = -0.24F;
                }
                case "nod" -> head.xRot += (float) Math.sin(ageInTicks * 0.42F) * 0.12F;
                case "shrug" -> {
                    rightArm.xRot = -0.55F;
                    leftArm.xRot = -0.55F;
                    rightArm.zRot = -0.18F;
                    leftArm.zRot = 0.18F;
                    head.yRot += 0.12F;
                }
                case "hands_up" -> {
                    rightArm.xRot = -1.72F;
                    leftArm.xRot = -1.72F;
                }
                default -> { }
            }

            boolean defaultModelVisible = entity.getVanillaAppearance().isBlank();
            head.visible = defaultModelVisible;
            hat.visible = defaultModelVisible;
            body.visible = defaultModelVisible;
            rightArm.visible = defaultModelVisible;
            leftArm.visible = defaultModelVisible;
            rightLeg.visible = defaultModelVisible;
            leftLeg.visible = defaultModelVisible;
            jacket.visible = defaultModelVisible;
            rightSleeve.visible = defaultModelVisible;
            leftSleeve.visible = defaultModelVisible;
            rightPants.visible = defaultModelVisible;
            leftPants.visible = defaultModelVisible;
        }
    }

    /** Renders a non-spawned client-side proxy through Minecraft's own renderer for the chosen mob. */
    private static final class VanillaMobDisguiseLayer
            extends RenderLayer<StudioNpcEntity, CinematicPlayerModel> {
        private record CachedProxy(ResourceLocation typeId, Entity entity) { }
        private final Map<Integer, CachedProxy> proxies = new HashMap<>();

        private VanillaMobDisguiseLayer(StudioNpcRenderer renderer) {
            super(renderer);
        }

        @Override
        public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                           StudioNpcEntity npc, float limbSwing, float limbSwingAmount,
                           float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
            EntityType<?> type = npc.getVanillaAppearanceType();
            if (type == null) return;
            ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(type);
            if (id == null) return;

            CachedProxy cached = proxies.get(npc.getId());
            if (cached == null || !cached.typeId().equals(id)) {
                Entity proxy = type.create(npc.level());
                if (proxy == null) {
                    proxies.remove(npc.getId());
                    return;
                }
                cached = new CachedProxy(id, proxy);
                proxies.put(npc.getId(), cached);
            }

            Entity proxy = cached.entity();
            proxy.setPos(npc.getX(), npc.getY(), npc.getZ());
            proxy.setYRot(npc.getYRot());
            proxy.setXRot(npc.getXRot());
            proxy.yRotO = npc.yRotO;
            proxy.xRotO = npc.xRotO;
            proxy.tickCount = npc.tickCount;
            proxy.setDeltaMovement(npc.getDeltaMovement());

            Minecraft.getInstance().getEntityRenderDispatcher().render(
                    proxy, 0.0D, 0.0D, 0.0D, npc.getYRot(), partialTick,
                    poseStack, buffer, packedLight);
        }
    }
}
