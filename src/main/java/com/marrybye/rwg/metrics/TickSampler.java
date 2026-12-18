package com.marrybye.rwg.metrics;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Lightweight sampling profiler for the server tick and the Angelica chunk-mesh workers.
 *
 * <p>
 * The sampler wakes up every few milliseconds, walks the stack of the thread that currently ticks a world and
 * attributes the sample to a {@link TickBucket}. Because the world tick runs sequentially per dimension, a single
 * volatile "current dimension" is enough to build a per-dimension breakdown. Mesh workers are discovered by their
 * stack contents, so Angelica is never touched directly and the sampler works (and reports nothing) when it is absent.
 */
public final class TickSampler implements Runnable {

    private static final long INTERVAL_MS = 20L;
    private static final long DISCOVERY_MS = 15000L;
    private static final int MAX_FRAMES = 32;
    private static final double SMOOTHING = 0.1D;

    private final MetricsRegistry registry;

    private volatile boolean running;
    private volatile Thread serverThread;
    private volatile int currentDimension = Integer.MIN_VALUE;
    private volatile double meshLoad;
    private volatile int meshThreads;
    private volatile String lastServerFrame = "";

    private final List<Thread> meshThreadList = new ArrayList<Thread>();
    private Thread thread;

    TickSampler(MetricsRegistry registry) {
        this.registry = registry;
    }

    public synchronized void start() {
        if (running) {
            return;
        }
        running = true;
        thread = new Thread(this, "rwg-effectiveness-sampler");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        thread.start();
    }

