package com.marrybye.rwg.compat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.marrybye.worldclimatecontroller.api.BiomeDescriptor;
import com.marrybye.worldclimatecontroller.api.BiomeRegistry;
import com.marrybye.worldclimatecontroller.api.BiomeRole;
import com.marrybye.worldclimatecontroller.api.BiomeSelectionEngine;
import com.marrybye.worldclimatecontroller.api.ClimateBands;
import com.marrybye.worldclimatecontroller.api.PlacementContext;
import com.marrybye.worldclimatecontroller.api.WorldClimate;

import rwg.RWG;
import rwg.api.RWGBiomes;
import rwg.biomes.realistic.RealisticBiomeBase;
import rwg.biomes.realistic.ocean.RealisticBiomeOcean;
import rwg.support.RealisticBiomeSupport;
import rwg.surface.SurfaceGrassland;
import rwg.terrain.TerrainHilly;

/**
 * RWG's adapter to WorldClimateController: RWG exposes its terrain profiles as WCC biome descriptors and asks WCC
 * which profile/biome belongs in each ocean, coast and land column. RWG no longer computes climate or knows Aqua
 * internals; Aqua simply owns the water roles by higher WCC priority.
 *
 * <p>
 * Land and coast descriptors carry the same temperature-band and humidity constraints the old RWG climate pools used.
 * Continental selection is unanchored so WCC's coherent placement variation noise gives broad irregular regions;
 * island cells/sites pass an anchor cell instead so every column of an island site picks the same biome.
 */
public final class RwgWccCompat {

    public static final String WORLD_TYPE_ID = "rwg";

    private static final float HUMIDITY_MIN = -1.0F;
    private static final float HUMIDITY_MAX = 1.0F;
    private static final float TEMPERATURE_MIN = -2.0F;
    private static final float TEMPERATURE_MAX = 2.0F;
    private static final float WARM_WET_MIN = ClimateBands.HUM_2_MAX;
    private static final float HOT_HUMID_MIN = ClimateBands.HUM_3_MAX;
    /** RWG's cold-to-snowy sub-band border: colder half of the Cold band, matching 26.4 Snowy Taiga borders. */
    private static final float COLD_SNOWY_MAX = -0.32F;

    private static final Map<String, RealisticBiomeBase> PROFILES = new HashMap<String, RealisticBiomeBase>();
    private static final Map<String, RealisticBiomeBase> WRAPPERS = new HashMap<String, RealisticBiomeBase>();
    private static boolean staticRegistered;
    private static boolean landRegistered;

    private RwgWccCompat() {}

