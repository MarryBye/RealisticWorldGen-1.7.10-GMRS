package com.marrybye.rwg.network;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import rwg.RWG;

/** Network channel for the {@code /rwg_effectiveness} profiler control and snapshot flow. */
public final class RwgNetwork {

    public static final SimpleNetworkWrapper CHANNEL = NetworkRegistry.INSTANCE.newSimpleChannel(RWG.MODID);

    private static boolean initialized;

    private RwgNetwork() {}

    public static void init() {
        if (initialized) return;
        initialized = true;
        CHANNEL.registerMessage(PacketOpenEffectiveness.Handler.class, PacketOpenEffectiveness.class, 2, Side.CLIENT);
        CHANNEL.registerMessage(
            PacketRequestEffectiveness.Handler.class,
            PacketRequestEffectiveness.class,
            3,
            Side.SERVER);
    }
}
