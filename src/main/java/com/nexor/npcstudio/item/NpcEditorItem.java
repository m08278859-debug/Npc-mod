package com.nexor.npcstudio.item;

import com.nexor.npcstudio.client.NpcEditorScreen;
import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class NpcEditorItem extends Item {
    public NpcEditorItem(Properties properties) { super(properties); }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!level.isClientSide) {
            BlockPos pos = context.getClickedPos().relative(context.getClickedFace());
            StudioNpcEntity npc = ModEntities.STUDIO_NPC.get().create(level);
            if (npc == null) return InteractionResult.FAIL;
            Vec3 spawn = Vec3.atBottomCenterOf(pos);
            Player player = context.getPlayer();
            npc.moveTo(spawn.x, spawn.y, spawn.z, player == null ? 0.0F : player.getYRot(), 0.0F);
            npc.setDisplayName("NPC");
            npc.setPersistenceRequired();
            level.addFreshEntity(npc);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public InteractionResult interactLivingEntity(net.minecraft.world.item.ItemStack stack, Player player,
                                                   LivingEntity target, InteractionHand hand) {
        if (!(target instanceof StudioNpcEntity npc)) return InteractionResult.PASS;

        if (player.isShiftKeyDown()) {
            if (!player.level().isClientSide) {
                player.openMenu(new SimpleMenuProvider(
                        (containerId, inventory, viewer) ->
                                new ChestMenu(MenuType.GENERIC_9x1, containerId, inventory, npc.getTradeContainer(), 1),
                        Component.literal("NPC Trade Setup — 3 offers")));
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }

        if (player.level().isClientSide) NpcEditorScreen.open(npc);
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }
}
