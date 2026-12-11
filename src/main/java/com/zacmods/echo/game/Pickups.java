package com.zacmods.echo.game;

import com.zacmods.echo.game.map.EchoMap;
import eu.pb4.polymer.virtualentity.api.ElementHolder;
import eu.pb4.polymer.virtualentity.api.attachment.ChunkAttachment;
import eu.pb4.polymer.virtualentity.api.elements.ItemDisplayElement;
import eu.pb4.polymer.virtualentity.api.elements.TextDisplayElement;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * The pickups in one match: placed from the map's pickup_* regions, shown as floating items,
 * refilled at the start of every round, and taken by the first live player or ghost to reach them.
 * Everything but echo shards comes back 15 seconds after being taken.
 */
public final class Pickups {
    /** Extra health per echo shard for the ghost of the round it was collected in. */
    public static final float SHARD_GHOST_BONUS = 8.0F;
    public static final int SPECTRAL_ARROW_COUNT = 6;
    public static final int HARMING_ARROW_COUNT = 3;
    /** A pickup comes back this long after someone takes it. */
    public static final int RESPAWN_TICKS = 15 * 20;
    public static final float HEAL = 6.0F;

    /** A live player or ghost that can collect pickups. */
    public interface Collector {
        @Nullable Vec3 position();

        void collect(PickupType type);
    }

    private static final class Spot {
        final PickupType type;
        final Vec3 pos;
        boolean available;
        /** Round tick when a taken pickup comes back, or -1. */
        int respawnAt = -1;
        @Nullable ElementHolder display;

        Spot(PickupType type, Vec3 pos) {
            this.type = type;
            this.pos = pos;
        }
    }

    private final ServerLevel level;
    private final List<Spot> spots = new ArrayList<>();

    public Pickups(ServerLevel level, EchoMap map) {
        this.level = level;
        var metadata = map.template().getMetadata();
        for (PickupType type : PickupType.values()) {
            metadata.getRegionBounds(type.marker()).forEach(bounds -> {
                Vec3 pos = this.standOn(bounds.min());
                if (pos != null) {
                    this.spots.add(new Spot(type, pos));
                }
            });
        }
    }

    /** Puts every pickup back for a new round. */
    public void refill() {
        for (Spot spot : this.spots) {
            spot.available = true;
            spot.respawnAt = -1;
            this.show(spot);
        }
    }

    /** Removes every pickup, between rounds and at the end of the match. */
    public void clear() {
        for (Spot spot : this.spots) {
            spot.available = false;
            spot.respawnAt = -1;
            this.hide(spot);
        }
    }

    public void tick(int t, List<Collector> collectors) {
        for (Spot spot : this.spots) {
            if (!spot.available && spot.respawnAt >= 0 && t >= spot.respawnAt) {
                spot.available = true;
                spot.respawnAt = -1;
                this.show(spot);
                this.level.playSound(null, spot.pos.x, spot.pos.y, spot.pos.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            if (!spot.available) {
                continue;
            }
            if (t % 10 == 0) {
                this.level.sendParticles(ParticleTypes.END_ROD, spot.pos.x, spot.pos.y + 0.5, spot.pos.z, 1, 0.2, 0.2, 0.2, 0.0);
            }
            for (Collector collector : collectors) {
                Vec3 at = collector.position();
                if (at == null) {
                    continue;
                }
                double dx = at.x - spot.pos.x;
                double dz = at.z - spot.pos.z;
                double dy = at.y - spot.pos.y;
                if (dx * dx + dz * dz <= 1.0 && dy > -0.75 && dy < 1.5) {
                    spot.available = false;
                    spot.respawnAt = spot.type.respawns() ? t + RESPAWN_TICKS : -1;
                    this.hide(spot);
                    this.level.playSound(null, spot.pos.x, spot.pos.y, spot.pos.z, SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.8F, 1.2F);
                    collector.collect(spot.type);
                    break;
                }
            }
        }
    }

    private void show(Spot spot) {
        this.hide(spot);
        ElementHolder holder = new ElementHolder();

        ItemDisplayElement item = new ItemDisplayElement(spot.type.displayStack());
        item.setBillboardMode(Display.BillboardConstraints.CENTER);
        item.setScale(new Vector3f(0.6F));
        item.setOffset(new Vec3(0.0, 0.6, 0.0));
        holder.addElement(item);

        TextDisplayElement label = new TextDisplayElement(Component.empty()
                .append(Component.literal(spot.type.displayName()).withStyle(ChatFormatting.GOLD))
                .append(Component.literal("\n" + spot.type.hint()).withStyle(ChatFormatting.GRAY)));
        label.setBillboardMode(Display.BillboardConstraints.CENTER);
        label.setScale(new Vector3f(0.6F));
        label.setOffset(new Vec3(0.0, 1.15, 0.0));
        holder.addElement(label);

        ChunkAttachment.ofTicking(holder, this.level, spot.pos);
        spot.display = holder;
    }

    private void hide(Spot spot) {
        if (spot.display != null) {
            spot.display.destroy();
            spot.display = null;
        }
    }

    /** The first spot near pos where someone can stand: solid below, room for a player above. */
    private @Nullable Vec3 standOn(BlockPos pos) {
        for (int y = pos.getY() - 3; y <= pos.getY() + 6; y++) {
            BlockPos at = new BlockPos(pos.getX(), y, pos.getZ());
            if (this.solid(at.below()) && !this.solid(at) && !this.solid(at.above())) {
                return new Vec3(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
            }
        }
        return null;
    }

    private boolean solid(BlockPos pos) {
        return !this.level.getBlockState(pos).getCollisionShape(this.level, pos).isEmpty();
    }
}
