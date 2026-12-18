package com.marrybye.rwg.metrics;

import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.event.entity.EntityJoinWorldEvent;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import rwg.config.ConfigRWG;

/**
 * Collects per-dimension performance counters for {@code /rwg_effectiveness} strictly during an active Start..Stop
 * recording session. When idle, all hooks return immediately with zero allocation and the sampler thread is stopped.
 */
public final class MetricsRegistry {

    private static final Logger LOG = LogManager.getLogger("rwg");
    private static final Map<Integer, DimensionStats> STATS = new ConcurrentHashMap<Integer, DimensionStats>();
    private static final MetricsRegistry INSTANCE = new MetricsRegistry();

    private final TickSampler sampler = new TickSampler(this);
    private final List<GarbageCollectorMXBean> gcBeans = ManagementFactory.getGarbageCollectorMXBeans();

    private static volatile boolean recording = false;
    private static volatile long sessionStartMs = 0L;
    private static volatile long sessionDurationMs = 0L;
    private static volatile MetricsSnapshot lastCompleted = MetricsSnapshot.empty();
    private static volatile String lastReportPath = "";

    private long worldTickStart;
    private long worldTickStartGcMs;
    private long gcBaseCount;
    private long gcBaseTimeMs;
    private long lastSessionGcCount;
    private long lastSessionGcTimeMs;
    private long lastSpikeLogMs;

    private MetricsRegistry() {}

    public static void init() {
        cpw.mods.fml.common.FMLCommonHandler.instance()
            .bus()
            .register(INSTANCE);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(INSTANCE);
    }

    public static boolean isRecording() {
        return recording;
    }

    public static long currentDurationMs() {
        if (recording) {
            return Math.max(0L, System.currentTimeMillis() - sessionStartMs);
        }
        return sessionDurationMs;
    }

    public static MetricsSnapshot lastCompletedSnapshot() {
        return lastCompleted;
    }

    public static String lastReportPath() {
        return lastReportPath;
    }

    public static void setLastReportPath(String path) {
        lastReportPath = path == null ? "" : path;
    }

    public static void startSession() {
        resetAll();
        INSTANCE.sampler.reset();
        sessionStartMs = System.currentTimeMillis();
        sessionDurationMs = 0L;
        lastReportPath = "";
        INSTANCE.lastSessionGcCount = 0L;
        INSTANCE.lastSessionGcTimeMs = 0L;
        recording = true;
        INSTANCE.sampler.start();
    }

    public static MetricsSnapshot stopSession() {
        if (!recording) {
            return lastCompleted;
        }
        recording = false;
        INSTANCE.sampler.stop();
        sessionDurationMs = Math.max(0L, System.currentTimeMillis() - sessionStartMs);
        INSTANCE.lastSessionGcCount = Math.max(0L, INSTANCE.totalGcCount() - INSTANCE.gcBaseCount);
        INSTANCE.lastSessionGcTimeMs = Math.max(0L, INSTANCE.totalGcTimeMs() - INSTANCE.gcBaseTimeMs);
        lastCompleted = snapshot();
        return lastCompleted;
    }

    public static DimensionStats stats(int dimensionId) {
        DimensionStats stats = STATS.get(dimensionId);
        if (stats == null) {
            stats = new DimensionStats(dimensionId);
            DimensionStats existing = STATS.putIfAbsent(dimensionId, stats);
            if (existing != null) {
                stats = existing;
            }
        }
        return stats;
    }

    public static void recordPhase(World world, GenPhase phase, long nanos) {
        if (!recording || world == null || world.provider == null) {
            return;
        }
        stats(world.provider.dimensionId).recordPhase(phase, nanos);
    }

    public static void recordChunkGenerated(World world) {
        if (!recording || world == null || world.provider == null) {
            return;
        }
        stats(world.provider.dimensionId).recordChunkGenerated();
    }

    public static double meshLoad() {
        return INSTANCE.sampler.meshLoad();
    }

    public static int meshThreads() {
        return INSTANCE.sampler.meshThreads();
    }

    public static void resetAll() {
        for (DimensionStats stats : STATS.values()) {
            stats.reset();
        }
        INSTANCE.gcBaseCount = INSTANCE.totalGcCount();
        INSTANCE.gcBaseTimeMs = INSTANCE.totalGcTimeMs();
    }

