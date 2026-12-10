package com.zacmods.echo.game;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * The sword a player fights with. Players pick one in the lobby as a handicap,
 * and their ghosts use the same sword.
 *
 * @param damage vanilla attack damage of a fully charged hit
 */
public enum SwordTier {
    WOOD("Wooden", Items.WOODEN_SWORD, 4.0F),
    STONE("Stone", Items.STONE_SWORD, 5.0F),
    IRON("Iron", Items.IRON_SWORD, 6.0F),
    DIAMOND("Diamond", Items.DIAMOND_SWORD, 7.0F),
    NETHERITE("Netherite", Items.NETHERITE_SWORD, 8.0F);

    public static final SwordTier DEFAULT = IRON;

    private final String displayName;
    private final Item item;
    private final float damage;

    SwordTier(String displayName, Item item, float damage) {
        this.displayName = displayName;
        this.item = item;
        this.damage = damage;
    }

    public String displayName() {
        return this.displayName;
    }

    public Item item() {
        return this.item;
    }

    public float damage() {
        return this.damage;
    }

    /** The next tier up, wrapping from the strongest back to the weakest. */
    public SwordTier next() {
        SwordTier[] all = values();
        return all[(this.ordinal() + 1) % all.length];
    }
}
