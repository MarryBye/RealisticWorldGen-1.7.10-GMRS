package com.marrybye.rwg;

import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;

import com.marrybye.configui.api.ConfigUiRegistry;
import com.marrybye.rwg.client.GuiRwgEffectiveness;
import com.marrybye.rwg.client.GuiRwgPreview;
import com.marrybye.rwg.client.RwgConfigProvider;
import com.marrybye.rwg.client.RwgCreateWorldHook;
import com.marrybye.rwg.metrics.MetricsSnapshot;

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
    public void openInGamePreview(final long seed, final int playerX, final int playerZ, final boolean legacyBiomeLists,
        final boolean canTeleport) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) {
            return;
        }
        mc.func_152344_a(new Runnable() {

            @Override
            public void run() {
                mc.displayGuiScreen(new GuiRwgPreview(seed, playerX, playerZ, legacyBiomeLists, canTeleport));
            }
        });
    }

    @Override
    public void openEffectiveness(final boolean recording, final long durationMs, final MetricsSnapshot snapshot) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) {
            return;
        }
        mc.func_152344_a(new Runnable() {

            @Override
            public void run() {
                if (mc.currentScreen instanceof GuiRwgEffectiveness) {
                    ((GuiRwgEffectiveness) mc.currentScreen).updateState(recording, durationMs, snapshot);
                } else {
                    mc.displayGuiScreen(new GuiRwgEffectiveness(recording, durationMs, snapshot));
                }
            }
        });
    }

    @Override
    public void clearPreviewCache() {
        GuiRwgPreview.clearCache();
    }
}
