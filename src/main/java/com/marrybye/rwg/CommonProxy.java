package com.marrybye.rwg;

import com.marrybye.rwg.metrics.MetricsSnapshot;
import com.marrybye.rwg.network.RwgNetwork;
import com.marrybye.rwg.server.ServerTasks;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

/** Server-safe side setup. */
public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        RwgNetwork.init();
        ServerTasks.init();
    }

    public void init(FMLInitializationEvent event) {}

    public void openInGamePreview(long seed, int playerX, int playerZ, boolean legacyBiomeLists, boolean canTeleport) {}

    public void openEffectiveness(boolean recording, long durationMs, MetricsSnapshot snapshot) {}

    public void clearPreviewCache() {}
}