    /** Registers RWG water/coast profiles and initializes its static biome profiles after BaseBiomes.load(). */
    public static void registerStaticDescriptors() {
        if (staticRegistered) {
            return;
        }
        staticRegistered = true;

        registerProfile(RealisticBiomeBase.oceanIce, BiomeRole.OCEAN, 0, 0, HUMIDITY_MIN, HUMIDITY_MAX, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanCold, BiomeRole.OCEAN, 1, 1, HUMIDITY_MIN, HUMIDITY_MAX, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanTemperate, BiomeRole.OCEAN, 2, 2, HUMIDITY_MIN, HUMIDITY_MAX, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanWet, BiomeRole.OCEAN, 3, 3, HUMIDITY_MIN, HUMIDITY_MAX, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanHot, BiomeRole.OCEAN, 4, 4, HUMIDITY_MIN, HUMIDITY_MAX, 50, 1.0F);

        registerProfile(
            RealisticBiomeBase.oceanDeepIce,
            BiomeRole.DEEP_OCEAN,
            0,
            0,
            HUMIDITY_MIN,
            HUMIDITY_MAX,
            50,
            1.0F);
        registerProfile(
            RealisticBiomeBase.oceanDeepCold,
            BiomeRole.DEEP_OCEAN,
            1,
            1,
            HUMIDITY_MIN,
            HUMIDITY_MAX,
            50,
            1.0F);
        registerProfile(
            RealisticBiomeBase.oceanDeepTemperate,
            BiomeRole.DEEP_OCEAN,
            2,
            2,
            HUMIDITY_MIN,
            HUMIDITY_MAX,
            50,
            1.0F);
        registerProfile(
            RealisticBiomeBase.oceanDeepWet,
            BiomeRole.DEEP_OCEAN,
            3,
            3,
            HUMIDITY_MIN,
            HUMIDITY_MAX,
            50,
            1.0F);
        // 26.4 maps the hot deep ocean to the same Ocean Oasis/warm profile as the shallow hot ocean.
        registerProfile(RealisticBiomeBase.oceanHot, BiomeRole.DEEP_OCEAN, 4, 4, HUMIDITY_MIN, HUMIDITY_MAX, 50, 1.0F);

        // Coasts restore the old humidity-dependent mapping: cold cliff/slope, warm mangrove/dunes,
        // hot oasis/dunes, plus frozen ice coast and temperate dunes.
        registerProfile(RealisticBiomeBase.coastIce, BiomeRole.COAST, 0, 0, HUMIDITY_MIN, HUMIDITY_MAX, 0, 1.0F);
        registerProfile(
            RealisticBiomeBase.coastColdCliff,
            BiomeRole.COAST,
            1,
            1,
            HUMIDITY_MIN,
            ClimateBands.HUM_1_MAX,
            0,
            1.0F);
        registerProfile(
            RealisticBiomeBase.coastColdSlope,
            BiomeRole.COAST,
            1,
            1,
            ClimateBands.HUM_1_MAX,
            HUMIDITY_MAX,
            0,
            1.0F);
        registerProfile(RealisticBiomeBase.coastDunes, BiomeRole.COAST, 2, 2, HUMIDITY_MIN, HUMIDITY_MAX, 0, 1.0F);
        registerProfile(RealisticBiomeBase.coastDunes, BiomeRole.COAST, 3, 3, HUMIDITY_MIN, WARM_WET_MIN, 0, 1.0F);
        registerProfile(RealisticBiomeBase.coastDunes, BiomeRole.COAST, 4, 4, HUMIDITY_MIN, HOT_HUMID_MIN, 0, 1.0F);
        registerProfile(RealisticBiomeBase.coastMangrove, BiomeRole.COAST, 3, 3, WARM_WET_MIN, HUMIDITY_MAX, 0, 1.0F);
        registerProfile(RealisticBiomeBase.coastOasis, BiomeRole.COAST, 4, 4, HOT_HUMID_MIN, HUMIDITY_MAX, 0, 1.0F);

        // RWG base rivers as fallback water-role descriptors below Aqua's positive owner tier.
        registerRiver(RWGBiomes.baseRiverIce, 0, 0, 1.0F);
        registerRiver(RWGBiomes.baseRiverCold, 1, 1, 1.0F);
        registerRiver(RWGBiomes.baseRiverTemperate, 2, 2, 1.0F);
        registerRiver(RWGBiomes.baseRiverWet, 3, 3, 0.7F);
        registerRiver(RWGBiomes.baseRiverHot, 4, 4, 1.0F);
        registerRiver(RWGBiomes.baseRiverOasis, 3, 4, 0.3F);
    }

    public static boolean isLandRegistered() {
        return landRegistered;
    }

    public static void markLandRegistered() {
        landRegistered = true;
    }

    public static void registerLandProfiles(List<RealisticBiomeBase> snow, List<RealisticBiomeBase> coldSnowy,
        List<RealisticBiomeBase> cold, List<RealisticBiomeBase> temperate, List<RealisticBiomeBase> warmDry,
        List<RealisticBiomeBase> wet, List<RealisticBiomeBase> hot, List<RealisticBiomeBase> hotHumid,
        List<RealisticBiomeBase> small) {
        if (landRegistered) {
            return;
        }
        landRegistered = true;
        registerPool(snow, 0, 0, TEMPERATURE_MIN, TEMPERATURE_MAX, HUMIDITY_MIN, HUMIDITY_MAX);
        registerPool(coldSnowy, 1, 1, TEMPERATURE_MIN, COLD_SNOWY_MAX, HUMIDITY_MIN, HUMIDITY_MAX);
        registerPool(cold, 1, 1, COLD_SNOWY_MAX, TEMPERATURE_MAX, HUMIDITY_MIN, HUMIDITY_MAX);
        registerPool(temperate, 2, 2, TEMPERATURE_MIN, TEMPERATURE_MAX, HUMIDITY_MIN, HUMIDITY_MAX);
        registerPool(warmDry, 3, 3, TEMPERATURE_MIN, TEMPERATURE_MAX, HUMIDITY_MIN, WARM_WET_MIN);
        registerPool(wet, 3, 3, TEMPERATURE_MIN, TEMPERATURE_MAX, WARM_WET_MIN, HUMIDITY_MAX);
        registerPool(hot, 4, 4, TEMPERATURE_MIN, TEMPERATURE_MAX, HUMIDITY_MIN, HOT_HUMID_MIN);
        registerPool(hotHumid, 4, 4, TEMPERATURE_MIN, TEMPERATURE_MAX, HOT_HUMID_MIN, HUMIDITY_MAX);
        registerSmallPool(small);
    }

