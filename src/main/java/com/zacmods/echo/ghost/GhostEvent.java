package com.zacmods.echo.ghost;

/**
 * Something a player did on a given tick that a ghost must repeat.
 */
public sealed interface GhostEvent permits GhostEvent.Swing, GhostEvent.ArrowShot {

    /** A main-hand swing, whether or not it hit anything. */
    record Swing() implements GhostEvent {
    }

    /**
     * A bow shot. The direction comes from the frame on the same tick.
     *
     * @param power bow draw power from 0 to 1, as vanilla computes it
     */
    record ArrowShot(float power) implements GhostEvent {
    }
}
