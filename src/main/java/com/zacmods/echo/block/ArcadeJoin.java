package com.zacmods.echo.block;

import com.zacmods.echo.Echo;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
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

import java.util.concurrent.CompletableFuture;

/**
 * What the Echo Arcade does on click: join an Echo match that still has room,
 * otherwise open a new one and join it. Same behavior as a Plasmid concurrent game portal.
 */
final class ArcadeJoin {
    private static final ResourceKey<GameConfig<?>> GAME = ResourceKey.create(PlasmidRegistryKeys.GAME_CONFIG, Echo.id("echo"));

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
        Holder<GameConfig<?>> config = server.registryAccess()
                .lookupOrThrow(PlasmidRegistryKeys.GAME_CONFIG)
                .get(GAME)
                .orElse(null);
        if (config == null) {
            player.sendSystemMessage(Component.literal("The Echo game config is missing.").withStyle(ChatFormatting.RED));
            return;
        }

        // Join a match that is still waiting for players
        for (GameSpace gameSpace : manager.getOpenGameSpaces()) {
            if (gameSpace.getMetadata().isSourceConfig(config)
                    && GamePlayerJoiner.tryJoin(player, gameSpace, JoinIntent.PLAY).isOk()) {
                return;
            }
        }

        // None has room: open a new one
        if (opening == null || opening.isCompletedExceptionally()) {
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
