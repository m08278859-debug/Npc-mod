package com.nexor.npcstudio.item;

import com.nexor.npcstudio.client.CinematicDirectorScreen;
import com.nexor.npcstudio.entity.StudioNpcEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Offline film set controller. It only issues harmless acting and staging cues. */
public class DirectorSlateItem extends Item {
    public DirectorSlateItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player,
                                                   LivingEntity target, InteractionHand hand) {
        if (!(target instanceof StudioNpcEntity npc)) return InteractionResult.PASS;
        if (player.level().isClientSide) CinematicDirectorScreen.open(npc);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }
}
