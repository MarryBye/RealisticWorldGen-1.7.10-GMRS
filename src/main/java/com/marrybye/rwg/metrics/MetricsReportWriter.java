package com.marrybye.rwg.metrics;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import net.minecraft.server.MinecraftServer;

import cpw.mods.fml.common.FMLCommonHandler;

/** Writes a completed effectiveness snapshot as a readable text report in the game/server logs directory. */
public final class MetricsReportWriter {

    private static final String[] BUCKET_LABELS = { "Chunk generation", "Lighting", "Entity tick", "Mob spawning",
        "Chunk read and write", "Neorism", "World and block tick", "Other" };

    private static final String[] PHASE_LABELS = { "Biomes and height noise", "Terrain fill", "Surface",
        "Caves and ravines", "Structures", "Skylight", "Populate", "Whole chunk" };

    private MetricsReportWriter() {}

    public static File write(MetricsSnapshot snapshot, long durationMs) throws IOException {
        MetricsSnapshot safe = snapshot == null ? MetricsSnapshot.empty() : snapshot;
        File logsDir = resolveLogsDirectory();
        if (!logsDir.exists() && !logsDir.mkdirs() && !logsDir.isDirectory()) {
            throw new IOException("Could not create directory " + logsDir.getAbsolutePath());
        }
        String stamp = new SimpleDateFormat("yyyy-MM-dd_HH.mm.ss", Locale.ROOT).format(new Date());
        File file = new File(logsDir, "rwg-effectiveness-" + stamp + ".txt");
        int suffix = 2;
        while (file.exists()) {
            file = new File(logsDir, "rwg-effectiveness-" + stamp + "-" + suffix + ".txt");
            suffix++;
        }

        BufferedWriter writer = new BufferedWriter(
            new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8));
        try {
            writer.write("RWG effectiveness report");
            writer.newLine();
            writer.write("Generated: " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date()));
            writer.newLine();
            writer.write("Session duration: " + format1(durationMs / 1000.0D) + " s");
            writer.newLine();

            Runtime runtime = Runtime.getRuntime();
            long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
            long maxMb = Math.max(1L, runtime.maxMemory() / (1024L * 1024L));
            writer.write("JVM heap: " + usedMb + " / " + maxMb + " MB");
            writer.newLine();
            long gcCount = MetricsRegistry.gcCountSinceReset();
            long gcMs = MetricsRegistry.gcTimeMsSinceReset();
            writer.write("GC: " + gcCount + " collections, " + gcMs + " ms");
            writer.newLine();
            writer.write(
                "Mesh workers: " + format1(MetricsRegistry.meshLoad() * 100.0D)
                    + "% load, "
                    + MetricsRegistry.meshThreads()
                    + " thread(s)");
            writer.newLine();
            writer.write("Dimensions: " + safe.dimensions.size());
            writer.newLine();

            for (int i = 0; i < safe.dimensions.size(); i++) {
                writeDimension(writer, safe.dimensions.get(i));
            }
            if (safe.dimensions.isEmpty()) {
                writer.newLine();
                writer.write("No loaded dimensions were recorded during this session.");
                writer.newLine();
            }
        } finally {
            writer.close();
        }
        return file;
    }

    private static void writeDimension(BufferedWriter writer, MetricsSnapshot.DimensionEntry entry) throws IOException {
        writer.newLine();
        writer.write("=== Dimension " + entry.dimensionId + ": " + entry.name + " ===");
        writer.newLine();
        writer.write("Ticks recorded: " + entry.ticks);
        writer.newLine();
        writer.write(
            "TPS: " + format1(entry.tps)
                + ", tick average: "
                + format1(entry.tickAvgMs)
                + " ms, tick maximum: "
                + format1(entry.tickMaxMs)
                + " ms");
        writer.newLine();
        writer.write(
            "Entities total/mobs/items/xp: " + entry.entities
                + " / "
                + entry.mobs
                + " / "
                + entry.items
                + " / "
                + entry.experience);
        writer.newLine();
        writer.write(
            "Entity types: "
                + (entry.entitySummary == null || entry.entitySummary.isEmpty() ? "no data" : entry.entitySummary));
        writer.newLine();
        writer.write("Spawns per minute: " + format1(entry.spawnsPerMinute));
        writer.newLine();
        writer.write("Chunks per minute: " + format1(entry.chunksPerMinute));
        writer.newLine();
        writer.write(
            "Last >50 ms spike: " + (entry.lastSpike == null || entry.lastSpike.isEmpty() ? "none" : entry.lastSpike));
        writer.newLine();

        writer.write("Tick profile (sampled, " + entry.bucketTotal + " samples):");
        writer.newLine();
        for (int i = 0; i < entry.bucketSamples.length; i++) {
            long samples = entry.bucketSamples[i];
            double share = entry.bucketTotal <= 0L ? 0.0D : samples * 100.0D / (double) entry.bucketTotal;
            String label = i < BUCKET_LABELS.length ? BUCKET_LABELS[i] : "Bucket " + i;
            writer.write("  " + label + ": " + samples + " (" + format1(share) + "%)");
            writer.newLine();
        }

        writer.write("RWG chunk generation phases:");
        writer.newLine();
        for (int i = 0; i < entry.phaseAvgMs.length; i++) {
            String label = i < PHASE_LABELS.length ? PHASE_LABELS[i] : "Phase " + i;
            long count = i < entry.phaseCount.length ? entry.phaseCount[i] : 0L;
            String value = count == 0L ? "no data" : format2(entry.phaseAvgMs[i]) + " ms avg (" + count + " chunks)";
            writer.write("  " + label + ": " + value);
            writer.newLine();
        }
    }

    private static String format1(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }

    private static String format2(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static File resolveLogsDirectory() {
        MinecraftServer server = FMLCommonHandler.instance()
            .getMinecraftServerInstance();
        if (server == null) {
            server = MinecraftServer.getServer();
        }
        if (server != null) {
            return server.getFile("logs");
        }
        return new File("logs");
    }
}
