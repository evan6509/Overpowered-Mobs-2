package com.overpoweredmobs.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.PathNavigationRegion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.PathfindingContext;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

/** Compares stored path types with vanilla's own answer at every arena position, while blocks change. */
final class PathTypeCheck {
    private static final Block[] BLOCKS = {
        Blocks.AIR, Blocks.AIR, Blocks.STONE, Blocks.WATER, Blocks.LAVA, Blocks.FIRE, Blocks.CACTUS, Blocks.OAK_FENCE,
        Blocks.OAK_DOOR, Blocks.IRON_DOOR, Blocks.OAK_TRAPDOOR, Blocks.POWDER_SNOW, Blocks.HONEY_BLOCK, Blocks.RAIL,
        Blocks.OAK_LEAVES, Blocks.MAGMA_BLOCK, Blocks.WITHER_ROSE, Blocks.COCOA, Blocks.OAK_SLAB, Blocks.OAK_FENCE_GATE
    };

    static void run(ServerLevel level, BlockPos center, Mob mob) {
        timePaths(level, center);
        compareTypes(level, center, mob, 12, 40, 1500);
        comparePaths(level, center);
    }

    static void smoke(ServerLevel level, BlockPos center, Mob mob) {
        compareTypes(level, center, mob, 3, 9, 100);
    }

    private static void compareTypes(ServerLevel level, BlockPos center, Mob mob, int rounds, int radius, int changes) {
        Random random = new Random(3);
        WalkNodeEvaluator evaluator = new WalkNodeEvaluator();
        long compared = 0;
        Map<PathType, Integer> seen = new EnumMap<>(PathType.class);
        for (int round = 0; round < rounds; round++) {
            for (int i = 0; i < changes; i++) {
                BlockPos pos = center.offset(random.nextInt(-radius, radius + 1), random.nextInt(9), random.nextInt(-radius, radius + 1));
                // Send the update, keep the shape, and skip drops, so the block stays as placed.
                level.setBlock(pos, BLOCKS[random.nextInt(BLOCKS.length)].defaultBlockState(), 2 | 16 | 32);
            }
            // Vanilla answers straight from the level; only region-backed searches use the stored types.
            PathfindingContext vanilla = new PathfindingContext(level, mob);
            PathfindingContext stored = new PathfindingContext(
                new PathNavigationRegion(level, center.offset(-60, -20, -60), center.offset(60, 20, 60)), mob);
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            int edge = radius + 2;
            for (int x = -edge; x <= edge; x++) for (int z = -edge; z <= edge; z++) for (int y = -1; y <= 10; y++) {
                pos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
                PathType expected = WalkNodeEvaluator.getPathTypeStatic(vanilla, pos);
                // The instance method is what searches call, and where stored types are used.
                PathType actual = evaluator.getPathType(stored, pos.getX(), pos.getY(), pos.getZ());
                seen.merge(expected, 1, Integer::sum);
                compared++;
                requireMatch(pos, expected, actual);
            }
        }
        System.out.printf("BENCH verify positions=%d mismatches=0 types=%s%n", compared, seen);
    }

    static void requireMatch(BlockPos pos, PathType expected, PathType actual) {
        if (expected != actual) {
            throw new IllegalStateException("Path type mismatch at " + pos + ", expected " + expected + ", got " + actual);
        }
    }

    // Identical searches in every build: boosted range, target out of reach on the ledge.
    private static void timePaths(ServerLevel level, BlockPos center) {
        String[] kinds = {"zombie", "skeleton", "spider", "husk"};
        Mob[] searchers = new Mob[40];
        for (int i = 0; i < searchers.length; i++) {
            searchers[i] = ServerBench.create("minecraft:" + kinds[i % kinds.length], i);
            searchers[i].setOnGround(true);
            searchers[i].getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(256.0);
            searchers[i].getNavigation().updatePathfinderMaxVisitedNodes();
        }
        double[] micros = new double[7];
        for (int round = -4; round < micros.length; round++) {
            // A new target each round, as with a moving player.
            BlockPos target = center.offset((int) (Math.cos(round) * 9), 5, (int) (Math.sin(round) * 9));
            long start = System.nanoTime();
            for (Mob mob : searchers) mob.getNavigation().createPath(target, 1);
            if (round >= 0) micros[round] = (System.nanoTime() - start) / 1e3 / searchers.length;
        }
        java.util.Arrays.sort(micros);
        System.out.printf("BENCH verify search p50=%.0fus min=%.0fus per path%n", micros[3], micros[0]);
    }

    // The arena, mobs and targets are seeded, so the hash must be the same with and without the change.
    private static void comparePaths(ServerLevel level, BlockPos center) {
        String[] kinds = {"zombie", "spider", "enderman", "skeleton", "slime", "ravager", "drowned", "creeper"};
        Random random = new Random(9);
        long hash = 17;
        int paths = 0;
        int nodes = 0;
        for (int i = 0; i < 800; i++) {
            Mob mob = ServerBench.create("minecraft:" + kinds[i % kinds.length], i);
            mob.setPos(center.getX() + random.nextInt(81) - 40 + 0.5, center.getY() + 1, center.getZ() + random.nextInt(81) - 40 + 0.5);
            mob.setOnGround(true);
            mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(256.0);
            mob.getNavigation().updatePathfinderMaxVisitedNodes();
            BlockPos target = center.offset(random.nextInt(81) - 40, 1 + random.nextInt(5), random.nextInt(81) - 40);
            Path path = mob.getNavigation().createPath(target, 1);
            hash = hash * 31 + (path == null ? 0 : path.canReach() ? 1 : 2);
            if (path == null) continue;
            paths++;
            for (int n = 0; n < path.getNodeCount(); n++) {
                Node node = path.getNode(n);
                nodes++;
                for (int value : new int[] {node.x, node.y, node.z, node.type.ordinal(), Float.floatToIntBits(node.costMalus), Float.floatToIntBits(node.g)}) {
                    hash = hash * 31 + value;
                }
            }
        }
        System.out.printf("BENCH verify paths=%d nodes=%d hash=%016x%n", paths, nodes, hash);
    }

    private PathTypeCheck() {}
}
