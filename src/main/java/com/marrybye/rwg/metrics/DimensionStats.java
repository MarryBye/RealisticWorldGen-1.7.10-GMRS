package com.marrybye.rwg.metrics;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.world.World;

/**
 * Rolling per-dimension counters. Everything is guarded by the instance monitor because generation, ticking and the
 * sampler thread all write here.
 */
public final class DimensionStats {

    private static final int RING_SECONDS = 60;
    private static final double TICK_ALPHA = 0.05D;
    private static final double PHASE_ALPHA = 0.02D;

    private final int dimensionId;

    private final double[] phaseAvgMs = new double[GenPhase.VALUES.length];
    private final long[] phaseCount = new long[GenPhase.VALUES.length];

    private final long[] bucketSamples = new long[TickBucket.VALUES.length];
    private long bucketTotal;

    private double tickAvgMs;
    private double tickMaxMs;
    private long ticks;

    private final long[] spawnRing = new long[RING_SECONDS];
    private final long[] chunkRing = new long[RING_SECONDS];
    private long ringSecond = -1L;
    private long spawnTotal;
    private long chunkTotal;

    private int entities;
    private int mobs;
    private int items;
    private int experience;
    private String entitySummary = "";
    private String lastSpike = "";

    public DimensionStats(int dimensionId) {
        this.dimensionId = dimensionId;
    }

    public synchronized void recordPhase(GenPhase phase, long nanos) {
        if (nanos <= 0L) {
            return;
        }
        int index = phase.ordinal();
        double ms = nanos / 1_000_000.0D;
        if (phaseCount[index] == 0L) {
            phaseAvgMs[index] = ms;
        } else {
            phaseAvgMs[index] = phaseAvgMs[index] * (1.0D - PHASE_ALPHA) + ms * PHASE_ALPHA;
        }
        phaseCount[index]++;
    }

    public synchronized void recordTick(double millis) {
        if (millis < 0.0D) {
            return;
        }
        if (ticks == 0L) {
            tickAvgMs = millis;
        } else {
            tickAvgMs = tickAvgMs * (1.0D - TICK_ALPHA) + millis * TICK_ALPHA;
        }
        if (millis > tickMaxMs) {
            tickMaxMs = millis;
        }
        ticks++;
    }

    public synchronized void recordChunkGenerated() {
        advanceRing(currentSecond());
        chunkRing[(int) (ringSecond % RING_SECONDS)]++;
        chunkTotal++;
    }

    public synchronized void recordSpawn() {
        advanceRing(currentSecond());
        spawnRing[(int) (ringSecond % RING_SECONDS)]++;
        spawnTotal++;
    }

    public synchronized void recordSample(TickBucket bucket) {
        bucketSamples[bucket.ordinal()]++;
        bucketTotal++;
    }

    public synchronized void recordSpike(String reason) {
        this.lastSpike = reason == null ? "" : reason;
    }

    public synchronized void observeWorld(World world) {
        int mobCount = 0;
        int itemCount = 0;
        int xpCount = 0;
        java.util.Map<String, Integer> byType = new java.util.HashMap<String, Integer>();
        for (Object raw : world.loadedEntityList) {
            Entity entity = (Entity) raw;
            String type = entity.getClass()
                .getSimpleName();
            Integer previous = byType.get(type);
            byType.put(type, previous == null ? 1 : previous + 1);
            if (entity instanceof EntityItem) {
                itemCount++;
            } else if (entity instanceof EntityXPOrb) {
                xpCount++;
            } else if (!(entity instanceof EntityPlayer)) {
                mobCount++;
            }
        }
        this.entities = world.loadedEntityList.size();
        this.mobs = mobCount;
        this.items = itemCount;
        this.experience = xpCount;
        this.entitySummary = topTypes(byType);
    }

    private static String topTypes(java.util.Map<String, Integer> counts) {
        java.util.List<java.util.Map.Entry<String, Integer>> entries = new java.util.ArrayList<java.util.Map.Entry<String, Integer>>(
            counts.entrySet());
        java.util.Collections.sort(entries, new java.util.Comparator<java.util.Map.Entry<String, Integer>>() {

            @Override
            public int compare(java.util.Map.Entry<String, Integer> left, java.util.Map.Entry<String, Integer> right) {
                return right.getValue()
                    .compareTo(left.getValue());
            }
        });
        StringBuilder builder = new StringBuilder();
        int shown = Math.min(4, entries.size());
        for (int i = 0; i < shown; i++) {
            if (i > 0) {
                builder.append(", ");
            }
            builder.append(
                entries.get(i)
                    .getKey())
                .append(' ')
                .append(
                    entries.get(i)
                        .getValue());
        }
        return builder.toString();
    }

    public synchronized void reset() {
        for (int i = 0; i < phaseAvgMs.length; i++) {
            phaseAvgMs[i] = 0.0D;
            phaseCount[i] = 0L;
        }
        for (int i = 0; i < bucketSamples.length; i++) {
            bucketSamples[i] = 0L;
        }
        bucketTotal = 0L;
        tickAvgMs = 0.0D;
        tickMaxMs = 0.0D;
        ticks = 0L;
        spawnTotal = 0L;
        chunkTotal = 0L;
        entities = 0;
        mobs = 0;
        items = 0;
        experience = 0;
        lastSpike = "";
        entitySummary = "";
        java.util.Arrays.fill(spawnRing, 0L);
        java.util.Arrays.fill(chunkRing, 0L);
        ringSecond = -1L;
    }

    public synchronized MetricsSnapshot.DimensionEntry snapshot(String name) {
        advanceRing(currentSecond());
        MetricsSnapshot.DimensionEntry entry = new MetricsSnapshot.DimensionEntry();
        entry.dimensionId = dimensionId;
        entry.name = name;
        entry.tickAvgMs = tickAvgMs;
        entry.tickMaxMs = tickMaxMs;
        entry.ticks = ticks;
        entry.tps = tickAvgMs <= 0.0D ? 20.0D : Math.min(20.0D, 1000.0D / tickAvgMs);
        entry.entities = entities;
        entry.mobs = mobs;
        entry.items = items;
        entry.experience = experience;
        entry.entitySummary = entitySummary;
        entry.spawnsPerMinute = sum(spawnRing);
        entry.chunksPerMinute = sum(chunkRing);
        entry.phaseAvgMs = phaseAvgMs.clone();
        entry.phaseCount = phaseCount.clone();
        entry.bucketSamples = bucketSamples.clone();
        entry.bucketTotal = bucketTotal;
        entry.lastSpike = lastSpike;
        return entry;
    }

    private static long currentSecond() {
        return System.currentTimeMillis() / 1000L;
    }

    private void advanceRing(long second) {
        if (ringSecond == second) {
            return;
        }
        if (ringSecond < 0L) {
            ringSecond = second;
            return;
        }
        long gap = second - ringSecond;
        if (gap >= RING_SECONDS) {
            java.util.Arrays.fill(spawnRing, 0L);
            java.util.Arrays.fill(chunkRing, 0L);
        } else {
            for (long i = 1L; i <= gap; i++) {
                int slot = (int) ((ringSecond + i) % RING_SECONDS);
                spawnRing[slot] = 0L;
                chunkRing[slot] = 0L;
            }
        }
        ringSecond = second;
    }

    private static long sum(long[] values) {
        long total = 0L;
        for (long value : values) {
            total += value;
        }
        return total;
    }
}
