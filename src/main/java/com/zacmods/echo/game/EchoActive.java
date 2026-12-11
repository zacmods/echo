package com.zacmods.echo.game;

import com.zacmods.echo.game.map.EchoMap;
import com.zacmods.echo.ghost.ArrowKind;
import com.zacmods.echo.ghost.Ghost;
import com.zacmods.echo.ghost.GhostCombat;
import com.zacmods.echo.ghost.Recorder;
import com.zacmods.echo.ghost.RoundRecording;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.plasmid.api.game.GameCloseReason;
import xyz.nucleoid.plasmid.api.game.GameSpace;
import xyz.nucleoid.plasmid.api.game.common.GlobalWidgets;
import xyz.nucleoid.plasmid.api.game.common.team.GameTeamConfig;
import xyz.nucleoid.plasmid.api.game.common.team.GameTeamKey;
import xyz.nucleoid.plasmid.api.game.common.team.TeamManager;
import xyz.nucleoid.plasmid.api.game.common.widget.SidebarWidget;
import xyz.nucleoid.plasmid.api.game.event.GameActivityEvents;
import xyz.nucleoid.plasmid.api.game.event.GamePlayerEvents;
import xyz.nucleoid.plasmid.api.game.player.JoinOffer;
import xyz.nucleoid.plasmid.api.game.player.PlayerIterable;
import xyz.nucleoid.plasmid.api.game.rule.GameRuleType;
import xyz.nucleoid.stimuli.event.EventResult;
import xyz.nucleoid.stimuli.event.block.BlockUseEvent;
import xyz.nucleoid.stimuli.event.item.ItemUseEvent;
import xyz.nucleoid.stimuli.event.world.ExplosionDetonatedEvent;
import xyz.nucleoid.stimuli.event.entity.EntityDamageEvent;
import xyz.nucleoid.stimuli.event.entity.EntityDeathEvent;
import xyz.nucleoid.stimuli.event.player.PlayerDeathEvent;
import xyz.nucleoid.stimuli.event.player.PlayerRegenerateEvent;
import xyz.nucleoid.stimuli.event.player.PlayerSwingHandEvent;
import xyz.nucleoid.stimuli.event.projectile.ArrowFireEvent;
import xyz.nucleoid.stimuli.event.projectile.ProjectileHitEvent;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The match: countdown, round, round end, repeated until one side has enough wins.
 */
public final class EchoActive {
    private static final int ROUND_END_TICKS = 60;
    private static final int MATCH_END_TICKS = 200;

    private enum Phase { COUNTDOWN, ROUND, ROUND_END, MATCH_END }

    private final EchoConfig config;
    private final GameSpace gameSpace;
    private final ServerLevel level;
    private final EchoMap map;
    private final Map<UUID, SwordTier> swords;
    /** This match's colors, picked once so they stay the same for every round. */
    private final Map<Side, TeamColor> colors = new java.util.EnumMap<>(Side.class);
    private SidebarWidget sidebar;
    private TeamManager teams;
    private Pickups pickups;
    /** Tick of each player's last TNT throw, so one click never throws twice. */
    private final Map<UUID, Long> lastTntThrow = new HashMap<>();
    /** Every door, trapdoor and fence gate in the map as built, restored before each round. */
    private final Map<BlockPos, net.minecraft.world.level.block.state.BlockState> openables = new java.util.HashMap<>();

    private final EnumMap<Side, UUID> players = new EnumMap<>(Side.class);
    private final Map<UUID, Side> sideById = new HashMap<>();
    private final EnumMap<Side, Integer> wins = new EnumMap<>(Side.class);
    private final EnumMap<Side, Integer> capture = new EnumMap<>(Side.class);

    private final List<RoundRecording> recordings = new ArrayList<>();
    private final List<Ghost> ghosts = new ArrayList<>();
    private final Map<UUID, Ghost> ghostByEntity = new HashMap<>();
    private final Recorder recorder = new Recorder();
    private final GhostCombat combat;

    private Phase phase = Phase.COUNTDOWN;
    private int phaseTicks;
    private int round;
    private @Nullable Side matchWinner;

    private EchoActive(EchoConfig config, GameSpace gameSpace, ServerLevel level, EchoMap map, Map<UUID, SwordTier> swords) {
        this.config = config;
        this.swords = swords;
        TeamColor[] pair = TeamColor.pickPair(level.getRandom());
        this.colors.put(Side.A, pair[0]);
        this.colors.put(Side.B, pair[1]);
        this.gameSpace = gameSpace;
        this.level = level;
        this.map = map;
        this.combat = new GhostCombat(level, this::sideOf);
        for (Side side : Side.values()) {
            this.wins.put(side, 0);
            this.capture.put(side, 0);
        }
    }

