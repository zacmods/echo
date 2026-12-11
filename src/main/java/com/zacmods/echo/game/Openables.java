package com.zacmods.echo.game;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Wooden doors, trapdoors and fence gates: the only blocks players may use during a round.
 * Ghosts repeat every open or close their player made, and each round starts with them
 * back the way the map was built.
 */
public final class Openables {
    /** Block update flags: tell clients and let neighbors (the other door half, observers) react. */
    private static final int UPDATE_WITH_SHAPES = 2 | 8;
    /** Block update flags: tell clients only. Neighbors aren't told, so observers don't fire. */
    private static final int UPDATE_SILENTLY = 2 | 16;

    private Openables() {
    }

    public static boolean is(BlockState state) {
        return state.hasProperty(BlockStateProperties.OPEN)
                && (state.is(BlockTags.WOODEN_DOORS) || state.is(BlockTags.WOODEN_TRAPDOORS) || state.is(BlockTags.FENCE_GATES));
    }

    /** Opens or closes the block for a ghost's replayed use. */
    public static void set(ServerLevel level, BlockPos pos, boolean open) {
        set(level, pos, open, null);
    }

    /**
     * Opens or closes the block the way vanilla does when a player uses it: sound, the other
     * door half follows, observers react, and a fence gate opened by a player swings away from them.
     */
    public static void set(ServerLevel level, BlockPos pos, boolean open, @Nullable Player player) {
        BlockState state = level.getBlockState(pos);
        if (!is(state) || state.getValue(BlockStateProperties.OPEN) == open) {
            return;
        }
        BlockState next = state.setValue(BlockStateProperties.OPEN, open);
        if (player != null && open && state.is(BlockTags.FENCE_GATES)) {
            Direction facing = player.getDirection();
            if (state.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing.getOpposite()) {
                next = next.setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
            }
        }
        level.setBlock(pos, next, UPDATE_WITH_SHAPES);
        level.playSound(null, pos, sound(state, open), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** Puts a block back to how the map was built, without sound or setting off observers. */
    public static void restore(ServerLevel level, BlockPos pos, BlockState original) {
        if (!level.getBlockState(pos).equals(original)) {
            level.setBlock(pos, original, UPDATE_SILENTLY);
        }
    }

    private static SoundEvent sound(BlockState state, boolean open) {
        if (state.is(BlockTags.FENCE_GATES)) {
            return open ? SoundEvents.FENCE_GATE_OPEN : SoundEvents.FENCE_GATE_CLOSE;
        }
        if (state.is(BlockTags.WOODEN_TRAPDOORS)) {
            return open ? SoundEvents.WOODEN_TRAPDOOR_OPEN : SoundEvents.WOODEN_TRAPDOOR_CLOSE;
        }
        return open ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE;
    }
}
