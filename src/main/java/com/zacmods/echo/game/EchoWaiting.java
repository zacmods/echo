package com.zacmods.echo.game;

import com.zacmods.echo.game.map.EchoMap;
import com.zacmods.echo.game.map.EchoMapBuilder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import xyz.nucleoid.fantasy.RuntimeLevelConfig;
import xyz.nucleoid.plasmid.api.game.GameOpenContext;
import xyz.nucleoid.plasmid.api.game.GameOpenProcedure;
import xyz.nucleoid.plasmid.api.game.GameResult;
import xyz.nucleoid.plasmid.api.game.common.GameWaitingLobby;
import xyz.nucleoid.plasmid.api.game.event.GameActivityEvents;
import xyz.nucleoid.plasmid.api.game.event.GamePlayerEvents;
import xyz.nucleoid.plasmid.api.game.event.GameWaitingLobbyEvents;
import xyz.nucleoid.plasmid.api.game.player.JoinIntent;
import xyz.nucleoid.plasmid.api.game.player.JoinOffer;
import xyz.nucleoid.plasmid.api.game.rule.GameRuleType;
import xyz.nucleoid.stimuli.event.EventResult;
import xyz.nucleoid.stimuli.event.player.PlayerDeathEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The lobby: builds the arena world and waits for two players.
 */
public final class EchoWaiting {
    private EchoWaiting() {
    }

    public static GameOpenProcedure open(GameOpenContext<EchoConfig> context) {
        EchoConfig config = context.config();
        EchoMap map = EchoMapBuilder.create(config, context.server());

        RuntimeLevelConfig levelConfig = new RuntimeLevelConfig()
                .setGenerator(map.asGenerator(context.server()));

        return context.openWithLevel(levelConfig, (activity, level) -> {
            GameWaitingLobby.addTo(activity, config.players());

            activity.listen(GameWaitingLobbyEvents.BUILD_UI_LAYOUT, (layout, player) -> {
                if (activity.getGameSpace().getPlayers().participants().contains(player)) {
                    layout.addLeading(new SwordPicker(activity.getGameSpace(), player, layout));
                }
            });

            activity.deny(GameRuleType.PVP);
            activity.deny(GameRuleType.BREAK_BLOCKS);
            activity.deny(GameRuleType.PLACE_BLOCKS);
            activity.deny(GameRuleType.HUNGER);
            activity.deny(GameRuleType.FALL_DAMAGE);
            activity.deny(GameRuleType.CRAFTING);
            activity.deny(GameRuleType.THROW_ITEMS);

            activity.listen(GamePlayerEvents.OFFER, JoinOffer::accept);
            activity.listen(GamePlayerEvents.ACCEPT, acceptor -> acceptor
                    .teleport(level, map.lobbyPos())
                    .thenRunForEach((player, intent) -> player.setGameMode(
                            intent == JoinIntent.SPECTATE ? GameType.SPECTATOR : GameType.ADVENTURE)));

            activity.listen(PlayerDeathEvent.EVENT, (ServerPlayer player, DamageSource source) -> {
                player.setHealth(20.0F);
                Vec3 pos = map.lobbyPos();
                player.teleportTo(pos.x, pos.y, pos.z);
                return EventResult.DENY;
            });

            activity.listen(GameActivityEvents.REQUEST_START, () -> {
                // Lock in each player's sword for the whole match
                Map<UUID, SwordTier> swords = new HashMap<>();
                for (var player : activity.getGameSpace().getPlayers().participants()) {
                    swords.put(player.getUUID(), SwordChoices.get(player.getUUID()));
                }
                EchoActive.open(config, activity.getGameSpace(), level, map, Map.copyOf(swords));
                return GameResult.ok();
            });
        });
    }
}
