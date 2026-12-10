package com.zacmods.echo.game;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Each player's chosen sword, kept in memory while the server runs so it carries over
 * between matches. Set from the Echo Arcade menu or the lobby hotbar.
 */
public final class SwordChoices {
    private static final Map<UUID, SwordTier> CHOICES = new ConcurrentHashMap<>();

    private SwordChoices() {
    }

    public static SwordTier get(UUID player) {
        return CHOICES.getOrDefault(player, SwordTier.DEFAULT);
    }

    /** Moves the player to the next sword and returns it. */
    public static SwordTier cycle(UUID player) {
        return CHOICES.merge(player, SwordTier.DEFAULT.next(), (current, ignored) -> current.next());
    }
}
