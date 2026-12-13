package com.marrybye.rwg;

import com.marrybye.configui.api.ConfigUiRegistry;
import com.marrybye.rwg.client.RwgConfigProvider;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

/** Client-only setup. */
public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        ConfigUiRegistry.register(new RwgConfigProvider());
    }

    @Override
    public void init(FMLInitializationEvent event) {}
}
