package com.zacmods.echo.ghost;

import com.zacmods.echo.game.Side;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Records every live player each tick of a round, plus their swings and bow shots.
 */
public final class Recorder {
    private final Map<UUID, Track> tracks = new HashMap<>();
    private int tick = -1;

    public void start(Map<ServerPlayer, Side> players) {
        this.tracks.clear();
        this.tick = -1;
        players.forEach((player, side) -> this.tracks.put(player.getUUID(), new Track(player, side)));
    }

    public boolean isRecording() {
        return !this.tracks.isEmpty();
    }

    /** Call once per round tick, before ghosts are ticked. */
    public void capture(int tick) {
        this.tick = tick;
        for (Track track : this.tracks.values()) {
            ServerPlayer player = track.player;
            if (player.isRemoved()) {
                continue;
            }
            track.frames.add(new Frame(
                    player.getX(), player.getY(), player.getZ(),
                    player.getYRot(), player.getXRot(), player.getYHeadRot(), player.yBodyRot,
                    player.isShiftKeyDown() || player.getPose() == Pose.CROUCHING,
                    heldItem(player.getMainHandItem())
            ));
        }
    }

    public void onSwing(ServerPlayer player) {
        this.addEvent(player, new GhostEvent.Swing());
    }

    public void onArrow(ServerPlayer player, float power) {
        this.addEvent(player, new GhostEvent.ArrowShot(power));
    }

    private void addEvent(ServerPlayer player, GhostEvent event) {
        Track track = this.tracks.get(player.getUUID());
        if (track == null || this.tick < 0) {
            return;
        }
        // Packets arrive between ticks; file the event on the next frame,
        // which is the first frame that shows the player after acting.
        int at = this.tick + 1;
        track.events.computeIfAbsent(at, t -> new ArrayList<>()).add(event);
    }

    public List<RoundRecording> finish(int round) {
        List<RoundRecording> out = new ArrayList<>();
        for (Track track : this.tracks.values()) {
            if (track.frames.isEmpty()) {
                continue;
            }
            out.add(new RoundRecording(
                    round, track.side, track.player.getGameProfile().name(), track.player.getGameProfile(),
                    List.copyOf(track.frames), Map.copyOf(track.events)
            ));
        }
        this.tracks.clear();
        this.tick = -1;
        return out;
    }

    private static Frame.HeldItem heldItem(ItemStack stack) {
        if (stack.is(Items.BOW)) {
            return Frame.HeldItem.BOW;
        }
        if (stack.is(Items.IRON_SWORD)) {
            return Frame.HeldItem.SWORD;
        }
        return Frame.HeldItem.NONE;
    }

    private static final class Track {
        final ServerPlayer player;
        final Side side;
        final List<Frame> frames = new ArrayList<>(1024);
        final Map<Integer, List<GhostEvent>> events = new HashMap<>();

        Track(ServerPlayer player, Side side) {
            this.player = player;
            this.side = side;
        }
    }
}
