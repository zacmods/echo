package com.zacmods.echo.game;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;

/**
 * Things that appear around the map at the start of every round. Live players and ghosts
 * both collect them by walking over them; whoever gets there first takes it for that round.
 */
public enum PickupType {
    /** Makes this round's ghost tougher in every later round. */
    ECHO_SHARD("echo_shard", Items.ECHO_SHARD, "Echo shard", "+4 hearts for this round's ghost"),
    /** One throwable TNT; your ghost throws it again if it also picks it up. */
    TNT("tnt", Items.TNT, "TNT", "Right-click to throw"),
    /** A few spectral arrows: anyone hit glows through walls. */
    SPECTRAL_ARROWS("spectral_arrows", Items.SPECTRAL_ARROW, "Spectral arrows", "Hits glow through walls"),
    /** Three arrows tipped with Instant Damage I. */
    HARMING_ARROWS("harming_arrows", Items.TIPPED_ARROW, "Harming arrows", "3 arrows of Instant Damage"),
    /** Heals on the spot. */
    HEALTH("health", Items.GOLDEN_APPLE, "Health", "Heals 3 hearts");

    private final String id;
    private final Item icon;
    private final String displayName;
    private final String hint;

    PickupType(String id, Item icon, String displayName, String hint) {
        this.id = id;
        this.icon = icon;
        this.displayName = displayName;
        this.hint = hint;
    }

    /** The map region marker that places this pickup, such as pickup_tnt. */
    public String marker() {
        return "pickup_" + this.id;
    }

    /** What floats above the spot. */
    public ItemStack displayStack() {
        return this == HARMING_ARROWS ? harmingArrows(1) : new ItemStack(this.icon);
    }

    /** Arrows tipped with Instant Damage I. */
    public static ItemStack harmingArrows(int count) {
        ItemStack stack = new ItemStack(Items.TIPPED_ARROW, count);
        stack.set(DataComponents.POTION_CONTENTS, new PotionContents(Potions.HARMING));
        return stack;
    }

    public String displayName() {
        return this.displayName;
    }

    public String hint() {
        return this.hint;
    }

    /**
     * Whether it comes back 15 seconds after being taken. Echo shards don't: there are two per round,
     * so a player has to decide whether to beat their old ghost to one or let the ghost claim it again.
     */
    public boolean respawns() {
        return this != ECHO_SHARD;
    }
}
