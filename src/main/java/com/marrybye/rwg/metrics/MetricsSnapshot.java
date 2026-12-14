package com.marrybye.rwg.metrics;

import java.util.ArrayList;
import java.util.List;

/** Immutable snapshot of all collected counters, transported to the client for the effectiveness screen. */
public final class MetricsSnapshot {

    public final List<DimensionEntry> dimensions;

    public MetricsSnapshot(List<DimensionEntry> dimensions) {
        this.dimensions = dimensions;
    }

    public static final class DimensionEntry {

        public int dimensionId;
        public String name = "";

        public double tickAvgMs;
        public double tickMaxMs;
        public long ticks;
        public double tps;

        public int entities;
        public int mobs;
        public int items;
        public int experience;
        public String entitySummary = "";

        public double spawnsPerMinute;
        public double chunksPerMinute;

        public double[] phaseAvgMs = new double[GenPhase.VALUES.length];
        public long[] phaseCount = new long[GenPhase.VALUES.length];

        public long[] bucketSamples = new long[TickBucket.VALUES.length];
        public long bucketTotal;
        public String lastSpike = "";
    }

    public static MetricsSnapshot empty() {
        return new MetricsSnapshot(new ArrayList<DimensionEntry>());
    }
}
