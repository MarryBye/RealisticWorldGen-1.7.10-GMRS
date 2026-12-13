package com.marrybye.rwg.compat;

import java.lang.reflect.Field;

import net.minecraft.world.biome.BiomeGenBase;

import cpw.mods.fml.common.Loader;
import rwg.RWG;
import rwg.biomes.realistic.RealisticBiomeBase;
import rwg.biomes.realistic.ocean.RealisticBiomeOcean;
import rwg.config.ConfigRWG;

/**
 * Soft Aqua Acrobatics bridge owned by RWG.
 *
 * <p>
 * When Aqua Acrobatics is installed, RWG wraps Aqua's real 26.4 ocean biomes (Frozen, Cold, Ocean, Lukewarm, Warm and
 * their Deep variants) in {@link RealisticBiomeOcean} instances mapped directly to the 5-band 26.4 temperature scale.
 * Aqua Acrobatics therefore needs zero RWG-specific compatibility code: its water colours, corals, kelp, seagrass,
 * fish, drowned, shipwrecks, ocean ruins, and deep-ocean monuments all work natively on standard ocean biomes.
 */
public final class AquaCompat {

    private static boolean active;

    // [0] = Deep Ocean (temp bands 0..4), [1] = Shallow Ocean (temp bands 0..4), matching 26.4 OverworldBiomeBuilder.
    private static final RealisticBiomeBase[] DEEP_OCEANS = new RealisticBiomeBase[5];
    private static final RealisticBiomeBase[] SHALLOW_OCEANS = new RealisticBiomeBase[5];

    private AquaCompat() {}

    public static void init() {
        active = false;
        if (!ConfigRWG.aquaCompat || !Loader.isModLoaded("aquaacrobatics")) {
            return;
        }
        try {
            Class<?> aquaBiomes = Class.forName("com.marrybye.aquaacrobatics.common.world.AquaBiomes");
            BiomeGenBase frozen = getBiome(aquaBiomes, "frozenOcean");
            BiomeGenBase cold = getBiome(aquaBiomes, "coldOcean");
            BiomeGenBase lukewarm = getBiome(aquaBiomes, "lukewarmOcean");
            BiomeGenBase warm = getBiome(aquaBiomes, "warmOcean");
            BiomeGenBase deepFrozen = getBiome(aquaBiomes, "deepFrozenOcean");
            BiomeGenBase deepCold = getBiome(aquaBiomes, "deepColdOcean");
            BiomeGenBase deepLukewarm = getBiome(aquaBiomes, "deepLukewarmOcean");

            if (frozen == null || cold == null || lukewarm == null || warm == null) {
                return;
            }

            // Exact 26.4 OverworldBiomeBuilder.OCEANS[1] (shallow) & OCEANS[0] (deep):
            // Band 0: Frozen / Deep Frozen
            // Band 1: Cold / Deep Cold
            // Band 2: Ocean / Deep Ocean
            // Band 3: Lukewarm / Deep Lukewarm
            // Band 4: Warm Ocean (shallow & deep both Warm Ocean in 26.4 so coral reefs are never replaced by
            // monuments)
            SHALLOW_OCEANS[0] = new RealisticBiomeOcean(frozen, false);
            SHALLOW_OCEANS[1] = new RealisticBiomeOcean(cold, false);
            SHALLOW_OCEANS[2] = new RealisticBiomeOcean(BiomeGenBase.ocean, false);
            SHALLOW_OCEANS[3] = new RealisticBiomeOcean(lukewarm, false);
            SHALLOW_OCEANS[4] = new RealisticBiomeOcean(warm, false);

            DEEP_OCEANS[0] = new RealisticBiomeOcean(deepFrozen != null ? deepFrozen : frozen, true);
            DEEP_OCEANS[1] = new RealisticBiomeOcean(deepCold != null ? deepCold : cold, true);
            DEEP_OCEANS[2] = new RealisticBiomeOcean(BiomeGenBase.deepOcean, true);
            DEEP_OCEANS[3] = new RealisticBiomeOcean(deepLukewarm != null ? deepLukewarm : lukewarm, true);
            DEEP_OCEANS[4] = SHALLOW_OCEANS[4];

            active = true;
            RWG.LOG.info("RWG: Aqua Acrobatics 26.4 ocean biome bridge enabled.");
        } catch (Throwable t) {
            active = false;
            RWG.LOG.warn("RWG: Aqua Acrobatics ocean bridge unavailable; falling back to RWG ocean biomes.", t);
        }
    }

    public static boolean isActive() {
        return active;
    }

    public static RealisticBiomeBase getOcean(int tempBand, boolean deep) {
        int idx = Math.max(0, Math.min(4, tempBand));
        return deep ? DEEP_OCEANS[idx] : SHALLOW_OCEANS[idx];
    }

    private static BiomeGenBase getBiome(Class<?> cls, String fieldName) throws Exception {
        Field field = cls.getField(fieldName);
        Object value = field.get(null);
        return value instanceof BiomeGenBase ? (BiomeGenBase) value : null;
    }
}
