package com.zacmods.echo.game.map;

import com.zacmods.echo.game.Side;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.map_templates.BlockBounds;
import xyz.nucleoid.map_templates.MapTemplate;
import xyz.nucleoid.plasmid.api.game.level.generator.TemplateChunkGenerator;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The arena plus the regions the game logic needs.
 *
 * @param spawnA the block a side A player's feet start in
 * @param spawnB the block a side B player's feet start in
 * @param core   the air space above the capture pad
 * @param bounds the playable volume; leaving it counts as a death
 * @param spectator optional spot where extra viewers watch from; above the Core when absent
 */
public record EchoMap(MapTemplate template, BlockBounds spawnA, BlockBounds spawnB, BlockBounds core, BlockBounds bounds,
                      @Nullable BlockBounds spectator) {

    public ChunkGenerator asGenerator(MinecraftServer server) {
        return new TemplateChunkGenerator(server, this.template);
    }

    public BlockBounds spawn(Side side) {
        return side == Side.A ? this.spawnA : this.spawnB;
    }

    public Vec3 spawnPos(Side side) {
        return this.spawn(side).centerBottom();
    }

    /**
     * Where a side's live player starts in a given round. Each round uses its own spot,
     * so the live player never stands inside a ghost from an earlier round.
     */
    public Vec3 spawnPos(Side side, int round) {
        List<Vec3> slots = this.spawnSlots(side);
        return slots.get(Math.floorMod(round - 1, slots.size()));
    }

    /** The floor blocks under every spawn spot of a side, where its colored pad is. */
    public List<BlockPos> spawnFloor(Side side) {
        return this.spawnSlots(side).stream()
                .map(slot -> BlockPos.containing(slot.x, slot.y - 1.0, slot.z))
                .toList();
    }

    /**
     * Free block columns a side can spawn in, nearest the region's center first.
     * A one-block spawn region uses the 3 x 3 square around it; a larger region uses its own columns.
     */
    private List<Vec3> spawnSlots(Side side) {
        BlockBounds region = this.spawn(side);
        BlockPos min = region.min();
        BlockPos max = region.max();
        Vec3 center = region.centerBottom();

        List<BlockPos> columns = new ArrayList<>();
        if (min.getX() == max.getX() && min.getZ() == max.getZ()) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    columns.add(min.offset(dx, 0, dz));
                }
            }
        } else {
            for (int x = min.getX(); x <= max.getX(); x++) {
                for (int z = min.getZ(); z <= max.getZ(); z++) {
                    columns.add(new BlockPos(x, min.getY(), z));
                }
            }
        }

        columns.removeIf(pos -> !this.template.getBlockState(pos).isAir() || !this.template.getBlockState(pos.above()).isAir());
        columns.sort(Comparator.comparingDouble((BlockPos pos) -> {
                    double dx = pos.getX() + 0.5 - center.x;
                    double dz = pos.getZ() + 0.5 - center.z;
                    return dx * dx + dz * dz;
                })
                .thenComparingInt(BlockPos::getX)
                .thenComparingInt(BlockPos::getZ));

        if (columns.isEmpty()) {
            return List.of(center);
        }
        return columns.stream().map(pos -> new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5)).toList();
    }

    /** Yaw that faces from a side's spawn toward the Core. */
    public float spawnYaw(Side side) {
        Vec3 from = this.spawnPos(side);
        Vec3 to = this.core.center();
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        return (float) Math.toDegrees(Math.atan2(-dx, dz));
    }

    /** Where players wait before the match. */
    public Vec3 lobbyPos() {
        return this.core.centerBottom();
    }

    /** Where spectators appear during the match. */
    public Vec3 spectatorPos() {
        if (this.spectator != null) {
            return this.spectator.centerBottom();
        }
        return this.core.centerBottom().add(0.0, 8.0, 0.0);
    }

    public AABB coreBox() {
        return this.core.asBox();
    }

    public boolean isOutOfBounds(Vec3 pos) {
        return !this.bounds.asBox().contains(pos);
    }
}
