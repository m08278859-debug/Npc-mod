package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

public class StudioNpcRenderer extends MobRenderer<StudioNpcEntity, VillagerModel<StudioNpcEntity>> {
    public StudioNpcRenderer(EntityRendererProvider.Context context) {
        super(context, new VillagerModel<>(context.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(StudioNpcEntity entity) {
        return entity.getTextureLocation();
    }
}
