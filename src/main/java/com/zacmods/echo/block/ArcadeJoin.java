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

import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * What the Echo Arcade does on click: join an Echo match (on any arena) that still has room,
 * otherwise open a new match on a random arena and join it.
 */
final class ArcadeJoin {
    /** A match being opened right now, so two quick clicks share it instead of opening two. */
    private static @Nullable CompletableFuture<GameSpace> opening;

    private ArcadeJoin() {
    }

    static void joinOrOpen(ServerPlayer player) {
        GameSpaceManager manager = GameSpaceManager.get();
        if (manager.inGame(player)) {
            return;
        }

        MinecraftServer server = player.level().getServer();

        // Join a match that is still waiting for players, whichever arena it is on
        for (GameSpace gameSpace : manager.getOpenGameSpaces()) {
            if (gameSpace.getMetadata().sourceConfig().value().type() == Echo.TYPE
                    && GamePlayerJoiner.tryJoin(player, gameSpace, JoinIntent.PLAY).isOk()) {
                return;
            }
        }

        // None has room: open a new match on a random arena
        if (opening == null || opening.isCompletedExceptionally()) {
            List<? extends Holder<GameConfig<?>>> arenas = server.registryAccess()
                    .lookupOrThrow(PlasmidRegistryKeys.GAME_CONFIG)
                    .listElements()
                    .filter(entry -> entry.value().type() == Echo.TYPE)
                    .toList();
            if (arenas.isEmpty()) {
                player.sendSystemMessage(Component.literal("No Echo arenas are installed.").withStyle(ChatFormatting.RED));
                return;
            }
            Holder<GameConfig<?>> config = arenas.get(player.getRandom().nextInt(arenas.size()));
            opening = manager.open(config);
        }
        opening.handleAsync((gameSpace, throwable) -> {
            opening = null;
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