    public static void open(EchoConfig config, GameSpace gameSpace, ServerLevel level, EchoMap map, Map<UUID, SwordTier> swords) {
        gameSpace.setActivity(activity -> {
            EchoActive active = new EchoActive(config, gameSpace, level, map, swords);

            GlobalWidgets widgets = GlobalWidgets.addTo(activity);
            active.sidebar = widgets.addSidebar(Component.literal("ECHO").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            active.teams = TeamManager.addTo(activity);

            activity.allow(GameRuleType.PVP);
            activity.deny(GameRuleType.BREAK_BLOCKS);
            activity.deny(GameRuleType.PLACE_BLOCKS);
            activity.deny(GameRuleType.HUNGER);
            activity.deny(GameRuleType.SATURATED_REGENERATION);
            activity.deny(GameRuleType.FALL_DAMAGE);
            activity.deny(GameRuleType.CRAFTING);
            activity.deny(GameRuleType.THROW_ITEMS);
            activity.deny(GameRuleType.PICKUP_ITEMS);
            activity.deny(GameRuleType.MODIFY_ARMOR);
            activity.deny(GameRuleType.SWAP_OFFHAND);
            activity.deny(GameRuleType.PORTALS);

            activity.listen(GameActivityEvents.ENABLE, active::onEnable);
            activity.listen(GameActivityEvents.TICK, active::tick);
            activity.listen(GameActivityEvents.DESTROY, reason -> active.removeGhosts());

            activity.listen(GamePlayerEvents.OFFER, JoinOffer::acceptSpectators);
            activity.listen(GamePlayerEvents.ACCEPT, acceptor -> acceptor
                    .teleport(level, map.spectatorPos())
                    .thenRunForEach(player -> player.setGameMode(GameType.SPECTATOR)));
            activity.listen(GamePlayerEvents.REMOVE, active::onPlayerRemoved);

            activity.listen(PlayerDeathEvent.EVENT, active::onPlayerDeath);
            activity.listen(PlayerRegenerateEvent.EVENT, (player, amount) -> EventResult.DENY);
            activity.listen(EntityDamageEvent.EVENT, active::onEntityDamage);
            activity.listen(EntityDeathEvent.EVENT, active::onEntityDeath);
            activity.listen(ProjectileHitEvent.ENTITY, active::onProjectileHit);
            activity.listen(PlayerSwingHandEvent.EVENT, active::onSwing);
            activity.listen(ArrowFireEvent.EVENT, active::onArrowFire);
            activity.listen(BlockUseEvent.EVENT, active::onUseBlock);
            activity.listen(ItemUseEvent.EVENT, active::onUseItem);
            // Explosions hurt, but never change the map: ghosts depend on it staying the same
            activity.listen(ExplosionDetonatedEvent.EVENT, (explosion, blocks) -> {
                blocks.clear();
                return EventResult.PASS;
            });
        });
    }

    // ---------------------------------------------------------------- lifecycle

    private void onEnable() {
        this.paintSpawnPads();
        this.pickups = new Pickups(this.level, this.map);
        this.findOpenables();
        for (Side side : Side.values()) {
            this.teams.addTeam(teamKey(side), GameTeamConfig.builder()
                    .setName(this.label(side))
                    .setColors(GameTeamConfig.Colors.from(this.colors.get(side).dyeColor()))
                    .build());
        }
        Side next = Side.A;
        for (ServerPlayer player : this.gameSpace.getPlayers().participants()) {
            if (next == null) {
                this.makeSpectator(player);
                continue;
            }
            this.players.put(next, player.getUUID());
            this.teams.addPlayerTo(player, teamKey(next));
            this.sideById.put(player.getUUID(), next);
            player.sendSystemMessage(Component.literal("You are ").append(this.label(next))
                    .append(Component.literal(". First to " + this.config.winsNeeded() + " round wins takes the match.")));
            this.gameSpace.getPlayers().sendMessage(this.label(next).append(Component.literal(": " + player.getName().getString() + " with a ")
                    .withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(this.swordOf(player).displayName() + " sword").withStyle(ChatFormatting.GOLD)));
            next = next == Side.A ? Side.B : null;
        }

        if (this.players.size() < 2) {
            this.gameSpace.getPlayers().sendMessage(Component.literal("Echo needs two players.").withStyle(ChatFormatting.RED));
            this.gameSpace.close(GameCloseReason.CANCELED);
            return;
        }

        this.startCountdown();
    }

    private void tick() {
        int t = this.phaseTicks++;

        switch (this.phase) {
            case COUNTDOWN -> this.tickCountdown(t);
            case ROUND -> this.tickRound(t);
            case ROUND_END -> {
                if (t >= ROUND_END_TICKS) {
                    if (this.matchWinner != null) {
                        this.finishMatch();
                    } else {
                        this.startCountdown();
                    }
                }
            }
            case MATCH_END -> {
                if (t >= MATCH_END_TICKS) {
                    this.gameSpace.close(GameCloseReason.FINISHED);
                }
            }
        }

        if (t % 10 == 0) {
            this.updateSidebar();
        }
    }

    // ---------------------------------------------------------------- countdown

    private void startCountdown() {
        this.round++;
        this.phase = Phase.COUNTDOWN;
        this.phaseTicks = 0;
        this.restoreOpenables();
        for (Side side : Side.values()) {
            this.capture.put(side, 0);
        }

        this.clearArrows();
        this.removeGhosts();
        for (RoundRecording recording : this.recordings) {
            Ghost ghost = new Ghost(recording, this.colors.get(recording.side()));
            ghost.spawn(this.level, this.config.ghostHealth());
            if (ghost.entity() != null) {
                this.ghosts.add(ghost);
                this.ghostByEntity.put(ghost.entity().getUUID(), ghost);
                this.sideById.put(ghost.entity().getUUID(), ghost.side());
            }
        }

        for (Side side : Side.values()) {
            ServerPlayer player = this.player(side);
            if (player != null) {
                this.resetPlayer(player, side);
            }
        }

        int ghostCount = this.ghosts.size();
        MutableComponent subtitle = Component.literal(ghostCount == 0 ? "No ghosts yet" : ghostCount + " ghosts in play").withStyle(ChatFormatting.GRAY);
        Component matchPoint = this.matchPointText();
        if (matchPoint != null) {
            subtitle.append(Component.literal("  ·  ").withStyle(ChatFormatting.DARK_GRAY)).append(matchPoint);
        }
        this.gameSpace.getPlayers().showTitle(
                Component.literal("Round " + this.round).withStyle(ChatFormatting.GOLD),
                subtitle,
                5, 40, 10);
        if (ghostCount > 0) {
            this.gameSpace.getPlayers().playSound(SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 0.6F, 0.7F);
        }
        this.updateSidebar();
    }

    private void tickCountdown(int t) {
        // Hold players on their spawn until the round starts
        for (Side side : Side.values()) {
            ServerPlayer player = this.player(side);
            if (player == null) {
                continue;
            }
            Vec3 spawn = this.map.spawnPos(side, this.round);
            double dx = player.getX() - spawn.x;
            double dz = player.getZ() - spawn.z;
            if (dx * dx + dz * dz > 0.0625) {
                player.teleportTo(this.level, spawn.x, spawn.y, spawn.z, Set.of(), player.getYRot(), player.getXRot(), false);
            }
        }

        int countdown = this.config.countdownTicks();
        if (t >= countdown) {
            this.beginRound();
            return;
        }
        if ((countdown - t) % 20 == 0) {
            int seconds = (countdown - t) / 20;
            this.gameSpace.getPlayers().showTitle(Component.literal(String.valueOf(seconds)).withStyle(ChatFormatting.YELLOW), 0, 20, 0);
            this.gameSpace.getPlayers().playSound(SoundEvents.NOTE_BLOCK_HAT.value());
        }
    }

    // ---------------------------------------------------------------- round

    private void beginRound() {
        this.phase = Phase.ROUND;
        this.phaseTicks = 0;

        Map<ServerPlayer, Side> live = new LinkedHashMap<>();
        for (Side side : Side.values()) {
            ServerPlayer player = this.player(side);
            if (player != null) {
                live.put(player, side);
                this.giveRoundEffects(player);
            }
        }
        this.recorder.start(live, this::swordOf);
        this.pickups.refill();

        this.gameSpace.getPlayers().showTitle(Component.literal("GO").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), 0, 15, 5);
        this.gameSpace.getPlayers().playSound(SoundEvents.NOTE_BLOCK_PLING.value());
    }