    private static void registerPool(List<RealisticBiomeBase> pool, int minBand, int maxBand, float minTemperature,
        float maxTemperature, float minHumidity, float maxHumidity) {
        if (pool == null) {
            return;
        }
        for (RealisticBiomeBase rb : pool) {
            if (rb != null && !(rb instanceof RealisticBiomeOcean)) {
                float weight = 1.0F;
                float placementScale = 1.0F;
                if (rb instanceof RealisticBiomeSupport) {
                    weight = ((RealisticBiomeSupport) rb).placementWeight;
                    placementScale = ((RealisticBiomeSupport) rb).placementScale;
                }
                registerProfile(
                    rb,
                    BiomeRole.LAND,
                    minBand,
                    maxBand,
                    minTemperature,
                    maxTemperature,
                    minHumidity,
                    maxHumidity,
                    0,
                    weight,
                    placementScale);
            }
        }
    }

    private static void registerSmallPool(List<RealisticBiomeBase> pool) {
        if (pool == null) {
            return;
        }
        for (RealisticBiomeBase rb : pool) {
            if (rb != null && rb.baseBiome != null) {
                float weight = rb instanceof RealisticBiomeSupport ? ((RealisticBiomeSupport) rb).placementWeight
                    : 1.0F;
                registerProfile(
                    rb,
                    BiomeRole.LAND,
                    0,
                    4,
                    TEMPERATURE_MIN,
                    TEMPERATURE_MAX,
                    HUMIDITY_MIN,
                    HUMIDITY_MAX,
                    0,
                    weight,
                    0.08F);
            }
        }
    }

    private static void registerRiver(BiomeGenBase biome, int minBand, int maxBand, float weight) {
        registerRiver(biome, minBand, maxBand, HUMIDITY_MIN, HUMIDITY_MAX, weight);
    }

    private static void registerRiver(BiomeGenBase biome, int minBand, int maxBand, float minHumidity,
        float maxHumidity, float weight) {
        if (biome == null) {
            return;
        }
        BiomeRegistry.register(
            new BiomeDescriptor(biome, RWG.MODID).roles(BiomeRole.RIVER)
                .temperatureBands(minBand, maxBand)
                .humidity(minHumidity, maxHumidity)
                .priority(40)
                .weight(weight)
                .worldTypes(WORLD_TYPE_ID));
    }

    /**
     * Registers a third-party water biome as RWG ocean fallback (below Aqua's positive owner tier). Used by the BOP
     * sub-ocean biomes, which run through RWG's ocean floor terrain wrapper.
     */
    public static void registerSupportOcean(BiomeGenBase biome, boolean deep, int minBand, int maxBand, float weight,
        float placementScale) {
        if (biome == null) {
            return;
        }
        RealisticBiomeOcean profile = new RealisticBiomeOcean(biome, deep);
        registerProfile(
            profile,
            deep ? BiomeRole.DEEP_OCEAN : BiomeRole.OCEAN,
            minBand,
            maxBand,
            TEMPERATURE_MIN,
            TEMPERATURE_MAX,
            HUMIDITY_MIN,
            HUMIDITY_MAX,
            50,
            weight,
            placementScale);
    }

    /** Registers a third-party river biome as an RWG/WCC river fallback (below Aqua's owner tier). */
    public static void registerSupportRiver(BiomeGenBase biome, int minBand, int maxBand, float minHumidity,
        float maxHumidity, float weight, float placementScale) {
        if (biome == null) {
            return;
        }
        BiomeRegistry.register(
            new BiomeDescriptor(biome, RWG.MODID).roles(BiomeRole.RIVER)
                .temperatureBands(minBand, maxBand)
                .humidity(minHumidity, maxHumidity)
                .priority(40)
                .weight(weight)
                .placementScale(placementScale)
                .worldTypes(WORLD_TYPE_ID));
    }

    private static void registerProfile(RealisticBiomeBase rb, BiomeRole role, int minBand, int maxBand,
        float minHumidity, float maxHumidity, int priority, float weight) {
        registerProfile(
            rb,
            role,
            minBand,
            maxBand,
            TEMPERATURE_MIN,
            TEMPERATURE_MAX,
            minHumidity,
            maxHumidity,
            priority,
            weight);
    }

    private static void registerProfile(RealisticBiomeBase rb, BiomeRole role, int minBand, int maxBand,
        float minTemperature, float maxTemperature, float minHumidity, float maxHumidity, int priority, float weight) {
        registerProfile(
            rb,
            role,
            minBand,
            maxBand,
            minTemperature,
            maxTemperature,
            minHumidity,
            maxHumidity,
            priority,
            weight,
            1.0F);
    }

