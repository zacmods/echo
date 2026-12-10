package com.zacmods.echo.block;

import com.zacmods.echo.Echo;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.plasmid.api.game.GameResult;
import xyz.nucleoid.plasmid.api.game.GameSpace;
import xyz.nucleoid.plasmid.api.game.GameSpaceManager;
import xyz.nucleoid.plasmid.api.game.config.GameConfig;
import xyz.nucleoid.plasmid.api.game.player.GamePlayerJoiner;
import xyz.nucleoid.plasmid.api.game.player.JoinIntent;
import xyz.nucleoid.plasmid.api.registry.PlasmidRegistryKeys;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Joining and opening Echo matches for the Arcade menu: join a match on the chosen arena
 * that still has room, otherwise open a new one and join it.
 */
final class ArcadeJoin {
    /** Matches being opened right now, so two quick clicks on one arena share a match. */
    private static final Map<Holder<GameConfig<?>>, CompletableFuture<GameSpace>> OPENING = new HashMap<>();

    private ArcadeJoin() {
    }

    /** Every installed Echo arena, in the order the game registry lists them. */
    static List<Holder<GameConfig<?>>> arenas(MinecraftServer server) {
        return server.registryAccess()
                .lookupOrThrow(PlasmidRegistryKeys.GAME_CONFIG)
                .listElements()
                .filter(entry -> entry.value().type() == Echo.TYPE)
                .<Holder<GameConfig<?>>>map(entry -> entry)
                .toList();
    }

    /** A match on this arena with a player waiting for an opponent, if there is one. */
    static @Nullable GameSpace waitingMatch(Holder<GameConfig<?>> arena) {
        for (GameSpace gameSpace : GameSpaceManager.get().getOpenGameSpaces()) {
            if (gameSpace.getMetadata().isSourceConfig(arena)
                    && gameSpace.getPlayers().participants().size() == 1) {
                return gameSpace;
            }
        }
        return null;
    }

    static void joinOrOpen(ServerPlayer player, Holder<GameConfig<?>> arena) {
        GameSpaceManager manager = GameSpaceManager.get();
        if (manager.inGame(player)) {
            return;
        }

        // Join a match on this arena that still has room
        for (GameSpace gameSpace : manager.getOpenGameSpaces()) {
            if (gameSpace.getMetadata().isSourceConfig(arena)
                    && GamePlayerJoiner.tryJoin(player, gameSpace, JoinIntent.PLAY).isOk()) {
                return;
            }
        }

        // None has room: open a new match on it
        MinecraftServer server = player.level().getServer();
        CompletableFuture<GameSpace> opening = OPENING.get(arena);
        if (opening == null || opening.isCompletedExceptionally()) {
            opening = manager.open(arena);
            OPENING.put(arena, opening);
        }
        opening.handleAsync((gameSpace, throwable) -> {
            OPENING.remove(arena);
            GameResult result = gameSpace != null
                    ? GamePlayerJoiner.tryJoin(player, gameSpace, JoinIntent.PLAY)
                    : GamePlayerJoiner.handleJoinException(throwable);
            if (result.isError()) {
                player.sendSystemMessage(result.errorCopy().withStyle(ChatFormatting.RED));
            }
            return null;
        }, server);
    }
}
