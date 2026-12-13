package com.marrybye.rwg;

import com.marrybye.rwg.network.RwgNetwork;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

/** Server-safe side setup. */
public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        RwgNetwork.init();
    }

    public void init(FMLInitializationEvent event) {}

    public void openInGamePreview(long seed, int playerX, int playerZ, boolean legacyBiomeLists, boolean canTeleport) {}
}
