package com.zacmods.echo.game.map;

import com.zacmods.echo.game.Side;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import xyz.nucleoid.map_templates.BlockBounds;
import xyz.nucleoid.map_templates.MapTemplate;
import xyz.nucleoid.plasmid.api.game.level.generator.TemplateChunkGenerator;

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