    public synchronized void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            thread = null;
        }
    }

    void setServerThread(Thread thread) {
        this.serverThread = thread;
    }

    void setCurrentDimension(int dimensionId) {
        this.currentDimension = dimensionId;
    }

    void reset() {
        currentDimension = Integer.MIN_VALUE;
        lastServerFrame = "";
        meshLoad = 0.0D;
        meshThreads = 0;
    }

    public double meshLoad() {
        return meshLoad;
    }

    public int meshThreads() {
        return meshThreads;
    }

    public String lastServerFrame() {
        return lastServerFrame;
    }

    @Override
    public void run() {
        long lastDiscovery = 0L;
        while (running) {
            try {
                Thread.sleep(INTERVAL_MS);
            } catch (InterruptedException interrupted) {
                return;
            }
            long now = System.currentTimeMillis();
            // Avoid frequent Thread.getAllStackTraces() safepoints once mesh threads are known.
            if (meshThreads == 0 && now - lastDiscovery >= DISCOVERY_MS) {
                discoverMeshThreads();
                lastDiscovery = now;
            }
            sampleServer();
            sampleMesh();
        }
    }

    private void sampleServer() {
        Thread target = serverThread;
        int dimension = currentDimension;
        if (target == null || dimension == Integer.MIN_VALUE) {
            return;
        }
        long startedAt = System.nanoTime();
        StackTraceElement[] stack = target.getStackTrace();
        long elapsedMs = (System.nanoTime() - startedAt) / 1_000_000L;
        if (stack == null || stack.length == 0) {
            return;
        }
        String frames = formatFrames(stack);
        // A slow getStackTrace means the target was held at a safepoint for a long time, i.e. it was stuck inside the
        // frames we just captured. This is the cheapest way to catch a multi-hundred-millisecond freeze.
        lastServerFrame = elapsedMs >= 40L ? frames + " | stuck " + elapsedMs + " ms" : frames;
        TickBucket bucket = classifyServer(stack);
        registry.stats(dimension)
            .recordSample(bucket);
    }

    private static String formatFrames(StackTraceElement[] stack) {
        StringBuilder builder = new StringBuilder(96);
        int shown = 0;
        for (int i = 0; i < Math.min(stack.length, 12) && shown < 3; i++) {
            StackTraceElement el = stack[i];
            String cls = el.getClassName();
            if (cls.startsWith("java.") || cls.startsWith("sun.") || cls.startsWith("jdk.")) {
                continue;
            }
            int dot = cls.lastIndexOf('.');
            String simple = dot >= 0 ? cls.substring(dot + 1) : cls;
            if (shown > 0) {
                builder.append(" <- ");
            }
            builder.append(simple)
                .append('.')
                .append(el.getMethodName());
            shown++;
        }
        return builder.length() == 0 ? "unknown" : builder.toString();
    }

    private void sampleMesh() {
        List<Thread> threads;
        synchronized (meshThreadList) {
            threads = new ArrayList<Thread>(meshThreadList);
        }
        if (threads.isEmpty()) {
            return;
        }
        int busy = 0;
        int alive = 0;
        for (Thread candidate : threads) {
            if (!candidate.isAlive()) {
                continue;
            }
            alive++;
            if (candidate.getState() == Thread.State.RUNNABLE) {
                busy++;
            }
        }
        meshThreads = alive;
        double fraction = alive == 0 ? 0.0D : (double) busy / (double) alive;
        meshLoad = meshLoad * (1.0D - SMOOTHING) + fraction * SMOOTHING;
    }

    private void discoverMeshThreads() {
        List<Thread> found = new ArrayList<Thread>();
        try {
            for (Map.Entry<Thread, StackTraceElement[]> entry : Thread.getAllStackTraces()
                .entrySet()) {
                Thread candidate = entry.getKey();
                if (candidate == null || candidate == Thread.currentThread() || !candidate.isAlive()) {
                    continue;
                }
                String name = candidate.getName();
                if (candidate == serverThread || "main".equals(name)
                    || name.startsWith("Client thread")
                    || name.startsWith("Server thread")
                    || name.startsWith("Render thread")) {
                    continue;
                }
                StackTraceElement[] stack = entry.getValue();
                if (stack != null && stack.length > 0 && looksLikeMesh(stack)) {
                    found.add(candidate);
                }
            }
        } catch (SecurityException ignored) {
            return;
        }
        synchronized (meshThreadList) {
            meshThreadList.clear();
            meshThreadList.addAll(found);
            meshThreads = found.size();
        }
    }

    private static boolean looksLikeMesh(StackTraceElement[] stack) {
        int limit = Math.min(stack.length, MAX_FRAMES);
        for (int i = 0; i < limit; i++) {
            String cls = stack[i].getClassName();
            if (cls.startsWith("com.gtnewhorizons.angelica.rendering.celeritas")
                || cls.startsWith("org.embeddedt.embeddium")
                || cls.contains("ChunkBuilder")
                || cls.contains("chunk_builder")) {
                return true;
            }
        }
        return false;
    }

    private static TickBucket classifyServer(StackTraceElement[] stack) {
        int limit = Math.min(stack.length, MAX_FRAMES);
        for (int i = 0; i < limit; i++) {
            StackTraceElement frame = stack[i];
            String cls = frame.getClassName();
            String method = frame.getMethodName();
            if (cls.startsWith("com.marrybye.neorism")) {
                return TickBucket.NEORISM;
            }
            if (cls.equals("net.minecraft.world.SpawnerAnimals") || "findChunksForSpawning".equals(method)
                || "performWorldGenSpawning".equals(method)) {
                return TickBucket.SPAWN;
            }
            if (isChunkIo(cls)) {
                return TickBucket.IO;
            }
            if (isLightMethod(method)) {
                return TickBucket.LIGHT;
            }
            if (isChunkGen(cls)) {
                return TickBucket.CHUNK_GEN;
            }
            if (isEntityTick(cls, method)) {
                return TickBucket.ENTITY;
            }
            if (isWorldOrBlockTick(cls)) {
                return TickBucket.WORLD_TICK;
            }
        }
        return TickBucket.OTHER;
    }

    private static boolean isChunkIo(String cls) {
        return cls.startsWith("net.minecraft.world.chunk.storage")
            || cls.startsWith("net.minecraftforge.common.chunkio")
            || cls.contains("RegionFile")
            || cls.startsWith("java.util.zip");
    }

    private static boolean isLightMethod(String method) {
        return "updateLightByType".equals(method) || "generateSkylightMap".equals(method)
            || "relightBlock".equals(method)
            || "generateHeightMap".equals(method)
            || "checkChunkLighting".equals(method)
            || "computeLightValue".equals(method);
    }

    private static boolean isChunkGen(String cls) {
        return cls.startsWith("rwg.") || cls.startsWith("com.marrybye.rwg.")
            || cls.startsWith("net.minecraft.world.gen")
            || cls.startsWith("net.minecraft.world.chunk.ChunkProvider");
    }

    private static boolean isEntityTick(String cls, String method) {
        return cls.startsWith("net.minecraft.entity.")
            || (cls.startsWith("net.minecraft.world.World") && "updateEntities".equals(method))
            || "updateEntityWithOptionalForce".equals(method)
            || cls.startsWith("net.minecraft.server.management.EntityTracker");
    }

    private static boolean isWorldOrBlockTick(String cls) {
        return cls.startsWith("net.minecraft.world.") || cls.startsWith("net.minecraft.block.")
            || cls.startsWith("net.minecraft.server.management.");
    }
}