    private long totalGcCount() {
        long count = 0L;
        for (int i = 0; i < gcBeans.size(); i++) {
            long c = gcBeans.get(i)
                .getCollectionCount();
            if (c > 0L) count += c;
        }
        return count;
    }

    private long totalGcTimeMs() {
        long time = 0L;
        for (int i = 0; i < gcBeans.size(); i++) {
            long t = gcBeans.get(i)
                .getCollectionTime();
            if (t > 0L) time += t;
        }
        return time;
    }

    public static long gcCountSinceReset() {
        return recording ? Math.max(0L, INSTANCE.totalGcCount() - INSTANCE.gcBaseCount) : INSTANCE.lastSessionGcCount;
    }

    public static long gcTimeMsSinceReset() {
        return recording ? Math.max(0L, INSTANCE.totalGcTimeMs() - INSTANCE.gcBaseTimeMs)
            : INSTANCE.lastSessionGcTimeMs;
    }

    /** Builds a snapshot of all currently loaded dimensions. Must run on the server thread. */
    public static MetricsSnapshot snapshot() {
        List<MetricsSnapshot.DimensionEntry> entries = new ArrayList<MetricsSnapshot.DimensionEntry>();
        WorldServer[] worlds = DimensionManager.getWorlds();
        if (worlds != null) {
            for (WorldServer world : worlds) {
                if (world == null || world.provider == null) {
                    continue;
                }
                int dimensionId = world.provider.dimensionId;
                DimensionStats stats = stats(dimensionId);
                stats.observeWorld(world);
                String name = world.provider.getDimensionName();
                if (name == null || name.isEmpty()) {
                    name = "Dim " + dimensionId;
                }
                entries.add(stats.snapshot(name));
            }
        }
        return new MetricsSnapshot(entries);
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (!recording) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            sampler.setServerThread(Thread.currentThread());
        }
    }

    @SubscribeEvent
    public void onWorldTick(TickEvent.WorldTickEvent event) {
        if (!recording) {
            return;
        }
        if (event.world == null || event.world.isRemote || event.world.provider == null) {
            return;
        }
        if (event.phase == TickEvent.Phase.START) {
            sampler.setServerThread(Thread.currentThread());
            worldTickStart = System.nanoTime();
            worldTickStartGcMs = totalGcTimeMs();
            sampler.setCurrentDimension(event.world.provider.dimensionId);
        } else {
            long elapsed = System.nanoTime() - worldTickStart;
            double elapsedMs = elapsed / 1_000_000.0D;
            DimensionStats dimStats = stats(event.world.provider.dimensionId);
            dimStats.recordTick(elapsedMs);
            if (elapsedMs >= 50.0D) {
                long gcDelta = Math.max(0L, totalGcTimeMs() - worldTickStartGcMs);
                String reason;
                if (gcDelta >= 15L) {
                    reason = String.format(java.util.Locale.ROOT, "GC %d ms (tick %.0f ms)", gcDelta, elapsedMs);
                } else {
                    String frame = sampler.lastServerFrame();
                    reason = (frame == null || frame.isEmpty())
                        ? String.format(java.util.Locale.ROOT, "tick %.0f ms", elapsedMs)
                        : String.format(java.util.Locale.ROOT, "%s (%.0f ms)", frame, elapsedMs);
                }
                dimStats.recordSpike(reason);
                if (ConfigRWG.debugLogging) {
                    long now = System.currentTimeMillis();
                    if (now - lastSpikeLogMs >= 2000L) {
                        lastSpikeLogMs = now;
                        LOG.warn(
                            "[RWG-Spike] Dim {}: {} (heap {}/{} MB)",
                            event.world.provider.dimensionId,
                            reason,
                            (Runtime.getRuntime()
                                .totalMemory()
                                - Runtime.getRuntime()
                                    .freeMemory())
                                / (1024L * 1024L),
                            Runtime.getRuntime()
                                .maxMemory() / (1024L * 1024L));
                    }
                }
            }
            sampler.setCurrentDimension(Integer.MIN_VALUE);
        }
    }

    @SubscribeEvent
    public void onEntityJoin(EntityJoinWorldEvent event) {
        if (!recording) {
            return;
        }
        if (event.world == null || event.world.isRemote || event.entity == null) {
            return;
        }
        if (event.entity instanceof EntityLivingBase && event.entity.ticksExisted <= 0) {
            stats(event.world.provider.dimensionId).recordSpawn();
        }
    }
}
