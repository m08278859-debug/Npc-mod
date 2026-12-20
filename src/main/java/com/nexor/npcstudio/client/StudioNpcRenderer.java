package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class StudioNpcRenderer extends MobRenderer<StudioNpcEntity, StudioNpcRenderer.CinematicVillagerModel> {
    public StudioNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new CinematicVillagerModel(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(StudioNpcEntity entity) {
        return entity.getTextureLocation();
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
        }
    }
}
