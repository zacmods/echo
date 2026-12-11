package com.zacmods.echo.ghost;

/**
 * Something a player did on a given tick that a ghost must repeat.
 */
public sealed interface GhostEvent permits GhostEvent.Swing, GhostEvent.ArrowShot, GhostEvent.Openable, GhostEvent.TntThrow {

    /** A main-hand swing, whether or not it hit anything. */
    record Swing() implements GhostEvent {
    }

    /**
     * A bow shot. The direction comes from the frame on the same tick.
     *
     * @param power    bow draw power from 0 to 1, as vanilla computes it
     * @param spectral whether the player fired a spectral arrow; the ghost does too if it has one
     */
    record ArrowShot(float power, boolean spectral) implements GhostEvent {
    }

    /** A thrown TNT. The ghost throws one too if it picked up TNT this round. */
    record TntThrow() implements GhostEvent {
    }

    /**
     * A door, trapdoor or fence gate the player opened or closed.
     *
     * @param open the state the player left it in
     */
    record Openable(net.minecraft.core.BlockPos pos, boolean open) implements GhostEvent {
    }
}
