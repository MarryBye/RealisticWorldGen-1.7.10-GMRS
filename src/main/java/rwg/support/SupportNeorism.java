package rwg.support;

import java.lang.reflect.Field;

import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeGenBase;

import rwg.api.RWGBiomes;
import rwg.surface.SurfaceGrassland;
import rwg.terrain.TerrainHilly;

/**
 * Soft Neorism bridge: adds the Vampire Forest to the RWG small-biome pool without a compile dependency on Neorism.
 * The biome keeps its own decoration, trees, cursed ground and spawn list because RealisticBiomeSupport delegates
 * decoration back to the original BiomeGenBase.
 */
public final class SupportNeorism {

    private SupportNeorism() {}

    public static void init() {
        try {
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
                    new TerrainHilly(230.0F, 90.0F, 40.0F),
                    new SurfaceGrassland(
                        vampireForest.topBlock,
                        vampireForest.fillerBlock,
                        Blocks.stone,
                        Blocks.cobblestone)),
                Support.BiomeCategory.SMALL);
        } catch (Throwable ignored) {
            // Neorism is optional and its internal field names may change; never block RWG loading because of it.
        }
    }
}
