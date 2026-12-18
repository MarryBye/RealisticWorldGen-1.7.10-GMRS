package com.marrybye.rwg.compat;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.biome.BiomeGenBase;

import cpw.mods.fml.common.Loader;
import rwg.RWG;
import rwg.api.RWGBiomes;
import rwg.biomes.realistic.RealisticBiomeBase;
import rwg.biomes.realistic.ocean.RealisticBiomeOcean;
import rwg.config.ConfigRWG;

/**
 * Soft Aqua Acrobatics bridge owned by RWG.
 *
 * <p>
 * When Aqua Acrobatics is installed, every ocean and river column is assigned one of Aqua's own 26.4 biomes
 * (Ocean, Deep Ocean, Warm, Lukewarm, Cold, Frozen and their deep variants, River and Frozen River). RWG and
 * Minecraft base water biomes are therefore never generated, and Aqua's water colours, reefs, kelp, seagrass, fish,
 * drowned, shipwrecks, ocean ruins and deep-ocean monuments all work through the standard biome checks.
 */
public final class AquaCompat {

    private static boolean initialized;
    private static boolean active;

    // [0] = Deep Ocean (temp bands 0..4), [1] = Shallow Ocean (temp bands 0..4), matching 26.4 OverworldBiomeBuilder.
    private static final RealisticBiomeBase[] DEEP_OCEANS = new RealisticBiomeBase[5];
    private static final RealisticBiomeBase[] SHALLOW_OCEANS = new RealisticBiomeBase[5];
    private static final List<BiomeGenBase> WATER_BIOMES = new ArrayList<BiomeGenBase>();

    private static BiomeGenBase aquaRiver;
    private static BiomeGenBase aquaFrozenRiver;

    private AquaCompat() {}

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        active = false;
        WATER_BIOMES.clear();
        aquaRiver = null;
        aquaFrozenRiver = null;
        for (int i = 0; i < DEEP_OCEANS.length; i++) {
            DEEP_OCEANS[i] = null;
            SHALLOW_OCEANS[i] = null;
        }
        if (!ConfigRWG.aquaCompat || !Loader.isModLoaded("aquaacrobatics")) {
            return;
        }
        try {
            Class<?> aquaBiomes = Class.forName("com.marrybye.aquaacrobatics.common.world.AquaBiomes");
            BiomeGenBase frozen = getBiome(aquaBiomes, "frozenOcean");
            BiomeGenBase cold = getBiome(aquaBiomes, "coldOcean");
            BiomeGenBase lukewarm = getBiome(aquaBiomes, "lukewarmOcean");
            BiomeGenBase warm = getBiome(aquaBiomes, "warmOcean");
            BiomeGenBase ocean = getBiome(aquaBiomes, "oceanBiome");
            BiomeGenBase deepFrozen = getBiome(aquaBiomes, "deepFrozenOcean");
            BiomeGenBase deepCold = getBiome(aquaBiomes, "deepColdOcean");
            BiomeGenBase deepLukewarm = getBiome(aquaBiomes, "deepLukewarmOcean");
            BiomeGenBase deepOcean = getBiome(aquaBiomes, "deepOceanBiome");
            BiomeGenBase river = getBiome(aquaBiomes, "river");
            BiomeGenBase frozenRiver = getBiome(aquaBiomes, "frozenRiver");

            if (frozen == null || cold == null
                || lukewarm == null
                || warm == null
                || ocean == null
                || deepOcean == null
                || river == null
                || frozenRiver == null) {
                RWG.LOG.warn(
                    "RWG: Aqua Acrobatics is missing the 26.4 ocean/river biomes; using RWG water biomes instead.");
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
            SHALLOW_OCEANS[2] = new RealisticBiomeOcean(ocean, false);
            SHALLOW_OCEANS[3] = new RealisticBiomeOcean(lukewarm, false);
            SHALLOW_OCEANS[4] = new RealisticBiomeOcean(warm, false);

            DEEP_OCEANS[0] = new RealisticBiomeOcean(deepFrozen != null ? deepFrozen : frozen, true);
            DEEP_OCEANS[1] = new RealisticBiomeOcean(deepCold != null ? deepCold : cold, true);
            DEEP_OCEANS[2] = new RealisticBiomeOcean(deepOcean, true);
            DEEP_OCEANS[3] = new RealisticBiomeOcean(deepLukewarm != null ? deepLukewarm : lukewarm, true);
            DEEP_OCEANS[4] = SHALLOW_OCEANS[4];

            aquaRiver = river;
            aquaFrozenRiver = frozenRiver;
            for (int band = 0; band < 5; band++) {
                addWaterBiome(DEEP_OCEANS[band].baseBiome);
                addWaterBiome(SHALLOW_OCEANS[band].baseBiome);
            }
            addWaterBiome(aquaRiver);
            addWaterBiome(aquaFrozenRiver);

            active = true;
            RWG.LOG.info("RWG: Aqua Acrobatics 26.4 ocean and river biome bridge enabled.");
        } catch (Throwable t) {
            active = false;
            RWG.LOG.warn("RWG: Aqua Acrobatics biome bridge unavailable; falling back to RWG water biomes.", t);
        }
    }

    public static boolean isActive() {
        return active;
    }

    public static RealisticBiomeBase getOcean(int tempBand, boolean deep) {
        int idx = Math.max(0, Math.min(4, tempBand));
        return deep ? DEEP_OCEANS[idx] : SHALLOW_OCEANS[idx];
    }

    /**
     * Replaces an RWG or vanilla river biome with the matching Aqua 26.4 river biome: the frozen bands use Frozen
     * River, every other climate band uses River. Returns the fallback when Aqua is not active.
     */
    public static BiomeGenBase getRiver(BiomeGenBase fallback) {
        if (!active) {
            return fallback;
        }
        if (fallback == RWGBiomes.baseRiverIce || fallback == BiomeGenBase.frozenRiver) {
            return aquaFrozenRiver;
        }
        return aquaRiver;
    }

    /** True for every Aqua biome registered by {@link #init()} as an ocean or river. */
    public static boolean isAquaWaterBiome(BiomeGenBase biome) {
        return biome != null && WATER_BIOMES.contains(biome);
    }

    public static BiomeGenBase[] getWaterBiomes() {
        return WATER_BIOMES.toArray(new BiomeGenBase[WATER_BIOMES.size()]);
    }

    private static void addWaterBiome(BiomeGenBase biome) {
        if (biome != null && !WATER_BIOMES.contains(biome)) {
            WATER_BIOMES.add(biome);
        }
    }

    private static BiomeGenBase getBiome(Class<?> cls, String fieldName) throws Exception {
        Field field = cls.getField(fieldName);
        Object value = field.get(null);
        return value instanceof BiomeGenBase ? (BiomeGenBase) value : null;
    }
}
