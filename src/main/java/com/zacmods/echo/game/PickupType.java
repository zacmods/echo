package com.zacmods.echo.game;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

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

    public Item icon() {
        return this.icon;
    }

    public String displayName() {
        return this.displayName;
    }

    public String hint() {
        return this.hint;
    }
}
