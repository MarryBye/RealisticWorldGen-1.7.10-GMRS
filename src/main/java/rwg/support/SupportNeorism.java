package rwg.support;

import java.lang.reflect.Field;

import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeGenBase;

import rwg.RWG;
import rwg.api.RWGBiomes;
import rwg.surface.SurfaceGrassland;
import rwg.terrain.TerrainHilly;

/**
 * Soft Neorism bridge: registers the Vampire Forest as a full-size cool/cold RWG biome (matching its 0.3F temperature
 * and COLD/CONIFEROUS/SPOOKY tags) so its dark spruce trees, cursed earth/grass, orchids, giant roots, and macro-grid
 * structures (Velmorra Portal, Mother Tree, Vampire Crypt, Vampire Hut) generate reliably.
 */
public final class SupportNeorism {

    private SupportNeorism() {}

    public static void init() {
        try {
            if (!isVampireForestEnabled()) {
                return;
            }
            Class<?> modBiomes = Class.forName("com.marrybye.neorism.common.core.ModBiomes");
            Field field = modBiomes.getField("vampireForest");
            Object value = field.get(null);
            if (!(value instanceof BiomeGenBase)) {
                return;
            }
            BiomeGenBase vampireForest = (BiomeGenBase) value;
            Support.addBiome(
                new RealisticBiomeSupport(
                    vampireForest,
                    RWGBiomes.baseRiverCold,
                    // Gentle rolling forest hills (Y ~66..108) so Vampire Huts (slope <= 4), Mother Trees (Y <= 120),
                    // and Velmorra Portals (Y <= 120) generate reliably inside the forest.
                    new TerrainHilly(230.0F, 55.0F, 35.0F),
                    new SurfaceGrassland(
                        vampireForest.topBlock,
                        vampireForest.fillerBlock,
                        Blocks.stone,
                        Blocks.cobblestone)),
                Support.BiomeCategory.COLD);
            RWG.LOG.info("RWG: Neorism Vampire Forest registered in the Cold/Boreal biome pool.");
        } catch (Throwable ignored) {
            // Neorism is optional and its internal field names may change; never block RWG loading because of it.
        }
    }

    private static boolean isVampireForestEnabled() {
        try {
            Class<?> configClass = Class.forName("com.marrybye.neorism.Config");
            Field enabledField = configClass.getField("generateVampireForest");
            return enabledField.getBoolean(null);
        } catch (Throwable ignored) {
            return true;
        }
    }
}
