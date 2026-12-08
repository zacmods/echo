package com.zacmods.echo.game.map;

import com.zacmods.echo.Echo;
import com.zacmods.echo.game.EchoConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import xyz.nucleoid.map_templates.BlockBounds;
import xyz.nucleoid.map_templates.MapTemplate;
import xyz.nucleoid.map_templates.MapTemplateSerializer;
import xyz.nucleoid.plasmid.api.game.GameOpenException;

import java.io.IOException;

/**
 * Loads a map template from resources when the config names one, otherwise
 * generates the built-in test arena so the game is playable with no map made yet.
 *
 * Template maps need four regions (mark them with Nucleoid Creator Tools):
 * spawn_a, spawn_b, core, bounds. An optional spectator region sets where viewers watch from.
 */
public final class EchoMapBuilder {
    private EchoMapBuilder() {
    }

    public static EchoMap create(EchoConfig config, MinecraftServer server) throws GameOpenException {
        if (config.map().isPresent()) {
            return load(config.map().get(), server);
        }
        return buildDefault();
    }

    private static EchoMap load(Identifier id, MinecraftServer server) throws GameOpenException {
        MapTemplate template;
        try {
            template = MapTemplateSerializer.loadFromResource(server, id);
        } catch (IOException e) {
            Echo.LOGGER.error("Could not load Echo map {}", id, e);
            throw new GameOpenException(Component.literal("Could not load Echo map " + id));
        }

        var metadata = template.getMetadata();
        BlockBounds spawnA = metadata.getFirstRegionBounds("spawn_a");
        BlockBounds spawnB = metadata.getFirstRegionBounds("spawn_b");
        BlockBounds core = metadata.getFirstRegionBounds("core");
        BlockBounds bounds = metadata.getFirstRegionBounds("bounds");
        if (spawnA == null || spawnB == null || core == null || bounds == null) {
            throw new GameOpenException(Component.literal("Echo map " + id + " needs regions spawn_a, spawn_b, core and bounds"));
        }
        BlockBounds spectator = metadata.getFirstRegionBounds("spectator");
        return new EchoMap(template, spawnA, spawnB, core, bounds, spectator);
    }

    /**
     * A 41 x 41 mirrored arena: floor at y=64, spawns at z=-17 and z=17,
     * a 3 x 3 Core in the middle, a cover wall with three doorways on each half,
     * four pillars around the Core and a raised ledge on each side for bow lines.
     */
    public static EchoMap buildDefault() {
        MapTemplate t = MapTemplate.createEmpty();
        final int r = 20;
        final int floor = 64;

        BlockState floorBlock = Blocks.SMOOTH_STONE.defaultBlockState();
        BlockState wall = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState cover = Blocks.POLISHED_ANDESITE.defaultBlockState();
        BlockState ledge = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState barrier = Blocks.BARRIER.defaultBlockState();

        // Floor
        fill(t, -r, floor, -r, r, floor, r, floorBlock);

        // Outer walls, with invisible barriers above so nobody leaves
        for (int i = -r; i <= r; i++) {
            fill(t, i, floor + 1, -r, i, floor + 4, -r, wall);
            fill(t, i, floor + 1, r, i, floor + 4, r, wall);
            fill(t, -r, floor + 1, i, -r, floor + 4, i, wall);
            fill(t, r, floor + 1, i, r, floor + 4, i, wall);
            fill(t, i, floor + 5, -r, i, floor + 10, -r, barrier);
            fill(t, i, floor + 5, r, i, floor + 10, r, barrier);
            fill(t, -r, floor + 5, i, -r, floor + 10, i, barrier);
            fill(t, r, floor + 5, i, r, floor + 10, i, barrier);
        }

        // Cover walls at z = -8 and z = 8, doorways at x = -10..-9, -1..1, 9..10
        for (int side : new int[]{-8, 8}) {
            for (int x = -14; x <= 14; x++) {
                boolean doorway = (x >= -10 && x <= -9) || (x >= -1 && x <= 1) || (x >= 9 && x <= 10);
                if (!doorway) {
                    fill(t, x, floor + 1, side, x, floor + 3, side, cover);
                }
            }
        }

        // Pillars around the Core
        for (int x : new int[]{-5, 5}) {
            for (int z : new int[]{-3, 3}) {
                fill(t, x, floor + 1, z, x, floor + 3, z, cover);
            }
        }

        // Side ledges (2 high) with a 1-high step in the middle of each
        fill(t, 17, floor + 1, -4, 19, floor + 2, 4, ledge);
        fill(t, -19, floor + 1, -4, -17, floor + 2, 4, ledge);
        fill(t, 16, floor + 1, -1, 16, floor + 1, 1, ledge);
        fill(t, -16, floor + 1, -1, -16, floor + 1, 1, ledge);

        // Spawn pads and the Core pad
        fill(t, -1, floor, -18, 1, floor, -16, Blocks.CONCRETE.blue().defaultBlockState());
        fill(t, -1, floor, 16, 1, floor, 18, Blocks.CONCRETE.red().defaultBlockState());
        fill(t, -1, floor, -1, 1, floor, 1, Blocks.SEA_LANTERN.defaultBlockState());

        BlockBounds spawnA = BlockBounds.ofBlock(new BlockPos(0, floor + 1, -17));
        BlockBounds spawnB = BlockBounds.ofBlock(new BlockPos(0, floor + 1, 17));
        BlockBounds core = BlockBounds.of(-1, floor + 1, -1, 1, floor + 3, 1);
        BlockBounds bounds = BlockBounds.of(-r, floor - 4, -r, r, floor + 30, r);
        BlockBounds spectator = BlockBounds.ofBlock(new BlockPos(0, floor + 12, 0));

        var metadata = t.getMetadata();
        metadata.addRegion("spawn_a", spawnA);
        metadata.addRegion("spawn_b", spawnB);
        metadata.addRegion("core", core);
        metadata.addRegion("bounds", bounds);
        metadata.addRegion("spectator", spectator);

        return new EchoMap(t, spawnA, spawnB, core, bounds, spectator);
    }

    private static void fill(MapTemplate t, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
            t.setBlockState(pos, state);
        }
    }
}
