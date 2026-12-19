package com.nexor.npcstudio.registry;

import com.nexor.npcstudio.NexorNpcStudio;
import com.nexor.npcstudio.entity.StudioNpcEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, NexorNpcStudio.MOD_ID);

    public static final RegistryObject<EntityType<StudioNpcEntity>> STUDIO_NPC = ENTITY_TYPES.register(
            "studio_npc",
            () -> EntityType.Builder.<StudioNpcEntity>of(StudioNpcEntity::new, MobCategory.MISC)
                    .sized(0.6F, 1.95F).clientTrackingRange(8).updateInterval(3).build("studio_npc")
    );

    private ModEntities() {}
}
