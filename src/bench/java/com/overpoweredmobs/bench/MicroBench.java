package com.overpoweredmobs.bench;

import com.overpoweredmobs.BossBarManager;
import com.overpoweredmobs.CavalryHelper;
import com.overpoweredmobs.MobSpawnHelper;
import com.overpoweredmobs.OverpoweredMobs;
import com.overpoweredmobs.OverpoweredMobsLogger;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;

import java.lang.management.ManagementFactory;
import java.util.Arrays;
import java.util.List;

/** Direct calls into the mod's own entry points; loaded only when the mod is present. */
final class MicroBench {
    private static final com.sun.management.ThreadMXBean THREADS =
        (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
    private static Object blackhole;

    static void run(ServerLevel level, List<Mob> mobs) {
        List<Mob> live = mobs.stream().filter(Mob::isAlive).toList();
        measure("isExcludedMob (per mob)", 2000, live.size(), () -> {
            int excluded = 0;
            for (Mob mob : live) if (OverpoweredMobs.isExcludedMob(mob.getType())) excluded++;
            blackhole = excluded;
        });
        // Same public calls, in the same order, that the Mob.tick mixins make for a settled mob.
        measure("Mob.tick hooks (per mob)", 2000, live.size(), () -> {
            for (Mob mob : live) {
                blackhole = mob.entityTags().contains(OverpoweredMobs.PINATA_TAG);
                blackhole = OverpoweredMobs.isExcludedMob(mob.getType());
                MobSpawnHelper.initialize(mob, level);
                blackhole = mob.entityTags().contains(OverpoweredMobs.LEGACY_ELYTRA_TAG);
                CavalryHelper.tick(mob);
            }
        });
        measure("BossBarManager.onWorldTick (per call)", 200, 1, () -> BossBarManager.onWorldTick(level));
        measure("Logger.info (per line)", 1, 2000, () -> {
            for (int i = 0; i < 2000; i++) OverpoweredMobsLogger.info("  -> equipped OP sword");
        });
        int[] next = {0};
        measure("spawn: create only (per mob)", 1, 200, () -> {
            for (int i = 0; i < 200; i++) blackhole = ServerBench.create("minecraft:zombie", next[0]++);
        });
        measure("spawn: create+initialize (per mob)", 1, 200, () -> {
            for (int i = 0; i < 200; i++) {
                Mob mob = ServerBench.create("minecraft:zombie", next[0]++);
                mob.addTag(OverpoweredMobs.STRONGHOLD_BOOST_TAG);
                MobSpawnHelper.initialize(mob, level);
                blackhole = mob;
            }
        });
    }

    private static void measure(String name, int loops, int perLoop, Runnable body) {
        double[] ns = new double[30];
        long bytes = 0;
        for (int round = -30; round < ns.length; round++) {
            long a = THREADS.getCurrentThreadAllocatedBytes();
            long t = System.nanoTime();
            for (int i = 0; i < loops; i++) body.run();
            long dt = System.nanoTime() - t;
            if (round < 0) continue;
            ns[round] = dt / (double) loops / perLoop;
            bytes += THREADS.getCurrentThreadAllocatedBytes() - a;
        }
        Arrays.sort(ns);
        System.out.printf("BENCH micro %-38s p50=%.1fns min=%.1fns alloc=%.0fB%n", name, ns[15], ns[0],
            bytes / (double) ns.length / loops / perLoop);
    }
}
