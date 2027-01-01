package com.nexor.npcstudio.client;

import com.nexor.npcstudio.entity.StudioNpcEntity;
import com.nexor.npcstudio.role.CharacterRole;
import com.nexor.npcstudio.network.NetworkHandler;
import com.nexor.npcstudio.network.TradeNpcPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Player-facing conversation and trading screen for a configured NPC. */
public class NpcInteractionScreen extends Screen {
    private final StudioNpcEntity npc;
    private List<String> offerLabels = List.of();
    private int tradePage = 0;
    private static final int OFFERS_PER_PAGE = 6;

    private NpcInteractionScreen(StudioNpcEntity npc) {
        super(Component.literal(npc.getDisplayNameText()));
        this.npc = npc;
    }

    public static void open(StudioNpcEntity npc) {
        Minecraft.getInstance().setScreen(new NpcInteractionScreen(npc));
    }

    @Override
    protected void init() {
        offerLabels = npc.getTradeOfferLabels();
        int left = (width - 430) / 2;
        int top = (height - 300) / 2;

        int pageCount = Math.max(1, (offerLabels.size() + OFFERS_PER_PAGE - 1) / OFFERS_PER_PAGE);
        tradePage = Math.max(0, Math.min(tradePage, pageCount - 1));
        int start = tradePage * OFFERS_PER_PAGE;
        for (int row = 0; row < OFFERS_PER_PAGE && start + row < offerLabels.size(); row++) {
            final int offerIndex = start + row;
            addRenderableWidget(Button.builder(Component.literal(offerLabels.get(offerIndex)),
                            button -> NetworkHandler.CHANNEL.sendToServer(
                                    new TradeNpcPacket(npc.getId(), offerIndex)))
                    .bounds(left + 25, top + 150 + row * 20, 380, 18).build());
        }
        addRenderableWidget(Button.builder(Component.literal("←"), button -> {
            tradePage = Math.max(0, tradePage - 1);
            rebuildWidgets();
        }).bounds(left + 25, top + 276, 45, 20).build());
        addRenderableWidget(Button.builder(Component.literal((tradePage + 1) + " / " + pageCount),
                        button -> {})
                .bounds(left + 185, top + 276, 60, 20).build());
        addRenderableWidget(Button.builder(Component.literal("→"), button -> {
            tradePage = Math.min(pageCount - 1, tradePage + 1);
            rebuildWidgets();
        }).bounds(left + 360, top + 276, 45, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Close"), button -> onClose())
                .bounds(left + 155, top + 278, 120, 20).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int left = (width - 430) / 2;
        int top = (height - 300) / 2;
        graphics.drawCenteredString(font, npc.getDisplayNameText(), width / 2, top + 14, 0xFFFFFF);
        graphics.drawCenteredString(font, "Роль: " + CharacterRole.labelOf(npc.getRole()), width / 2, top + 32, 0xA8CFFF);

        int y = top + 54;
        String dialogue = npc.getDialogue().isBlank()
                ? "No dialogue configured yet."
                : npc.getDialogue().replace('|', '\n');
        for (String line : dialogue.split("\\n")) {
            for (FormattedCharSequence wrapped : font.split(Component.literal(line), 390)) {
                graphics.drawString(font, wrapped, left + 20, y, 0xFFFFFF);
                y += 12;
                if (y > top + 132) break;
            }
            if (y > top + 132) break;
        }

        graphics.drawString(font, offerLabels.isEmpty() ? "No trade offers." : "Торговля — выбери предложение (" + offerLabels.size() + "):",
                left + 25, top + 137, 0xA0D8A0);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
