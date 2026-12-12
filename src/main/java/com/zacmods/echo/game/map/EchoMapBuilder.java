package com.zacmods.echo.game.map;

import com.zacmods.echo.Echo;
import com.zacmods.echo.game.EchoConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.BlockState;
import xyz.nucleoid.map_templates.BlockBounds;
import xyz.nucleoid.map_templates.MapTemplate;
import xyz.nucleoid.map_templates.MapTemplateSerializer;
import xyz.nucleoid.plasmid.api.game.GameOpenException;

import java.io.IOException;

/**
 * Loads a map template from resources when the config names one, otherwise
 * generates one of the built-in arenas: Courtyard, Skybridge, Ziggurat, Sinkhole or Hedgerow.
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
            case "ziggurat" -> buildZiggurat();
            case "sinkhole" -> buildSinkhole();
            case "hedgerow" -> buildHedgerow();
            case "garrison" -> buildGarrison();
            case "foundry" -> buildFoundry();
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
        // Match worlds start at y = 0, so anything lower is never placed
        if (template.getBounds().min().getY() < 0) {
            throw new GameOpenException(Component.literal("Echo map " + id + " has blocks below y = 0, outside the match world. Move it higher."));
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
        addPickups(t, floor + 1, floor + 1, 18, 17, 17, 9, 8, 13);
        metadata.addRegion("spectator", spectator);

        return new EchoMap(t, spawnA, spawnB, core, bounds, spectator);
    }

    /**
     * Skybridge: islands floating over the void, joined by bridges. Falling off counts as a death.
     * <ul>
     *   <li>Each spawn island has a 1-wide bridge straight to the Core: the fast, risky route.</li>
     *   <li>The long way round goes spawn, corner platform, side island, Core, on 3-wide bridges.</li>
     *   <li>The two side islands are shared by both sides and have a wall across the middle to hide behind.</li>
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

        // A 2-high wall across the middle of each side island, with room to walk around both ends,
        // so you can take cover there from the Core without stepping near an edge
        mirrorX(t, 13, f + 1, -2, 13, f + 2, 2, ledge);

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
        addPickups(t, f + 1, f + 1, 15, 12, 16, 9, 8, 17);
        metadata.addRegion("spectator", spectator);

        return new EchoMap(t, spawnA, spawnB, core, bounds, spectator);
    }

    /**
     * Ziggurat: the Core sits on top of a stepped pyramid in the middle. Holding it means
     * standing on the highest, most exposed spot in the arena. Pillars and low walls around
     * the base give cover for anyone shooting up at it.
     */
    public static EchoMap buildZiggurat() {
        MapTemplate t = MapTemplate.createEmpty();
        final int f = 64;

        BlockState cover = Blocks.SMOOTH_RED_SANDSTONE.defaultBlockState();
        walledFloor(t, f, Blocks.SMOOTH_SANDSTONE.defaultBlockState(), Blocks.SANDSTONE.defaultBlockState());

        // Three 1-high tiers, each 2 blocks narrower: every step can be walked up
        fill(t, -7, f + 1, -7, 7, f + 1, 7, Blocks.CUT_SANDSTONE.defaultBlockState());
        fill(t, -5, f + 2, -5, 5, f + 2, 5, Blocks.CUT_SANDSTONE.defaultBlockState());
        fill(t, -3, f + 3, -3, 3, f + 3, 3, Blocks.CHISELED_SANDSTONE.defaultBlockState());
        fill(t, -1, f + 3, -1, 1, f + 3, 1, Blocks.SEA_LANTERN.defaultBlockState());

        mirrorXZ(t, 10, f + 1, -10, 10, f + 3, -10, cover);          // pillars at the pyramid's corners
        mirrorZ(t, -2, f + 1, -11, 2, f + 1, -11, cover);             // low wall in front of each spawn (jump or crouch)
        mirrorX(t, 12, f + 1, -2, 12, f + 2, 2, cover);               // walls on the left and right

        return finish(t, f, f + 4);
    }

    /**
     * Sinkhole: the Core sits at the bottom of a pit 3 blocks deep, reached by four stairways.
     * Holding it means fighting from below while the other side shoots down from the rim,
     * where low walls give crouching cover.
     */
    public static EchoMap buildSinkhole() {
        MapTemplate t = MapTemplate.createEmpty();
        final int f = 64;

        BlockState ground = Blocks.STONE.defaultBlockState();
        BlockState cover = Blocks.MOSSY_COBBLESTONE.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        fill(t, -20, f - 3, -20, 20, f - 1, 20, ground);
        walledFloor(t, f, Blocks.COARSE_DIRT.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState());

        // The pit: 13 x 13, floor 3 below the rim
        fill(t, -6, f - 2, -6, 6, f, 6, air);
        fill(t, -6, f - 3, -6, 6, f - 3, 6, Blocks.TUFF.defaultBlockState());
        fill(t, -1, f - 3, -1, 1, f - 3, 1, Blocks.SEA_LANTERN.defaultBlockState());

        // Four 3-wide stairways down, one step per block
        mirrorZ(t, -1, f - 2, -6, 1, f - 1, -6, ground);
        mirrorZ(t, -1, f - 2, -5, 1, f - 2, -5, ground);
        mirrorX(t, 6, f - 2, -1, 6, f - 1, 1, ground);
        mirrorX(t, 5, f - 2, -1, 5, f - 2, 1, ground);

        // Low walls on the rim, open at each stairway
        mirrorXZ(t, 3, f + 1, -7, 6, f + 1, -7, cover);
        mirrorXZ(t, 7, f + 1, -6, 7, f + 1, -3, cover);

        mirrorZ(t, -3, f + 1, -12, 3, f + 2, -12, cover);             // wall between each spawn and the pit
        mirrorXZ(t, 12, f + 1, -12, 12, f + 3, -12, cover);           // corner pillars

        return finish(t, f, f - 2);
    }

    /**
     * Hedgerow: a hedge maze with no high ground. Hedges are too tall to see or shoot over,
     * so fights happen at corners and gaps, which is where pre-aimed ghost swings shine.
     * Four gaps lead into the open square around the Core.
     */
    public static EchoMap buildHedgerow() {
        MapTemplate t = MapTemplate.createEmpty();
        final int f = 64;

        BlockState hedge = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        walledFloor(t, f, Blocks.GRASS_BLOCK.defaultBlockState(), hedge);

        // Hedges are 3 high. Each is drawn in one quarter and mirrored into the other three.
        int[][] hedges = {
                {2, -5, 5, -5}, {5, -5, 5, -2},          // square around the Core, a gap in the middle of each side
                {0, -12, 3, -12},                        // in front of each spawn
                {3, -9, 6, -9},
                {8, -12, 8, -5},
                {5, -16, 8, -16},
                {11, -16, 11, -9},
                {14, -13, 17, -13},
                {11, -6, 16, -6},
                {8, -2, 13, -2},
                {16, -3, 16, 0},
        };
        for (int[] h : hedges) {
            mirrorXZ(t, h[0], f + 1, h[1], h[2], f + 3, h[3], hedge);
        }
        fill(t, -1, f, -1, 1, f, 1, Blocks.SEA_LANTERN.defaultBlockState());

        return finish(t, f, f + 1);
    }

    /**
     * Garrison: walls and rooms break up every long view. Each spawn is inside a room you leave
     * through doorways on either side. The Core is in a walled courtyard you can only see into
     * through its openings, and the ones facing the spawns are off-center. Roofed buildings in
     * the corners, short walls and hay bales fill the ground in between.
     */
    public static EchoMap buildGarrison() {
        MapTemplate t = MapTemplate.createEmpty();
        final int f = 64;

        BlockState stone = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState wood = Blocks.SPRUCE_PLANKS.defaultBlockState();
        BlockState roof = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState hay = Blocks.HAY_BLOCK.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        walledFloor(t, f, Blocks.POLISHED_ANDESITE.defaultBlockState(), stone);

        // Walls are 3 high. Each is drawn in one quarter and mirrored into the other three.
        int[][] spawnRoom = {{0, -12, 5, -12}, {5, -19, 5, -12}};
        int[][] courtyard = {{0, -6, 2, -6}, {5, -6, 6, -6}, {6, -6, 6, -2}};
        int[][] sideRoom = {{10, -16, 16, -16}, {10, -10, 16, -10}, {10, -16, 10, -10}, {16, -16, 16, -10}};
        int[][] dividers = {{9, -3, 14, -3}, {7, -9, 10, -9}, {16, -8, 16, -5}};
        for (int[] w : spawnRoom) mirrorXZ(t, w[0], f + 1, w[1], w[2], f + 3, w[3], wood);
        for (int[] w : sideRoom) mirrorXZ(t, w[0], f + 1, w[1], w[2], f + 3, w[3], wood);
        for (int[] w : courtyard) mirrorXZ(t, w[0], f + 1, w[1], w[2], f + 3, w[3], stone);
        for (int[] w : dividers) mirrorXZ(t, w[0], f + 1, w[1], w[2], f + 3, w[3], stone);

        // Side rooms get a roof with a light in the middle
        mirrorXZ(t, 10, f + 4, -16, 16, f + 4, -10, roof);
        mirrorXZ(t, 13, f + 4, -13, 13, f + 4, -13, Blocks.GLOWSTONE.defaultBlockState());

        // Open doorways (2 high, wall left above): the spawn room's side exits, each side room's south side
        mirrorXZ(t, 5, f + 1, -15, 5, f + 2, -15, air);
        mirrorXZ(t, 13, f + 1, -10, 13, f + 2, -10, air);
        // A door on each side room's west side, placed open
        doorMirrorXZ(t, Blocks.SPRUCE_DOOR, 10, f + 1, -13, Direction.EAST);

        // Low cover
        for (int[] c : new int[][]{{18, -7}, {2, -9}, {8, -14}}) {
            mirrorXZ(t, c[0], f + 1, c[1], c[0], f + 1, c[1], hay);
        }
        fill(t, -1, f, -1, 1, f, 1, Blocks.SEA_LANTERN.defaultBlockState());

        return finish(t, f, f + 1);
    }

    /**
     * Pickup spots, two of each and mirrored so both sides get the same: echo shards at the left
     * and right edges (as far from one spawn as the other, so they're contested), TNT in the left
     * corner and spectral arrows in the right corner of each side, harming arrows at
     * (harmingX, +-harmingZ), and health between each spawn and the Core.
     * The height is found when the match starts, so a spot on a ledge or step still works.
     */
    private static void addPickups(MapTemplate t, int y, int shardY, int shardX, int cornerX, int cornerZ, int healthZ, int harmingX, int harmingZ) {
        var metadata = t.getMetadata();
        for (int s : new int[]{-1, 1}) {
            metadata.addRegion("pickup_echo_shard", BlockBounds.ofBlock(new BlockPos(s * shardX, shardY, 0)));
            metadata.addRegion("pickup_tnt", BlockBounds.ofBlock(new BlockPos(-cornerX, y, s * cornerZ)));
            metadata.addRegion("pickup_spectral_arrows", BlockBounds.ofBlock(new BlockPos(cornerX, y, s * cornerZ)));
            metadata.addRegion("pickup_harming_arrows", BlockBounds.ofBlock(new BlockPos(harmingX, y, s * harmingZ)));
            metadata.addRegion("pickup_health", BlockBounds.ofBlock(new BlockPos(0, y, s * healthZ)));
        }
    }

    /**
     * Foundry: two levels. A raised balcony runs along the left and right walls, with stairs up
     * at both ends, and a bridge joins the balconies straight over the Core. From up there you can
     * shoot down at whoever holds the Core or drop onto it; underneath, the ground stays open, so
     * fights happen above and below each other. The echo shards sit on the balconies where the
     * bridge meets them.
     */
    public static EchoMap buildFoundry() {
        MapTemplate t = MapTemplate.createEmpty();
        final int f = 64;
        final int deck = f + 4;   // the upper level's floor; you stand on it at f + 5

        BlockState walkway = Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        BlockState steps = Blocks.DEEPSLATE_TILES.defaultBlockState();
        BlockState pillar = Blocks.POLISHED_BASALT.defaultBlockState();
        BlockState cover = Blocks.CHISELED_DEEPSLATE.defaultBlockState();
        BlockState light = Blocks.SHROOMLIGHT.defaultBlockState();
        walledFloor(t, f, Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), Blocks.DEEPSLATE_BRICKS.defaultBlockState());

        // Balconies along the left and right walls, 5 wide, with lights set into the floor
        mirrorX(t, 13, deck, -12, 17, deck, 12, walkway);
        mirrorXZ(t, 15, deck, -6, 15, deck, -6, light);
        mirrorX(t, 15, deck, 0, 15, deck, 0, light);
        // Pillars holding them up; the ground underneath stays walkable (3 blocks of headroom)
        mirrorXZ(t, 13, f + 1, -12, 13, deck - 1, -12, pillar);
        mirrorXZ(t, 13, f + 1, -6, 13, deck - 1, -6, pillar);
        mirrorXZ(t, 17, f + 1, -6, 17, deck - 1, -6, pillar);

        // Stairs up to each end of each balcony, 3 wide: four stair blocks you can walk up without
        // jumping, solid underneath, the last one level with the balcony floor
        for (int step = 0; step < 4; step++) {
            for (int sz : new int[]{-1, 1}) {
                int z = sz * (-16 + step);
                // Stairs face the way you climb: toward the balcony, which is toward z = 0
                BlockState stair = Blocks.DEEPSLATE_TILE_STAIRS.defaultBlockState()
                        .setValue(StairBlock.FACING, sz < 0 ? Direction.SOUTH : Direction.NORTH);
                for (int sx : new int[]{-1, 1}) {
                    int x0 = sx < 0 ? -16 : 14;
                    int x1 = sx < 0 ? -14 : 16;
                    if (step > 0) {
                        fill(t, x0, f + 1, z, x1, f + step, z, steps);
                    }
                    fill(t, x0, f + 1 + step, z, x1, f + 1 + step, z, stair);
                }
            }
        }

        // The bridge between the balconies, straight over the Core
        fill(t, -12, deck, -1, 12, deck, 1, walkway);

        // Ground-level cover
        mirrorZ(t, -3, f + 1, -12, 3, f + 2, -12, cover);              // wall in front of each spawn
        mirrorZ(t, -4, f + 1, -6, 4, f + 1, -6, cover);                 // low wall on each side of the Core
        mirrorXZ(t, 9, f + 1, -3, 9, f + 3, -3, pillar);                // pillars beside the bridge
        mirrorXZ(t, 8, f + 1, -8, 8, f + 1, -8, cover);                 // crates

        fill(t, -1, f, -1, 1, f, 1, Blocks.SEA_LANTERN.defaultBlockState());

        // Echo shards up on the balconies, where the bridge meets them
        return finish(t, f, f + 1, deck + 1, 15);
    }

    /** Places an open door and its three mirrors, turning it to face the same way relative to each mirror. */
    private static void doorMirrorXZ(MapTemplate t, Block door, int x, int y, int z, Direction facing) {
        for (int sx : new int[]{1, -1}) {
            for (int sz : new int[]{1, -1}) {
                Direction d = facing;
                if (sx < 0 && d.getAxis() == Direction.Axis.X) d = d.getOpposite();
                if (sz < 0 && d.getAxis() == Direction.Axis.Z) d = d.getOpposite();
                BlockState lower = door.defaultBlockState()
                        .setValue(DoorBlock.FACING, d)
                        .setValue(DoorBlock.OPEN, true)
                        .setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER);
                t.setBlockState(new BlockPos(sx * x, y, sz * z), lower);
                t.setBlockState(new BlockPos(sx * x, y + 1, sz * z), lower.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
            }
        }
    }

    /** A 41 x 41 floor with a 4-high wall around it and invisible barriers above the wall. */
    private static void walledFloor(MapTemplate t, int f, BlockState floor, BlockState wall) {
        final int r = 20;
        BlockState barrier = Blocks.BARRIER.defaultBlockState();
        fill(t, -r, f, -r, r, f, r, floor);
        for (int i = -r; i <= r; i++) {
            fill(t, i, f + 1, -r, i, f + 4, -r, wall);
            fill(t, i, f + 1, r, i, f + 4, r, wall);
            fill(t, -r, f + 1, i, -r, f + 4, i, wall);
            fill(t, r, f + 1, i, r, f + 4, i, wall);
            fill(t, i, f + 5, -r, i, f + 10, -r, barrier);
            fill(t, i, f + 5, r, i, f + 10, r, barrier);
            fill(t, -r, f + 5, i, -r, f + 10, i, barrier);
            fill(t, r, f + 5, i, r, f + 10, i, barrier);
        }
    }

    /**
     * Places the spawn pads (recolored each match) and the standard regions: spawns at z = -17
     * and z = 17 on floor f, and a 3 x 3 Core whose lowest standing level is coreY.
     */
    private static EchoMap finish(MapTemplate t, int f, int coreY) {
        return finish(t, f, coreY, f + 1, 18);
    }

    /** As above, with the echo shards at (+-shardX, shardY, 0) instead of on the ground at the edges. */
    private static EchoMap finish(MapTemplate t, int f, int coreY, int shardY, int shardX) {
        fill(t, -1, f, -18, 1, f, -16, Blocks.CONCRETE.blue().defaultBlockState());
        fill(t, -1, f, 16, 1, f, 18, Blocks.CONCRETE.red().defaultBlockState());

        BlockBounds spawnA = BlockBounds.ofBlock(new BlockPos(0, f + 1, -17));
        BlockBounds spawnB = BlockBounds.ofBlock(new BlockPos(0, f + 1, 17));
        BlockBounds core = BlockBounds.of(-1, coreY, -1, 1, coreY + 2, 1);
        BlockBounds bounds = BlockBounds.of(-20, f - 4, -20, 20, f + 30, 20);
        BlockBounds spectator = BlockBounds.ofBlock(new BlockPos(0, Math.max(f + 12, coreY + 8), 0));

        var metadata = t.getMetadata();
        metadata.addRegion("spawn_a", spawnA);
        metadata.addRegion("spawn_b", spawnB);
        metadata.addRegion("core", core);
        metadata.addRegion("bounds", bounds);
        addPickups(t, f + 1, shardY, shardX, 17, 17, 9, 8, 13);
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
