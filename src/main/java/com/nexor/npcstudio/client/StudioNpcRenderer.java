package com.nexor.npcstudio.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.nexor.npcstudio.entity.StudioNpcEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.VillagerModel;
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

public class StudioNpcRenderer extends MobRenderer<StudioNpcEntity, StudioNpcRenderer.CinematicVillagerModel> {
    public StudioNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new CinematicVillagerModel(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
        addLayer(new VanillaMobDisguiseLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(StudioNpcEntity entity) {
        return entity.getTextureLocation();
    }

    @Override
    protected boolean shouldShowName(StudioNpcEntity entity) {
        return !entity.getSpeechText().isBlank() || super.shouldShowName(entity);
    }

    @Override
    protected void renderNameTag(StudioNpcEntity entity, net.minecraft.network.chat.Component displayName,
                                 PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.renderNameTag(entity, displayName, poseStack, buffer, packedLight);
        String speech = entity.getSpeechText();
        if (speech.isBlank()) return;

        poseStack.pushPose();
        poseStack.translate(0.0D, 0.28D, 0.0D);
        super.renderNameTag(entity, net.minecraft.network.chat.Component.literal("«" + speech + "»"),
                poseStack, buffer, packedLight);
        poseStack.popPose();
    }

    /** Small performance poses layered over the normal villager walk/talk animation. */
    static final class CinematicVillagerModel extends VillagerModel<StudioNpcEntity> {
        CinematicVillagerModel(ModelPart root) {
            super(root);
        }

        @Override
        public void setupAnim(StudioNpcEntity entity, float limbSwing, float limbSwingAmount,
                              float ageInTicks, float netHeadYaw, float headPitch) {
            super.setupAnim(entity, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            String pose = entity.getStagePose();
            ModelPart head = getHead();
            ModelPart arms = root().getChild("arms");
            switch (pose) {
                case "talk" -> {
                    arms.xRot = -0.18F + (float) Math.sin(ageInTicks * 0.22F) * 0.05F;
                    head.yRot += (float) Math.sin(ageInTicks * 0.12F) * 0.045F;
                }
                case "point" -> {
                    arms.xRot = -0.48F;
                    arms.yRot = -0.12F;
                    head.xRot -= 0.06F;
                }
                case "surprised" -> {
                    arms.xRot = -0.38F;
                    head.xRot -= 0.22F;
                }
                case "wave" -> {
                    arms.xRot = -0.78F;
                    arms.yRot = (float) Math.sin(ageInTicks * 0.35F) * 0.22F;
                }
                case "aim" -> {
                    arms.xRot = -0.62F;
                    arms.yRot = 0.0F;
                    head.xRot -= 0.04F;
                }
                case "recoil" -> {
                    arms.xRot = -0.9F;
                    head.xRot += 0.08F;
                }
                case "think" -> {
                    head.xRot += 0.12F;
                    head.yRot -= 0.16F;
                    arms.xRot = -0.12F;
                }
                case "angry" -> {
                    head.xRot -= 0.12F;
                    arms.xRot = -0.48F;
                    arms.yRot = 0.18F;
                }
                case "sad" -> {
                    head.xRot += 0.22F;
                    arms.xRot = 0.08F;
                }
                case "laugh" -> {
                    head.xRot = (float) Math.sin(ageInTicks * 0.38F) * 0.12F;
                    arms.xRot = -0.24F;
                }
                case "nod" -> {
                    head.xRot += (float) Math.sin(ageInTicks * 0.42F) * 0.12F;
                }
                case "shrug" -> {
                    arms.xRot = -0.28F;
                    arms.yRot = 0.22F;
                    head.yRot += 0.12F;
                }
                case "hands_up" -> {
                    arms.xRot = -1.35F;
                    arms.yRot = 0.0F;
                }
                default -> { }
            }
            boolean defaultModelVisible = entity.getVanillaAppearance().isBlank();
            root().getAllParts().forEach(part -> part.visible = defaultModelVisible);
        }
    }

    /** Renders a non-spawned client-side proxy through Minecraft's own renderer for the chosen mob. */
    private static final class VanillaMobDisguiseLayer
            extends RenderLayer<StudioNpcEntity, CinematicVillagerModel> {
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
