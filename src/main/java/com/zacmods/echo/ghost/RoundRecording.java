package com.zacmods.echo.ghost;

import com.mojang.authlib.GameProfile;
import com.zacmods.echo.game.Side;
import com.zacmods.echo.game.SwordTier;

import java.util.List;
import java.util.Map;

/**
 * One player's finished round, ready to be replayed as a ghost.
 */
public record RoundRecording(
        int round,
        Side side,
        String playerName,
        GameProfile profile,
        SwordTier sword,
        int shards,
        List<Frame> frames,
        Map<Integer, List<GhostEvent>> eventsByTick
) {
    public List<GhostEvent> eventsAt(int tick) {
        return this.eventsByTick.getOrDefault(tick, List.of());
    }

    public int length() {
        return this.frames.size();
    }
}
