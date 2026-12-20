package com.nexor.npcstudio.trade;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * One server-validated NPC trade. Text syntax: minecraft:emerald*3>minecraft:bread*8
 */
public record NpcTradeOffer(Item paymentItem, int paymentCount, Item resultItem, int resultCount) {
    public static List<NpcTradeOffer> parseAll(String text) {
        List<NpcTradeOffer> offers = new ArrayList<>();
        if (text == null || text.isBlank()) return offers;

        for (String line : text.split("[;\\n]")) {
            if (offers.size() >= 8) break;
            String[] sides = line.trim().split(">", 2);
            if (sides.length != 2) continue;
            ItemStack payment = parseStack(sides[0]);
            ItemStack result = parseStack(sides[1]);
            if (payment.isEmpty() || result.isEmpty()) continue;
            offers.add(new NpcTradeOffer(payment.getItem(), payment.getCount(),
                    result.getItem(), result.getCount()));
        }
        return offers;
    }

    private static ItemStack parseStack(String specification) {
        if (specification == null) return ItemStack.EMPTY;
        int separator = specification.lastIndexOf('*');
        if (separator <= 0 || separator == specification.length() - 1) return ItemStack.EMPTY;

        ResourceLocation id = ResourceLocation.tryParse(specification.substring(0, separator).trim());
        if (id == null) return ItemStack.EMPTY;

        int count;
        try {
            count = Integer.parseInt(specification.substring(separator + 1).trim());
        } catch (NumberFormatException ignored) {
            return ItemStack.EMPTY;
        }
        if (count < 1 || count > 64) return ItemStack.EMPTY;

        Item item = BuiltInRegistries.ITEM.get(id);
        if (item == Items.AIR) return ItemStack.EMPTY;
        return new ItemStack(item, count);
    }

    public String displayText() {
        String paymentName = new ItemStack(paymentItem).getHoverName().getString();
        String resultName = new ItemStack(resultItem).getHoverName().getString();
        return paymentCount + " x " + paymentName + "  →  " + resultCount + " x " + resultName;
    }
}