    private static void registerProfile(RealisticBiomeBase rb, BiomeRole role, int minBand, int maxBand,
        float minTemperature, float maxTemperature, float minHumidity, float maxHumidity, int priority, float weight,
        float placementScale) {
        if (rb == null || rb.baseBiome == null) {
            return;
        }
        String profileKey = "rwg:" + rb.biomeID;
        PROFILES.put(profileKey, rb);
        BiomeRegistry.register(
            new BiomeDescriptor(rb.baseBiome, RWG.MODID).roles(role)
                .temperatureBands(minBand, maxBand)
                .temperatureRange(minTemperature, maxTemperature)
                .humidity(minHumidity, maxHumidity)
                .priority(priority)
                .weight(weight)
                .placementScale(placementScale)
                .profile(profileKey)
                .worldTypes(WORLD_TYPE_ID));
    }

    public static RealisticBiomeBase selectOcean(long seed, int blockX, int blockZ, boolean deep) {
        BiomeRole role = deep ? BiomeRole.DEEP_OCEAN : BiomeRole.OCEAN;
        PlacementContext context = new PlacementContext(
            seed,
            WORLD_TYPE_ID,
            role,
            blockX,
            blockZ,
            PlacementContext.UNKNOWN_HEIGHT);
        return resolve(BiomeSelectionEngine.select(context), role, deep);
    }

    public static RealisticBiomeBase selectLand(long seed, int blockX, int blockZ, float temperature, float humidity,
        BiomeRole role) {
        PlacementContext context = new PlacementContext(
            seed,
            WORLD_TYPE_ID,
            role,
            blockX,
            blockZ,
            temperature,
            humidity,
            PlacementContext.UNKNOWN_HEIGHT);
        return resolve(BiomeSelectionEngine.select(context), role, false);
    }

    public static RealisticBiomeBase selectIslandLand(long seed, int blockX, int blockZ, float temperature,
        float humidity, BiomeRole role, int regionX, int regionZ) {
        PlacementContext context = new PlacementContext(
            seed,
            WORLD_TYPE_ID,
            role,
            blockX,
            blockZ,
            temperature,
            humidity,
            PlacementContext.UNKNOWN_HEIGHT).setRegionCell(regionX, regionZ);
        return resolve(BiomeSelectionEngine.select(context), role, false);
    }

    public static BiomeGenBase selectRiverBiome(World world, int blockX, int blockZ, BiomeGenBase fallback) {
        if (world == null) {
            return fallback;
        }
        long seed = WorldClimate.worldSeed(world);
        WorldClimate climate = WorldClimate.forSeed(seed);
        float[] sample = new float[2];
        climate.sampleClimate(blockX, blockZ, sample);
        PlacementContext context = new PlacementContext(
            seed,
            WORLD_TYPE_ID,
            BiomeRole.RIVER,
            blockX,
            blockZ,
            sample[0],
            sample[1],
            PlacementContext.UNKNOWN_HEIGHT);
        BiomeGenBase selected = BiomeSelectionEngine.selectBiome(context);
        return selected != null ? selected : fallback;
    }

    private static RealisticBiomeBase resolve(BiomeDescriptor descriptor, BiomeRole role, boolean deep) {
        if (descriptor == null || descriptor.getBiome() == null) {
            return null;
        }
        String profileKey = descriptor.getProfileKey();
        if (profileKey != null && profileKey.startsWith("rwg:")) {
            RealisticBiomeBase profile = PROFILES.get(profileKey);
            if (profile != null) {
                return profile;
            }
        }
        BiomeGenBase biome = descriptor.getBiome();
        String wrapperKey = biome.biomeID + ":" + role.ordinal() + ":" + deep;
        RealisticBiomeBase wrapper = WRAPPERS.get(wrapperKey);
        if (wrapper == null) {
            if (role == BiomeRole.OCEAN || role == BiomeRole.DEEP_OCEAN) {
                wrapper = new RealisticBiomeOcean(biome, deep || role == BiomeRole.DEEP_OCEAN);
            } else {
                wrapper = new RealisticBiomeSupport(
                    biome,
                    RWGBiomes.baseRiverTemperate,
                    new TerrainHilly(230.0F, 55.0F, 35.0F),
                    new SurfaceGrassland(biome.topBlock, biome.fillerBlock, Blocks.stone, Blocks.cobblestone));
            }
            WRAPPERS.put(wrapperKey, wrapper);
        }
        return wrapper;
    }
}
