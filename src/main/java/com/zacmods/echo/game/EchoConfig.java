package com.zacmods.echo.game;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import xyz.nucleoid.plasmid.api.game.common.config.WaitingLobbyConfig;

import java.util.Optional;

/**
 * Everything that can be tuned from a game config JSON
 * (data/echo/plasmid/game/*.json).
 *
 * @param map   optional map template id; when present it is used instead of a built-in arena
 * @param arena which built-in arena to generate when no map template is given: "courtyard" or "skybridge"
 */
public record EchoConfig(
        WaitingLobbyConfig players,
        Optional<Identifier> map,
        String arena,
        int roundSeconds,
        int captureSeconds,
        int winsNeeded,
        int countdownSeconds,
        int arrows,
        float ghostHealth,
        int protectionLevel
) {
    public static final MapCodec<EchoConfig> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            WaitingLobbyConfig.CODEC.fieldOf("players").forGetter(EchoConfig::players),
            Identifier.CODEC.optionalFieldOf("map").forGetter(EchoConfig::map),
            Codec.STRING.optionalFieldOf("arena", "courtyard").forGetter(EchoConfig::arena),
            Codec.INT.optionalFieldOf("round_seconds", 180).forGetter(EchoConfig::roundSeconds),
            Codec.INT.optionalFieldOf("capture_seconds", 5).forGetter(EchoConfig::captureSeconds),
            Codec.INT.optionalFieldOf("wins_needed", 4).forGetter(EchoConfig::winsNeeded),
            Codec.INT.optionalFieldOf("countdown_seconds", 3).forGetter(EchoConfig::countdownSeconds),
            Codec.INT.optionalFieldOf("arrows", 64).forGetter(EchoConfig::arrows),
            Codec.FLOAT.optionalFieldOf("ghost_health", 16.0F).forGetter(EchoConfig::ghostHealth),
            Codec.INT.optionalFieldOf("protection_level", 2).forGetter(EchoConfig::protectionLevel)
    ).apply(instance, EchoConfig::new));

    public int roundTicks() {
        return this.roundSeconds * 20;
    }

    public int captureTicks() {
        return this.captureSeconds * 20;
    }

    public int countdownTicks() {
        return this.countdownSeconds * 20;
    }
}
