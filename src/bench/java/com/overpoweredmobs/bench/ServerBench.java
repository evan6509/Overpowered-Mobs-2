package com.overpoweredmobs.bench;

import com.mojang.authlib.GameProfile;
import com.overpoweredmobs.OverpoweredMobs;
import net.fabricmc.loader.api.FabricLoader;
import io.netty.channel.embedded.EmbeddedChannel;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundLevelEventPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/** Opt-in measurements on a real ServerLevel. Nothing here ships in the mod JAR. */
public final class ServerBench {
    private static final int MOBS = Integer.getInteger("opm.bench.mobs", 100);
    private static final int WARMUP = Integer.getInteger("opm.bench.warmup", 1500);
    private static final int MEASURE = Integer.getInteger("opm.bench.measure", 1500);
    private static final String KINDS = System.getProperty("opm.bench.kinds", "zombie,skeleton,spider,husk");
    // boosted: every mob boosted. natural: the mod's own spawn roll. horde: every mob unboosted.
    private static final String MODE = System.getProperty("opm.bench.mode", "natural");
    // open: mobs can reach the player. sealed: the player stands inside a closed stone box.
    // moving: the player runs a circle on the ground. ledge: the same circle, on a 4-high wall top.
    private static final String REACH = System.getProperty("opm.bench.reach", "open");
    private static final int HALF = 48;
    private static final double RING = 9.0;
    private static final com.sun.management.ThreadMXBean THREADS =
        (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();

    private static ServerLevel level;
    private static ServerPlayer player;
    private static EmbeddedChannel channel;
    private static BlockPos center;
    private static GameTestHelper helper;
    private static final List<Mob> mobs = new ArrayList<>();
    private static final long[] times = new long[MEASURE];
    private static final Map<String, Integer> packets = new TreeMap<>();
    private static int tick = -1;
    private static long start;
    private static long allocStart;
    private static long allocated;
    private static Object blackhole;

    @GameTest(maxTicks = 1_000_000)
    public void run(GameTestHelper test) {
        helper = test;
        level = test.getLevel();
        // Fixed place and seeds: with no behaviour change, two runs must end in the same state.
        // The flat GameTest surface moved up in 26.3. Keep the arena in open air.
        center = new BlockPos(8, test.absolutePos(BlockPos.ZERO).getY() + 24, 8);
        // The arena is dark: without this, natural spawns would add an unknown number of mobs.
        level.getGameRules().set(GameRules.SPAWN_MOBS, false, level.getServer());
        buildArena();
        addPlayer();
        if (System.getProperty("opm.bench.jar") != null) {
            test.runAfterDelay(100, () -> GameplayCheck.run(test, player, center));
            return;
        }
        ServerTickEvents.START_SERVER_TICK.register(s -> before());
        ServerTickEvents.END_SERVER_TICK.register(s -> after());
        tick = 0;
    }

    // Runs once every arena chunk is ticking; chunk loading is asynchronous and would vary the start.
    private static void spawnMobs() {
        level.getRandom().setSeed(7);
        // Discard removes entities from the live lookup immediately.
        var existing = new ArrayList<net.minecraft.world.entity.Entity>();
        level.getAllEntities().forEach(existing::add);
        for (var entity : existing) if (entity != player) entity.discard();
        String[] ids = KINDS.split(",");
        for (int i = 0; i < MOBS; i++) {
            Mob mob = create("minecraft:" + ids[i % ids.length], i);
            if (MODE.equals("boosted")) mob.addTag("opm_stronghold_boost");
            if (MODE.equals("horde") && FabricLoader.getInstance().isModLoaded(OverpoweredMobs.MOD_ID)) {
                OverpoweredMobs.getConfig().setTestMode(false);
                OverpoweredMobs.getConfig().setMobAttribute(mob.getType(), "spawnchance", 0);
            }
            // Mobs hit each other but nobody dies, so the mob count stays constant.
            mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1_000_000, 10));
            mob.getRandom().setSeed((i + 1) * 0x9E3779B97F4A7C15L);
            level.addFreshEntity(mob);
            mobs.add(mob);
        }
    }

    static Mob create(String id, int i) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.tryParse(id));
        Mob mob = (Mob) type.create(level, EntitySpawnReason.COMMAND);
        double angle = i * 2.399963;
        double radius = 16 + (i * 7 % 28);
        mob.setPos(center.getX() + 0.5 + Math.cos(angle) * radius, center.getY() + 1, center.getZ() + 0.5 + Math.sin(angle) * radius);
        mob.setPersistenceRequired();
        return mob;
    }

    private static void buildArena() {
        int chunks = HALF / 16 + 2;
        for (int cx = -chunks; cx <= chunks; cx++) for (int cz = -chunks; cz <= chunks; cz++) {
            level.setChunkForced((center.getX() >> 4) + cx, (center.getZ() >> 4) + cz, true);
        }
        java.util.Random random = new java.util.Random(42);
        for (int x = -HALF; x <= HALF; x++) for (int z = -HALF; z <= HALF; z++) {
            stone(x, 0, z);
            stone(x, 8, z);
            boolean edge = Math.abs(x) == HALF || Math.abs(z) == HALF;
            // Scattered obstacles stand in for uneven terrain. Two-high ones would hide a player on
            // the ground from every mob, so only the ledge arena has them.
            int height = edge ? 7 : Math.abs(x) < 4 && Math.abs(z) < 4 || random.nextInt(8) != 0 ? 0 : REACH.equals("ledge") ? 1 + random.nextInt(2) : 1;
            double radius = Math.sqrt(x * x + z * z);
            if (REACH.equals("ledge") && Math.abs(radius - RING) < 1.5) height = 4;
            else if (REACH.equals("moving") && Math.abs(radius - RING) < 1.5) height = 0;
            for (int y = 1; y <= height; y++) stone(x, y, z);
        }
        if (REACH.equals("sealed")) {
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                if (Math.abs(x) == 2 || Math.abs(z) == 2) for (int y = 1; y < 8; y++) stone(x, y, z);
            }
        }
    }

    private static void stone(int x, int y, int z) {
        level.setBlock(center.offset(x, y, z), Blocks.STONE.defaultBlockState(), 2);
    }

    private static void addPlayer() {
        GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(new byte[] {1}), "bench");
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        player = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        channel = new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        holdPlayer();
    }

    static int eventCount(int event) {
        channel.runPendingTasks();
        channel.flushOutbound();
        int count = 0;
        for (Object message : channel.outboundMessages()) {
            if (message instanceof ClientboundLevelEventPacket packet && packet.getType() == event) count++;
        }
        return count;
    }

    static ServerPlayer addPeer() {
        GameProfile profile = new GameProfile(UUID.randomUUID(), "peer");
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer peer = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, peer, cookie);
        peer.setGameMode(GameType.SURVIVAL);
        return peer;
    }

    private static void holdPlayer() {
        double x = 0, y = 1, z = 0;
        if (REACH.equals("moving") || REACH.equals("ledge")) {
            // 0.2 blocks per tick is a walking player.
            double angle = Math.max(tick, 0) * 0.2 / RING;
            x = Math.cos(angle) * RING;
            z = Math.sin(angle) * RING;
            if (REACH.equals("ledge")) y = 5;
        }
        player.teleportTo(center.getX() + 0.5 + x, center.getY() + y, center.getZ() + 0.5 + z);
        player.setHealth(player.getMaxHealth());
        // Full resistance: mobs still target and attack, but the workload never ends in a death.
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 1_000_000, 10));
    }

    private static void before() {
        if (tick < 0) return;
        if (tick == 100) spawnMobs();
        holdPlayer();
        channel.runPendingTasks();
        channel.outboundMessages().clear();
        allocStart = THREADS.getCurrentThreadAllocatedBytes();
        start = System.nanoTime();
    }

    private static void after() {
        if (tick < 0) return;
        long elapsed = System.nanoTime() - start;
        long bytes = THREADS.getCurrentThreadAllocatedBytes() - allocStart;
        if (tick >= WARMUP) {
            times[tick - WARMUP] = elapsed;
            allocated += bytes;
            channel.runPendingTasks();
            for (Object message : channel.outboundMessages()) {
                packets.merge(message.getClass().getSimpleName(), 1, Integer::sum);
            }
        }
        if (++tick < WARMUP + MEASURE) return;
        // Boss bars update only on every fifth tick; line up with that before calling it directly.
        if (level.getServer().getTickCount() % 5 != 0) { tick--; return; }
        tick = -1;
        report();
        if (Boolean.getBoolean("opm.bench.micro")) MicroBench.run(level, mobs);
        if (Boolean.getBoolean("opm.bench.verify")) PathTypeCheck.run(level, center, mobs.getFirst());
        System.out.flush();
        Runtime.getRuntime().exit(0);
    }

    private static void report() {
        Arrays.sort(times);
        long boosted = mobs.stream().filter(m -> m.entityTags().contains("opm_boosted")).count();
        int present = 0;
        for (var entity : level.getAllEntities()) if (entity instanceof Mob) present++;
        long targeting = mobs.stream().filter(m -> m.getTarget() == player).count();
        System.out.printf("BENCH tick mode=" + MODE + " reach=" + REACH + " kinds=" + KINDS + " mobs=%d present=%d boosted=%d targeting=%d p50=%.3fms p95=%.3fms mean=%.3fms alloc=%.0fKB/tick%n",
            mobs.size(), present, boosted, targeting, times[MEASURE / 2] / 1e6, times[MEASURE * 95 / 100] / 1e6,
            Arrays.stream(times).average().orElse(0) / 1e6, allocated / 1024.0 / MEASURE);
        long state = 17;
        for (Mob mob : mobs) {
            for (double value : new double[] {mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), mob.getHealth()}) {
                state = state * 31 + Double.doubleToLongBits(value);
            }
        }
        System.out.printf("BENCH state %016x%n", state);
        System.out.printf("BENCH player alive=%b mode=%s pos=%s chunk=%b nearest mob=%.1f blocks%n", player.isAlive(), player.gameMode(),
            player.position(), level.players().contains(player), Math.sqrt(mobs.stream().mapToDouble(m -> m.distanceToSqr(player)).min().orElse(0)));
        packets.forEach((name, count) -> System.out.printf("BENCH packets %s %.1f/tick%n", name, count / (double) MEASURE));
    }

}
