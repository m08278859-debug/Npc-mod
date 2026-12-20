package com.nexor.npcstudio.registry;

import com.nexor.npcstudio.NexorNpcStudio;
import com.nexor.npcstudio.item.NpcEditorItem;
import com.nexor.npcstudio.item.DirectorSlateItem;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, NexorNpcStudio.MOD_ID);
    public static final RegistryObject<Item> NPC_EDITOR = ITEMS.register(
            "npc_editor", () -> new NpcEditorItem(new Item.Properties().stacksTo(1))
    );

    public static final RegistryObject<Item> DIRECTOR_SLATE = ITEMS.register(
            "director_slate", () -> new DirectorSlateItem(new Item.Properties().stacksTo(1))
    );

    private ModItems() {}
}
