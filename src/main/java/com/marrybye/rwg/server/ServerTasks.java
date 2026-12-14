package com.marrybye.rwg.server;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.apache.logging.log4j.Level;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import rwg.RWG;

/**
 * Runs work on the server thread. Network handlers are invoked on the Netty thread; anything that touches a world, a
 * chunk provider or a player position has to be moved here first.
 */
public final class ServerTasks {

    private static final Queue<Runnable> QUEUE = new ConcurrentLinkedQueue<Runnable>();
    private static final int MAX_PER_TICK = 64;
    private static boolean initialized;

    private ServerTasks() {}

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        cpw.mods.fml.common.FMLCommonHandler.instance()
            .bus()
            .register(new Handler());
    }

    public static void schedule(Runnable task) {
        if (task != null) {
            QUEUE.add(task);
        }
    }

    private static void drain() {
        for (int i = 0; i < MAX_PER_TICK; i++) {
            Runnable task = QUEUE.poll();
            if (task == null) {
                return;
            }
            try {
                task.run();
            } catch (Throwable throwable) {
                RWG.LOG.log(Level.ERROR, "Scheduled RWG task failed", throwable);
            }
        }
    }

    public static final class Handler {

        @SubscribeEvent
        public void onServerTick(TickEvent.ServerTickEvent event) {
            if (event.phase == TickEvent.Phase.END) {
                drain();
            }
        }
    }
}
