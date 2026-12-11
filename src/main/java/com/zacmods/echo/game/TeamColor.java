package com.zacmods.echo.game;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A side's color for one match: the spawn pad's concrete and the side's name in chat,
 * titles, the sidebar and ghost nametags. Each match picks two from different color families.
 */
public enum TeamColor {
    RED("Red", ChatFormatting.RED, "red", 0),
    ORANGE("Orange", ChatFormatting.GOLD, "orange", 0),
    YELLOW("Yellow", ChatFormatting.YELLOW, "yellow", 1),
    LIME("Lime", ChatFormatting.GREEN, "lime", 2),
    GREEN("Green", ChatFormatting.DARK_GREEN, "green", 2),
    CYAN("Cyan", ChatFormatting.DARK_AQUA, "cyan", 3),
    LIGHT_BLUE("Light Blue", ChatFormatting.AQUA, "light_blue", 3),
    BLUE("Blue", ChatFormatting.BLUE, "blue", 3),
    PURPLE("Purple", ChatFormatting.DARK_PURPLE, "purple", 4),
    MAGENTA("Magenta", ChatFormatting.LIGHT_PURPLE, "magenta", 4);

    private static final String[] ALL_DYES = {
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"
    };

    private final String displayName;
    private final ChatFormatting chatColor;
    private final String dye;
    /** Colors in the same family (say blue and light blue) are never paired, so the sides are easy to tell apart. */
    private final int family;

    TeamColor(String displayName, ChatFormatting chatColor, String dye, int family) {
        this.displayName = displayName;
        this.chatColor = chatColor;
        this.dye = dye;
        this.family = family;
    }

    public ChatFormatting chatColor() {
        return this.chatColor;
    }

    public MutableComponent label() {
        return Component.literal(this.displayName).withStyle(this.chatColor);
    }

    public DyeColor dyeColor() {
        return DyeColor.byName(this.dye, DyeColor.WHITE);
    }

    /** The dye's color as RGB, for leather armor. */
    public int armorRgb() {
        return this.dyeColor().getTextureDiffuseColor() & 0xFFFFFF;
    }

    public BlockState concrete() {
        return concreteBlock(this.dye).defaultBlockState();
    }

    /** Two colors from different families, in random order. */
    public static TeamColor[] pickPair(RandomSource random) {
        TeamColor[] all = values();
        TeamColor first = all[random.nextInt(all.length)];
        List<TeamColor> others = new ArrayList<>();
        for (TeamColor color : all) {
            if (color.family != first.family) {
                others.add(color);
            }
        }
        return new TeamColor[]{first, others.get(random.nextInt(others.size()))};
    }

    /** True for concrete of any of the 16 dye colors. */
    public static boolean isConcrete(BlockState state) {
        return Concrete.ALL.contains(state.getBlock());
    }

    private static Block concreteBlock(String dye) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(dye + "_concrete"));
    }

    private static final class Concrete {
        static final Set<Block> ALL = new HashSet<>();

        static {
            for (String dye : ALL_DYES) {
                ALL.add(concreteBlock(dye));
            }
        }
    }
}
