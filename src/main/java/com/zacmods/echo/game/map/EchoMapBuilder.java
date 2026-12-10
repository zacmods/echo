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
 * generates one of the built-in arenas (Courtyard or Skybridge).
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
        return switch (config.arena()) {
            case "courtyard" -> buildDefault();
            case "skybridge" -> buildSkybridge();
            default -> throw new GameOpenException(Component.literal("Unknown Echo arena: " + config.arena()));
        };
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
     * Courtyard: a 41 x 41 mirrored arena: floor at y=64, spawns at z=-17 and z=17,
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

    /**
     * Skybridge: islands floating over the void, joined by bridges. Falling off counts as a death.
     * <ul>
     *   <li>Each spawn island has a 1-wide bridge straight to the Core: the fast, risky route.</li>
     *   <li>The long way round goes spawn, corner platform, side island, Core, on 3-wide bridges.</li>
     *   <li>The two side islands are shared by both sides and have a raised ledge for bow lines.</li>
     * </ul>
     * Mirrored on both axes, so neither side has an advantage.
     */
    public static EchoMap buildSkybridge() {
        MapTemplate t = MapTemplate.createEmpty();
        final int f = 64;

        BlockState island = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState underside = Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        BlockState bridge = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState narrow = Blocks.POLISHED_ANDESITE.defaultBlockState();
        BlockState cover = Blocks.MOSSY_STONE_BRICKS.defaultBlockState();
        BlockState ledge = Blocks.POLISHED_DEEPSLATE.defaultBlockState();

        // Islands (top layer plus an underside so they read as solid)
        islandMirrorZ(t, -4, -20, 4, -14, f, island, underside);       // spawn islands
        islandMirrorZ(t, -3, -3, 3, 3, f, island, underside);          // Core island
        islandMirrorXZ(t, 11, -19, 15, -15, f, island, underside);     // corner platforms
        islandMirrorX(t, 10, -3, 16, 3, f, island, underside);         // side islands

        // Bridges
        mirrorZ(t, 0, f, -13, 0, f, -4, narrow);                       // 1-wide straight to the Core
        mirrorXZ(t, 5, f, -18, 10, f, -16, bridge);                    // spawn to corner
        mirrorXZ(t, 12, f, -14, 14, f, -4, bridge);                    // corner to side island
        mirrorX(t, 4, f, -1, 9, f, 1, bridge);                         // side island to Core

        // Cover
        mirrorXZ(t, 2, f + 1, -15, 3, f + 2, -15, cover);              // walls beside each spawn's bridge
        mirrorXZ(t, 3, f + 1, -3, 3, f + 2, -3, cover);                // Core island corner pillars
        mirrorXZ(t, 13, f + 1, -17, 13, f + 2, -17, cover);            // pillar on each corner platform

        // Side island ledges: 2 high with a 1-high step up
        mirrorX(t, 14, f + 1, -1, 16, f + 2, 1, ledge);
        mirrorX(t, 13, f + 1, 0, 13, f + 1, 0, ledge);

        // Spawn pads and the Core pad
        fill(t, -1, f, -18, 1, f, -16, Blocks.CONCRETE.blue().defaultBlockState());
        fill(t, -1, f, 16, 1, f, 18, Blocks.CONCRETE.red().defaultBlockState());
        fill(t, -1, f, -1, 1, f, 1, Blocks.SEA_LANTERN.defaultBlockState());

        BlockBounds spawnA = BlockBounds.ofBlock(new BlockPos(0, f + 1, -17));
        BlockBounds spawnB = BlockBounds.ofBlock(new BlockPos(0, f + 1, 17));
        BlockBounds core = BlockBounds.of(-1, f + 1, -1, 1, f + 3, 1);
        // Falling more than 4 blocks below the islands leaves the bounds, which counts as a death
        BlockBounds bounds = BlockBounds.of(-20, f - 4, -20, 20, f + 30, 20);
        BlockBounds spectator = BlockBounds.ofBlock(new BlockPos(0, f + 12, 0));

        var metadata = t.getMetadata();
        metadata.addRegion("spawn_a", spawnA);
        metadata.addRegion("spawn_b", spawnB);
        metadata.addRegion("core", core);
        metadata.addRegion("bounds", bounds);
        metadata.addRegion("spectator", spectator);

        return new EchoMap(t, spawnA, spawnB, core, bounds, spectator);
    }

    private static void islandMirrorZ(MapTemplate t, int x0, int z0, int x1, int z1, int y, BlockState top, BlockState under) {
        mirrorZ(t, x0, y, z0, x1, y, z1, top);
        mirrorZ(t, x0 + 1, y - 1, z0 + 1, x1 - 1, y - 1, z1 - 1, under);
    }

    private static void islandMirrorX(MapTemplate t, int x0, int z0, int x1, int z1, int y, BlockState top, BlockState under) {
        mirrorX(t, x0, y, z0, x1, y, z1, top);
        mirrorX(t, x0 + 1, y - 1, z0 + 1, x1 - 1, y - 1, z1 - 1, under);
    }

    private static void islandMirrorXZ(MapTemplate t, int x0, int z0, int x1, int z1, int y, BlockState top, BlockState under) {
        mirrorXZ(t, x0, y, z0, x1, y, z1, top);
        mirrorXZ(t, x0 + 1, y - 1, z0 + 1, x1 - 1, y - 1, z1 - 1, under);
    }

    /** Fills the box and its mirror across x = 0. */
    private static void mirrorX(MapTemplate t, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        fill(t, x0, y0, z0, x1, y1, z1, state);
        fill(t, -x1, y0, z0, -x0, y1, z1, state);
    }

    /** Fills the box and its mirror across z = 0. */
    private static void mirrorZ(MapTemplate t, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        fill(t, x0, y0, z0, x1, y1, z1, state);
        fill(t, x0, y0, -z1, x1, y1, -z0, state);
    }

    /** Fills the box and its three mirrors across x = 0 and z = 0. */
    private static void mirrorXZ(MapTemplate t, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        mirrorZ(t, x0, y0, z0, x1, y1, z1, state);
        mirrorZ(t, -x1, y0, z0, -x0, y1, z1, state);
    }

    private static void fill(MapTemplate t, int x0, int y0, int z0, int x1, int y1, int z1, BlockState state) {
        for (BlockPos pos : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) {
            t.setBlockState(pos, state);
        }
    }
}