    private void tickRound(int t) {
        if (t == 1) {
            // In case Health Boost's extra hearts weren't counted yet when beginRound filled them
            for (Side side : Side.values()) {
                ServerPlayer player = this.player(side);
                if (player != null) {
                    player.setHealth(player.getMaxHealth());
                }
            }
        }
        this.recorder.capture(t);
        for (Ghost ghost : this.ghosts) {
            ghost.tick(t, this.combat);
        }
        this.pickups.tick(t, this.collectors());

        for (Side side : Side.values()) {
            ServerPlayer player = this.player(side);
            if (player != null && this.map.isOutOfBounds(player.position())) {
                this.endRound(side.other(), player.getName().getString() + " left the arena");
                return;
            }
        }

        Side captured = this.tickCore(t);
        if (captured != null) {
            this.endRound(captured, this.label(captured).getString() + " captured the Core");
            return;
        }

        int ticksLeft = this.config.roundTicks() - t;
        if (ticksLeft <= 100 && ticksLeft > 0 && ticksLeft % 20 == 0) {
            this.gameSpace.getPlayers().sendActionBar(Component.literal(ticksLeft / 20 + "s left").withStyle(ChatFormatting.RED, ChatFormatting.BOLD));
            this.gameSpace.getPlayers().playSound(SoundEvents.NOTE_BLOCK_HAT.value(), SoundSource.PLAYERS, 1.0F, 1.6F);
        }

        if (t + 1 >= this.config.roundTicks()) {
            int a = this.capture.get(Side.A);
            int b = this.capture.get(Side.B);
            Side leader = a > b ? Side.A : b > a ? Side.B : null;
            this.endRound(leader, leader == null ? "Time ran out, tied on the Core" : "Time ran out, " + this.label(leader).getString() + " was holding the Core");
        }
    }

