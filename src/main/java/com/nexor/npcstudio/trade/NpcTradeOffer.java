package com.nexor.npcstudio.trade;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/** A trade can require one or two payment stacks and gives one result stack. */
public record NpcTradeOffer(ItemStack paymentOne, ItemStack paymentTwo, ItemStack result) {
    public NpcTradeOffer {
        paymentOne = paymentOne.copy();
        paymentTwo = paymentTwo.copy();
        result = result.copy();
    }

    /** Legacy text parser retained for worlds made with earlier builds. */
    public static List<NpcTradeOffer> parseAll(String text) {
        List<NpcTradeOffer> offers = new ArrayList<>();
        if (text == null || text.isBlank()) return offers;
        for (String line : text.split("[;\\n]")) {
            if (offers.size() >= 30) break;
            String[] sides = line.trim().split(">", 2);
            if (sides.length != 2) continue;
            String[] payments = sides[0].trim().split("\\+", 2);
            ItemStack paymentOne = parseStack(payments[0]);
            ItemStack paymentTwo = payments.length > 1 ? parseStack(payments[1]) : ItemStack.EMPTY;
            ItemStack result = parseStack(sides[1]);
            if (!paymentOne.isEmpty() && !result.isEmpty()
                    && (payments.length == 1 || !paymentTwo.isEmpty())) {
                offers.add(new NpcTradeOffer(paymentOne, paymentTwo, result));
            }
        }
        return offers;
    }

    public static ItemStack parseStack(String specification) {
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
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, count);
    }

    public String displayText() {
        StringBuilder payment = new StringBuilder(paymentOne.getCount() + " x "
                + paymentOne.getHoverName().getString());
        if (!paymentTwo.isEmpty()) {
            payment.append(" + ").append(paymentTwo.getCount()).append(" x ")
                    .append(paymentTwo.getHoverName().getString());
        }
        return payment + "  →  " + result.getCount() + " x " + result.getHoverName().getString();
    }
}
