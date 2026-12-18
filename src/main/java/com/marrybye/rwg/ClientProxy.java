package com.marrybye.rwg;

import net.minecraft.client.Minecraft;
import net.minecraftforge.common.MinecraftForge;

import com.marrybye.mbui.api.MbUiRegistry;
import com.marrybye.rwg.client.GuiRwgEffectiveness;
import com.marrybye.rwg.client.RwgConfigProvider;
import com.marrybye.rwg.client.RwgCreateWorldHook;
import com.marrybye.rwg.compat.RwgPreviewProvider;
import com.marrybye.rwg.metrics.MetricsSnapshot;

import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;

/** Client-only setup. */
public class ClientProxy extends CommonProxy {

    @Override
    public void preInit(FMLPreInitializationEvent event) {
        super.preInit(event);
        MbUiRegistry.register(new RwgConfigProvider());
    }

    @Override
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(new RwgCreateWorldHook());
    }

    @Override
    public void openEffectiveness(final boolean recording, final long durationMs, final MetricsSnapshot snapshot,
        final String reportPath) {
        final Minecraft mc = Minecraft.getMinecraft();
        if (mc == null) {
            return;
        }
        mc.func_152344_a(new Runnable() {

            @Override
            public void run() {
                if (mc.currentScreen instanceof GuiRwgEffectiveness) {
                    ((GuiRwgEffectiveness) mc.currentScreen).updateState(recording, durationMs, snapshot, reportPath);
                } else {
                    mc.displayGuiScreen(new GuiRwgEffectiveness(recording, durationMs, snapshot, reportPath));
                }
            }
        });
    }

    @Override
    public void clearPreviewCache() {
        RwgPreviewProvider.clearCache();
    }
}
