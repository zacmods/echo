package com.zacmods.echo.game;

import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import xyz.nucleoid.plasmid.api.game.GameSpace;
import xyz.nucleoid.plasmid.api.game.common.ui.WaitingLobbyUiElement;
import xyz.nucleoid.plasmid.api.game.common.ui.WaitingLobbyUiLayout;
import xyz.nucleoid.plasmid.api.util.PlayerUtil;

import java.util.Map;
import java.util.UUID;

/**
 * Lobby hotbar button: right-click to cycle your sword. A stronger player can take
 * a weaker sword so two players of different skill get an even match.
 */
final class SwordPicker implements WaitingLobbyUiElement {
    private final GameSpace gameSpace;
    private final ServerPlayer player;
    private final WaitingLobbyUiLayout layout;
    private final Map<UUID, SwordTier> swords;

    SwordPicker(GameSpace gameSpace, ServerPlayer player, WaitingLobbyUiLayout layout, Map<UUID, SwordTier> swords) {
        this.gameSpace = gameSpace;
        this.player = player;
        this.layout = layout;
        this.swords = swords;
    }

    @Override
    public GuiElement createMainElement() {
        SwordTier sword = this.swords.getOrDefault(this.player.getUUID(), SwordTier.DEFAULT);
        return new GuiElementBuilder(sword.item())
                .setItemName(Component.literal("Sword: " + sword.displayName()).withStyle(ChatFormatting.GOLD))
                .addLoreLine(Component.literal("Right-click to change").withStyle(ChatFormatting.GRAY))
                .addLoreLine(Component.literal("Pick a weaker sword to give yourself a handicap").withStyle(ChatFormatting.DARK_GRAY))
                .setCallback((index, type, action, gui) -> {
                    if (WaitingLobbyUiElement.isClick(type, gui)) {
                        this.cycle();
                    }
                })
                .build();
    }

    private void cycle() {
        SwordTier next = this.swords.getOrDefault(this.player.getUUID(), SwordTier.DEFAULT).next();
        this.swords.put(this.player.getUUID(), next);
        this.layout.refresh();

        PlayerUtil.playSoundToPlayer(this.player, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.MASTER, 1.0F, 1.0F);
        this.gameSpace.getPlayers().sendMessage(Component.literal(this.player.getName().getString() + " will fight with a ")
                .withStyle(ChatFormatting.GRAY)
                .append(Component.literal(next.displayName() + " sword").withStyle(ChatFormatting.GOLD)));
    }
}