    /**
     * Capture is counted in half-ticks: a side's live player on the Core adds 2 per tick,
     * and ghosts with no live player add 1, so ghosts alone take twice as long.
     */
    private static final int LIVE_RATE = 2;
    private static final int GHOST_RATE = 1;

    private int captureGoal() {
        return this.config.captureTicks() * LIVE_RATE;
    }

    /** Counts live players and living ghosts on the Core; returns the side that just finished capturing. */
    private @Nullable Side tickCore(int t) {
        AABB core = this.map.coreBox();
        Map<Side, Integer> rate = new java.util.EnumMap<>(Side.class);

        for (Side side : Side.values()) {
            ServerPlayer player = this.player(side);
            if (player != null && player.isAlive() && !player.isSpectator() && core.intersects(player.getBoundingBox())) {
                rate.put(side, LIVE_RATE);
            }
        }
        for (Ghost ghost : this.ghosts) {
            if (ghost.isActive() && core.intersects(ghost.entity().getBoundingBox())) {
                rate.merge(ghost.side(), GHOST_RATE, Math::max);
            }
        }
        boolean a = rate.containsKey(Side.A);
        boolean b = rate.containsKey(Side.B);

        // A side's capture resets as soon as nobody from that side is on the Core.
        // While both sides are on it, progress pauses.
        if (!a) {
            this.capture.put(Side.A, 0);
        }
        if (!b) {
            this.capture.put(Side.B, 0);
        }

        if (a != b) {
            Side holder = a ? Side.A : Side.B;
            int before = this.capture.get(holder);
            int progress = this.capture.merge(holder, rate.get(holder), Integer::sum);
            int step = LIVE_RATE * 20;   // one full-speed second
            if (t % 4 == 0) {
                Vec3 c = core.getCenter();
                this.level.sendParticles(ParticleTypes.END_ROD, c.x, core.minY + 0.2, c.z, 4, 1.0, 0.1, 1.0, 0.01);
            }
            if (progress / step > before / step && progress < this.captureGoal()) {
                // Rising chime for each second's worth of capture, higher as it nears completion
                float pitch = 0.6F + 1.2F * progress / (float) this.captureGoal();
                this.gameSpace.getPlayers().playSound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8F, pitch);
            }
            if (progress >= this.captureGoal()) {
                return holder;
            }
        }

