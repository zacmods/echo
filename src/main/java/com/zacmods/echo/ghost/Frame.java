package com.zacmods.echo.ghost;

/**
 * One tick of one player's state.
 */
public record Frame(
        double x, double y, double z,
        float yaw, float pitch, float headYaw, float bodyYaw,
        boolean sneaking,
        HeldItem held
) {
    public enum HeldItem {
        NONE, SWORD, BOW
    }
}
