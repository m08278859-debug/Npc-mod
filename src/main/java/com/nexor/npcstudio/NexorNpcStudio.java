package com.nexor.npcstudio;

import com.mojang.logging.LogUtils;
import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.network.NetworkHandler;
import com.nexor.npcstudio.registry.ModEntities;
import com.nexor.npcstudio.registry.ModItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(NexorNpcStudio.MOD_ID)
public final class NexorNpcStudio {
    public static final String MOD_ID = "nexornpcstudio";
    public static final Logger LOGGER = LogUtils.getLogger();

    public NexorNpcStudio() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModItems.ITEMS.register(bus);
        ModEntities.ENTITY_TYPES.register(bus);
        bus.addListener(StudioNpcEntity::registerAttributes);
        bus.addListener(this::addCreativeItems);
        NetworkHandler.register();
        LOGGER.info("NEXOR NPC STUDIO 0.1.0 initialized");
    }

    private void addCreativeItems(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            event.accept(ModItems.NPC_EDITOR.get());
            event.accept(ModItems.DIRECTOR_SLATE.get());
        }
    }
}
