package com.marrybye.rwg;

import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;

import com.marrybye.configui.api.ConfigUiRegistry;
import com.marrybye.rwg.client.GuiRwgPreview;
import com.marrybye.rwg.client.RwgConfigProvider;
import com.marrybye.rwg.client.RwgCreateWorldHook;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

/** Client-only setup. */
public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        ConfigUiRegistry.register(new RwgConfigProvider());
    }

    @Override
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(new RwgCreateWorldHook());
    }

    @Override
    public void openInGamePreview(long seed, int playerX, int playerZ, boolean legacyBiomeLists, boolean canTeleport) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc != null) {
            mc.displayGuiScreen(new GuiRwgPreview(seed, playerX, playerZ, legacyBiomeLists, canTeleport));
        }
    }
}
