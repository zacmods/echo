package com.zacmods.echo.block;

import com.zacmods.echo.game.SwordChoices;
import com.zacmods.echo.game.SwordTier;
import eu.pb4.sgui.api.elements.GuiElement;
import eu.pb4.sgui.api.elements.GuiElementBuilder;
import eu.pb4.sgui.api.gui.SimpleGui;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.inventory.MenuType;
import xyz.nucleoid.plasmid.api.game.GameSpace;
import xyz.nucleoid.plasmid.api.game.GameSpaceManager;
import xyz.nucleoid.plasmid.api.game.config.GameConfig;
import xyz.nucleoid.plasmid.api.util.PlayerUtil;

import java.util.List;

/**
 * The menu the Echo Arcade opens: one button per arena on the top row, and your sword
 * on the bottom row. Pick your sword first, with no time limit, then click an arena.
 */
final class ArcadeMenu {
    private static final int SWORD_SLOT = 13;

    private ArcadeMenu() {
    }

    static void open(ServerPlayer player) {
        if (GameSpaceManager.get().inGame(player)) {
            return;
        }

        List<Holder<GameConfig<?>>> arenas = ArcadeJoin.arenas(player.level().getServer());
        if (arenas.isEmpty()) {
            player.sendSystemMessage(Component.literal("No Echo arenas are installed.").withStyle(ChatFormatting.RED));
            return;
        }

        SimpleGui gui = new SimpleGui(MenuType.GENERIC_9x2, player, false);
        gui.setTitle(Component.literal("Echo: choose an arena"));

        int[] slots = arenaSlots(arenas.size());
        for (int i = 0; i < slots.length; i++) {
            gui.setSlot(slots[i], arenaButton(player, gui, arenas.get(i)));
        }
        gui.setSlot(SWORD_SLOT, swordButton(player, gui));
        gui.open();
    }

    /** Arena buttons centered on the 9-slot top row. */
    private static int[] arenaSlots(int count) {
        return switch (count) {
            case 1 -> new int[]{4};
            case 2 -> new int[]{2, 6};
            case 3 -> new int[]{2, 4, 6};
            case 4 -> new int[]{1, 3, 5, 7};
            case 5 -> new int[]{0, 2, 4, 6, 8};
            case 6 -> new int[]{1, 2, 3, 5, 6, 7};
            case 7 -> new int[]{1, 2, 3, 4, 5, 6, 7};
            case 8 -> new int[]{0, 1, 2, 3, 5, 6, 7, 8};
            default -> {
                int[] slots = new int[Math.min(count, 9)];
                for (int i = 0; i < slots.length; i++) {
                    slots[i] = i;
                }
                yield slots;
            }
        };
    }

    private static GuiElement arenaButton(ServerPlayer player, SimpleGui gui, Holder<GameConfig<?>> arena) {
        GuiElementBuilder button = new GuiElementBuilder(arena.value().icon())
                .setItemName(GameConfig.name(arena).copy().withStyle(ChatFormatting.GOLD))
                .hideDefaultTooltip();
        for (Component line : arena.value().description()) {
            button.addLoreLine(line.copy().withStyle(ChatFormatting.GRAY));
        }

        GameSpace waiting = ArcadeJoin.waitingMatch(arena);
        if (waiting != null) {
            String name = waiting.getPlayers().participants().iterator().next().getName().getString();
            button.addLoreLine(Component.empty());
            button.addLoreLine(Component.literal(name + " is waiting. Click to fight them.").withStyle(ChatFormatting.GREEN));
            button.glow();
        } else {
            button.addLoreLine(Component.empty());
            button.addLoreLine(Component.literal("Click to start a match").withStyle(ChatFormatting.YELLOW));
        }

        return button.setCallback((index, type, action, g) -> {
            gui.close();
            ArcadeJoin.joinOrOpen(player, arena);
        }).build();
    }

    private static GuiElement swordButton(ServerPlayer player, SimpleGui gui) {
        SwordTier sword = SwordChoices.get(player.getUUID());
        return new GuiElementBuilder(sword.item())
                .setItemName(Component.literal("Your sword: " + sword.displayName()).withStyle(ChatFormatting.GOLD))
                .addLoreLine(Component.literal("Click to change").withStyle(ChatFormatting.GRAY))
                .addLoreLine(Component.literal("Pick a weaker sword to give yourself a handicap").withStyle(ChatFormatting.DARK_GRAY))
                .setCallback((index, type, action, g) -> {
                    SwordChoices.cycle(player.getUUID());
                    PlayerUtil.playSoundToPlayer(player, SoundEvents.UI_BUTTON_CLICK.value(), net.minecraft.sounds.SoundSource.MASTER, 1.0F, 1.0F);
                    gui.setSlot(SWORD_SLOT, swordButton(player, gui));
                })
                .build();
    }
}