        // Leave the "Xs left" warning on screen for half a second before the Core status returns
        int ticksLeft = this.config.roundTicks() - t;
        boolean warning = ticksLeft <= 100 && (ticksLeft % 20 == 0 || ticksLeft % 20 >= 10);
        if (t % 4 == 0 && !warning) {
            this.gameSpace.getPlayers().sendActionBar(this.coreStatus(a, b));
        }
        return null;
    }

    private Component coreStatus(boolean a, boolean b) {
        MutableComponent text = Component.literal("Core  ");
        // Shown as seconds of a live player's capture, so ghosts alone count up at half speed
        float perSecond = LIVE_RATE * 20.0F;
        text.append(this.label(Side.A).append(String.format(" %.1fs", this.capture.get(Side.A) / perSecond)));
        text.append(Component.literal("  |  ").withStyle(ChatFormatting.DARK_GRAY));
        text.append(this.label(Side.B).append(String.format(" %.1fs", this.capture.get(Side.B) / perSecond)));
        if (a && b) {
            text.append(Component.literal("  contested").withStyle(ChatFormatting.YELLOW));
        }
        text.append(Component.literal("  /  " + this.config.captureSeconds() + "s").withStyle(ChatFormatting.GRAY));
        return text;
    }

    private void endRound(@Nullable Side winner, String reason) {
        if (this.phase != Phase.ROUND) {
            return;
        }
        this.phase = Phase.ROUND_END;
        this.phaseTicks = 0;
        this.pickups.clear();
        this.recordings.addAll(this.recorder.finish(this.round));

        Component title;
        if (winner != null) {
            int total = this.wins.merge(winner, 1, Integer::sum);
            title = this.label(winner).append(Component.literal(" wins round " + this.round));
            if (total >= this.config.winsNeeded()) {
                this.matchWinner = winner;
            }
        } else {
            title = Component.literal("Round " + this.round + " is a draw").withStyle(ChatFormatting.GRAY);
        }

        Component subtitle = Component.literal(reason).withStyle(ChatFormatting.GRAY);
        for (ServerPlayer viewer : this.gameSpace.getPlayers()) {
            Side side = this.liveSideOf(viewer);
            PlayerIterable one = only(viewer);
            if (side == null || winner == null) {
                // Spectators and draws: neutral title
                one.showTitle(title, subtitle, 5, 50, 10);
                one.playSound(winner == null ? SoundEvents.NOTE_BLOCK_BASS.value() : SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            } else if (side == winner) {
                one.showTitle(Component.literal("Round won").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD), subtitle, 5, 50, 10);
                one.playSound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            } else {
                one.showTitle(Component.literal("Round lost").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), subtitle, 5, 50, 10);
                one.playSound(SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.PLAYERS, 1.0F, 0.5F);
            }
        }
        this.gameSpace.getPlayers().sendMessage(Component.literal("» ").withStyle(ChatFormatting.DARK_GRAY)
                .append(title).append(Component.literal(" (" + reason + ")").withStyle(ChatFormatting.GRAY)));
        this.updateSidebar();
    }

    private void finishMatch() {
        this.phase = Phase.MATCH_END;
        this.phaseTicks = 0;
        this.pickups.clear();
        this.removeGhosts();
        this.clearArrows();

        Side winner = this.matchWinner;
        if (winner == null) {
            return;
        }
        ServerPlayer player = this.player(winner);
        String name = player != null ? player.getName().getString() : this.label(winner).getString();
        Component title = Component.literal(name + " wins Echo!").withStyle(this.color(winner), ChatFormatting.BOLD);
        Component score = Component.literal(this.wins.get(Side.A) + " - " + this.wins.get(Side.B)).withStyle(ChatFormatting.GRAY);
        this.gameSpace.getPlayers().showTitle(title, score, 10, 80, 20);
        this.gameSpace.getPlayers().sendMessage(title);
        this.gameSpace.getPlayers().playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE);
        this.updateSidebar();
    }

    // ---------------------------------------------------------------- events

    private EventResult onPlayerDeath(ServerPlayer player, DamageSource source) {
        player.setHealth(player.getMaxHealth());
        Side side = this.sideOf(player);
        if (this.phase == Phase.ROUND && side != null) {
            this.endRound(side.other(), player.getName().getString() + " was killed");
        }
        return EventResult.DENY;
    }

    private EventResult onEntityDamage(LivingEntity victim, DamageSource source, float amount) {
        Side victimSide = this.sideOf(victim);
        if (victimSide == null) {
            return EventResult.PASS;
        }
        if (this.phase != Phase.ROUND) {
            return EventResult.DENY;
        }
        Entity attacker = source.getEntity();
        if (attacker != null && this.sideOf(attacker) == victimSide) {
            return EventResult.DENY; // no friendly fire, including from your own ghosts
        }
        return EventResult.PASS;
    }

    private EventResult onEntityDeath(LivingEntity entity, DamageSource source) {
        Ghost ghost = this.ghostByEntity.get(entity.getUUID());
        if (ghost == null) {
            return EventResult.PASS;
        }
        ghost.kill();
        this.gameSpace.getPlayers().sendMessage(Component.literal("✖ ").withStyle(ChatFormatting.DARK_GRAY)
                .append(this.label(ghost.side())).append(Component.literal(" ghost from round " + ghost.round() + " destroyed").withStyle(ChatFormatting.GRAY)));
        return EventResult.DENY;
    }

    private EventResult onProjectileHit(Projectile projectile, EntityHitResult hit) {
        Entity owner = projectile.getOwner();
        if (owner == null) {
            return EventResult.PASS;
        }
        Side ownerSide = this.sideOf(owner);
        if (ownerSide != null && ownerSide == this.sideOf(hit.getEntity())) {
            return EventResult.DENY; // arrows pass through your own side
        }
        return EventResult.PASS;
    }

    private void onSwing(ServerPlayer player, InteractionHand hand) {
        if (this.phase == Phase.ROUND && hand == InteractionHand.MAIN_HAND) {
            this.recorder.onSwing(player);
        }
    }

    private EventResult onArrowFire(ServerPlayer player, ItemStack tool, ArrowItem arrowItem, int remainingUseTicks, AbstractArrow projectile) {
        if (this.phase != Phase.ROUND) {
            return EventResult.DENY;
        }
        projectile.pickup = AbstractArrow.Pickup.DISALLOWED;
        int charge = tool.getUseDuration(player) - remainingUseTicks;
        ArrowKind kind = projectile instanceof net.minecraft.world.entity.projectile.arrow.SpectralArrow ? ArrowKind.SPECTRAL
                : projectile.getPickupItemStackOrigin().is(Items.TIPPED_ARROW) ? ArrowKind.HARMING
                : ArrowKind.NORMAL;
        this.recorder.onArrow(player, BowItem.getPowerForTime(charge), kind);
        return EventResult.PASS;
    }

    private void onPlayerRemoved(ServerPlayer player) {
        Side side = this.sideOf(player);
        if (side == null || !player.getUUID().equals(this.players.get(side))) {
            return;
        }
        this.players.remove(side);
        if (this.phase != Phase.MATCH_END) {
            this.gameSpace.getPlayers().sendMessage(Component.literal(player.getName().getString() + " left the match.").withStyle(ChatFormatting.GRAY));
            this.matchWinner = side.other();
            this.finishMatch();
        }
    }

    // ---------------------------------------------------------------- helpers

    private static GameTeamKey teamKey(Side side) {
        return new GameTeamKey(side.name().toLowerCase(java.util.Locale.ROOT));
    }

    /**
     * Live players may open and close doors, trapdoors and fence gates during a round; nothing else.
     * Echo toggles the block itself and reports the click as handled, so nothing later in the
     * chain (another mod, say) can undo it.
     */
    private InteractionResult onUseBlock(ServerPlayer player, InteractionHand hand, BlockHitResult hit) {
        BlockPos pos = hit.getBlockPos();
        var state = this.level.getBlockState(pos);
        // Clicking a block while holding TNT throws it, the same as clicking the air
        if (!Openables.is(state) && hand == InteractionHand.MAIN_HAND && player.getMainHandItem().is(Items.TNT)) {
            return this.tryThrowTnt(player, hand);
        }
        if (!Openables.is(state) || hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.FAIL;
        }
        if (this.phase != Phase.ROUND) {
            player.sendOverlayMessage(Component.literal("Doors open once the round starts").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
        if (this.liveSideOf(player) == null) {
            return InteractionResult.FAIL;
        }
        // Sneaking with something in hand doesn't open doors in vanilla either
        if (player.isSecondaryUseActive() && !(player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty())) {
            return InteractionResult.FAIL;
        }

        boolean open = !state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN);
        Openables.set(this.level, pos, open, player);
        this.recorder.recordOpenable(player, pos, open);
        return InteractionResult.SUCCESS;
    }

    private InteractionResult onUseItem(ServerPlayer player, InteractionHand hand) {
        if (player.getItemInHand(hand).is(Items.TNT)) {
            return this.tryThrowTnt(player, hand);
        }
        return InteractionResult.PASS;
    }

    private InteractionResult tryThrowTnt(ServerPlayer player, InteractionHand hand) {
        if (this.phase != Phase.ROUND || this.liveSideOf(player) == null) {
            return InteractionResult.FAIL;
        }
        // World time, not the round's tick count: that restarts every round, which used to
        // make throws early in a round look like repeats of one from the round before
        long now = this.level.getGameTime();
        Long last = this.lastTntThrow.get(player.getUUID());
        if (last != null && now - last < 5) {
            return InteractionResult.FAIL;
        }
        this.lastTntThrow.put(player.getUUID(), now);
        player.getItemInHand(hand).shrink(1);
        ThrownTnt.throwFrom(this.level, player);
        this.recorder.onTntThrow(player);
        return InteractionResult.SUCCESS;
    }

    /** Everyone who can pick things up this tick: live players first, then ghosts in round order. */
    private List<Pickups.Collector> collectors() {
        List<Pickups.Collector> out = new ArrayList<>();
        for (Side side : Side.values()) {
            ServerPlayer player = this.player(side);
            if (player != null) {
                out.add(new Pickups.Collector() {
                    @Override
                    public Vec3 position() {
                        return player.position();
                    }

                    @Override
                    public void collect(PickupType type) {
                        EchoActive.this.giveLivePickup(player, type);
                    }
                });
            }
        }
        for (Ghost ghost : this.ghosts) {
            if (ghost.isActive() && ghost.entity() != null) {
                out.add(new Pickups.Collector() {
                    @Override
                    public Vec3 position() {
                        return ghost.entity() != null ? ghost.entity().position() : null;
                    }

                    @Override
                    public void collect(PickupType type) {
                        ghost.collect(type);
                    }
                });
            }
        }
        return out;
    }

    private void giveLivePickup(ServerPlayer player, PickupType type) {
        switch (type) {
            case ECHO_SHARD -> this.recorder.onShard(player);
            case TNT -> {
                ItemStack tnt = new ItemStack(Items.TNT);
                tnt.set(DataComponents.ITEM_NAME, Component.literal("TNT (right-click to throw)"));
                player.getInventory().add(tnt);
            }
            case SPECTRAL_ARROWS -> this.giveSpecialArrows(player, new ItemStack(Items.SPECTRAL_ARROW, Pickups.SPECTRAL_ARROW_COUNT));
            case HARMING_ARROWS -> this.giveSpecialArrows(player, PickupType.harmingArrows(Pickups.HARMING_ARROW_COUNT));
            case HEALTH -> player.heal(Pickups.HEAL);
        }
        player.sendOverlayMessage(Component.literal(type.displayName() + ": ").withStyle(ChatFormatting.GOLD)
                .append(Component.literal(type.hint()).withStyle(ChatFormatting.GRAY)));
    }

    /** Puts special arrows in the off hand, so the bow fires them before normal arrows. */
    private void giveSpecialArrows(ServerPlayer player, ItemStack arrows) {
        ItemStack offhand = player.getOffhandItem();
        if (ItemStack.isSameItemSameComponents(offhand, arrows)) {
            offhand.grow(arrows.getCount());
            return;
        }
        if (!offhand.isEmpty()) {
            player.getInventory().add(offhand.copy());
        }
        player.setItemSlot(EquipmentSlot.OFFHAND, arrows);
    }

    private void findOpenables() {
        for (BlockPos pos : this.map.bounds()) {
            var state = this.level.getBlockState(pos);
            if (Openables.is(state)) {
                this.openables.put(pos.immutable(), state);
            }
        }
    }

    private void restoreOpenables() {
        this.openables.forEach((pos, state) -> Openables.restore(this.level, pos, state));
    }

    /**
     * Extra life at the start of every round, so there's time to set up and use ghost plays:
     * Health Boost I (12 full hearts), Absorption II (4 more hearts that don't refill),
     * the golden apple's Regeneration II for 5 seconds, then Regeneration I for 2 minutes.
     * resetPlayer clears all of it before the next round.
     */
    private void giveRoundEffects(ServerPlayer player) {
        int wholeRound = this.config.roundTicks() + 20;
        player.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, wholeRound, 0));
        player.setHealth(player.getMaxHealth());
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, wholeRound, 1));
        // The weaker, longer Regeneration takes over when the stronger one ends
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120 * 20, 0));
        player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 5 * 20, 1));
    }

    private MutableComponent label(Side side) {
        return this.colors.get(side).label();
    }

    private ChatFormatting color(Side side) {
        return this.colors.get(side).chatColor();
    }

    /** Recolors the concrete under each side's spawn spots to this match's colors. */
    private void paintSpawnPads() {
        for (Side side : Side.values()) {
            var concrete = this.colors.get(side).concrete();
            for (BlockPos pos : this.map.spawnFloor(side)) {
                if (TeamColor.isConcrete(this.level.getBlockState(pos))) {
                    this.level.setBlockAndUpdate(pos, concrete);
                }
            }
        }
    }

    private static PlayerIterable only(ServerPlayer player) {
        return () -> List.of(player).iterator();
    }

    /** The side this player is the live player for, or null for spectators. */
    private @Nullable Side liveSideOf(ServerPlayer player) {
        Side side = this.sideOf(player);
        return side != null && player.getUUID().equals(this.players.get(side)) ? side : null;
    }

    private void makeSpectator(ServerPlayer player) {
        Vec3 pos = this.map.spectatorPos();
        player.setGameMode(GameType.SPECTATOR);
        player.teleportTo(this.level, pos.x, pos.y, pos.z, Set.of(), player.getYRot(), 60.0F, true);
        player.sendSystemMessage(Component.literal("You are spectating this match.").withStyle(ChatFormatting.GRAY));
    }

    /** "Match point: Blue", "Match point: both", or null when no side is one win away. */
    private @Nullable Component matchPointText() {
        int need = this.config.winsNeeded() - 1;
        boolean a = this.wins.get(Side.A) == need;
        boolean b = this.wins.get(Side.B) == need;
        if (!a && !b) {
            return null;
        }
        MutableComponent text = Component.literal("Match point: ").withStyle(ChatFormatting.GOLD);
        return a && b ? text.append(Component.literal("both").withStyle(ChatFormatting.YELLOW))
                : text.append(this.label(a ? Side.A : Side.B));
    }

    private @Nullable Side sideOf(Entity entity) {
        return this.sideById.get(entity.getUUID());
    }

    private @Nullable ServerPlayer player(Side side) {
        UUID id = this.players.get(side);
        if (id == null) {
            return null;
        }
        ServerPlayer player = this.gameSpace.getServer().getPlayerList().getPlayer(id);
        return player != null && player.level() == this.level ? player : null;
    }

    private void resetPlayer(ServerPlayer player, Side side) {
        Vec3 spawn = this.map.spawnPos(side, this.round);
        player.setGameMode(GameType.ADVENTURE);
        player.teleportTo(this.level, spawn.x, spawn.y, spawn.z, Set.of(), this.map.spawnYaw(side), 0.0F, true);
        player.setDeltaMovement(Vec3.ZERO);
        player.setHealth(player.getMaxHealth());
        player.clearFire();
        player.removeAllEffects();
        player.getFoodData().setFoodLevel(20);

        var inventory = player.getInventory();
        inventory.clearContent();
        inventory.setItem(0, new ItemStack(this.swordOf(player).item()));
        inventory.setItem(1, new ItemStack(Items.BOW));
        inventory.setItem(8, new ItemStack(Items.ARROW, this.config.arrows()));
        TeamArmor.equip(player, this.colors.get(side), this::withProtection);
    }

    /** Armor with the configured Protection level and no enchantment glint, so players look like their ghosts. */
    private ItemStack withProtection(ItemStack stack) {
        int protection = this.config.protectionLevel();
        if (protection > 0) {
            Holder<Enchantment> enchantment = this.level.registryAccess()
                    .lookupOrThrow(Registries.ENCHANTMENT)
                    .getOrThrow(Enchantments.PROTECTION);
            stack.enchant(enchantment, protection);
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
        }
        return stack;
    }

    private SwordTier swordOf(ServerPlayer player) {
        return this.swords.getOrDefault(player.getUUID(), SwordTier.DEFAULT);
    }

    private void removeGhosts() {
        for (Ghost ghost : this.ghosts) {
            if (ghost.entity() != null) {
                this.ghostByEntity.remove(ghost.entity().getUUID());
                this.sideById.remove(ghost.entity().getUUID());
            }
            ghost.remove();
        }
        this.ghosts.clear();
    }

    private void clearArrows() {
        AABB area = this.map.bounds().asBox().inflate(16.0);
        for (Entity arrow : this.level.getEntities((Entity) null, area, e -> e instanceof AbstractArrow)) {
            arrow.discard();
        }
    }

    private void updateSidebar() {
        if (this.sidebar == null) {
            return;
        }
        long ghostsAlive = this.ghosts.stream().filter(Ghost::isActive).count();
        int secondsLeft = this.phase == Phase.ROUND
                ? Math.max(0, (this.config.roundTicks() - this.phaseTicks) / 20)
                : this.config.roundSeconds();

        this.sidebar.set(b -> {
            b.add(CommonComponents.EMPTY);
            b.add(Component.literal("Round ").withStyle(ChatFormatting.GRAY).append(Component.literal(String.valueOf(this.round)).withStyle(ChatFormatting.WHITE)));
            ChatFormatting timeColor = this.phase == Phase.ROUND && secondsLeft <= 5 ? ChatFormatting.RED : ChatFormatting.WHITE;
            String time = String.format("%d:%02d", secondsLeft / 60, secondsLeft % 60);
            b.add(Component.literal("Time ").withStyle(ChatFormatting.GRAY).append(Component.literal(time).withStyle(timeColor)));
            b.add(CommonComponents.EMPTY);
            b.add(this.scoreLine(Side.A));
            b.add(this.scoreLine(Side.B));
            Component matchPoint = this.matchPointText();
            b.add(matchPoint != null && this.phase != Phase.MATCH_END ? matchPoint
                    : Component.literal("First to " + this.config.winsNeeded()).withStyle(ChatFormatting.DARK_GRAY));
            b.add(CommonComponents.EMPTY);
            b.add(Component.literal("Ghosts ").withStyle(ChatFormatting.GRAY).append(Component.literal(String.valueOf(ghostsAlive)).withStyle(ChatFormatting.AQUA)));
        });
    }

    private Component scoreLine(Side side) {
        ServerPlayer player = this.player(side);
        String name = player != null ? player.getName().getString() : "—";
        return this.label(side).append(Component.literal(" " + name + ": ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(String.valueOf(this.wins.get(side))).withStyle(ChatFormatting.WHITE));
    }
}
