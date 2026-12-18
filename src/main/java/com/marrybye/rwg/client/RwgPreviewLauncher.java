package com.marrybye.rwg.client;

import java.util.Random;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiCreateWorld;

import com.marrybye.worldclimatecontroller.client.GuiWccPreview;
import com.marrybye.worldclimatecontroller.client.PreviewSeedBridge;

import rwg.config.ConfigRWG;

/** Opens the WCC-hosted preview screen in create-world mode for RWG's Preview button. */
public final class RwgPreviewLauncher {

    private RwgPreviewLauncher() {}

    public static void openCreateWorld(final GuiCreateWorld parent) {
        if (parent == null) {
            return;
        }
        String initial = RwgCreateWorldHook.readSeedText(parent);
        if (initial == null || initial.trim()
            .isEmpty()) {
            initial = Long.toString(new Random().nextLong());
        } else {
            initial = initial.trim();
        }
        String context = ConfigRWG.fixedBiomeListsForNewWorlds ? "legacy=0" : "legacy=1";
        GuiWccPreview screen = new GuiWccPreview(parent, "rwg", context, initial, new PreviewSeedBridge() {

            @Override
            public void applySeed(String seedText) {
                RwgCreateWorldHook.writeSeedText(parent, seedText);
            }
        });
        Minecraft.getMinecraft()
            .displayGuiScreen(screen);
    }
}
