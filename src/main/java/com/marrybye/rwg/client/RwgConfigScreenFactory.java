package com.marrybye.rwg.client;

import com.marrybye.configui.client.ConfigUiFactory;

import rwg.RWG;

public class RwgConfigScreenFactory extends ConfigUiFactory {

    public RwgConfigScreenFactory() {
        super(RWG.MODID, RwgConfigScreen.class);
    }
}
