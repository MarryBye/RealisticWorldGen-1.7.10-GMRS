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
 */
public final class RwgWccCompat {

    public static final String WORLD_TYPE_ID = "rwg";

    private static final Map<String, RealisticBiomeBase> PROFILES = new HashMap<String, RealisticBiomeBase>();
    private static final Map<String, BiomeDescriptor> PROFILE_DESCRIPTORS = new HashMap<String, BiomeDescriptor>();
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

        registerProfile(RealisticBiomeBase.oceanIce, BiomeRole.OCEAN, 0, 0, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanCold, BiomeRole.OCEAN, 1, 1, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanTemperate, BiomeRole.OCEAN, 2, 2, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanWet, BiomeRole.OCEAN, 3, 3, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanHot, BiomeRole.OCEAN, 4, 4, 50, 1.0F);

        registerProfile(RealisticBiomeBase.oceanDeepIce, BiomeRole.DEEP_OCEAN, 0, 0, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanDeepCold, BiomeRole.DEEP_OCEAN, 1, 1, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanDeepTemperate, BiomeRole.DEEP_OCEAN, 2, 2, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanDeepWet, BiomeRole.DEEP_OCEAN, 3, 3, 50, 1.0F);
        registerProfile(RealisticBiomeBase.oceanHot, BiomeRole.DEEP_OCEAN, 4, 4, 50, 1.0F);

        registerProfile(RealisticBiomeBase.coastIce, BiomeRole.COAST, 0, 0, 0, 1.0F);
        registerProfile(RealisticBiomeBase.coastColdCliff, BiomeRole.COAST, 1, 1, 0, 0.55F);
        registerProfile(RealisticBiomeBase.coastColdSlope, BiomeRole.COAST, 1, 1, 0, 0.45F);
        registerProfile(RealisticBiomeBase.coastDunes, BiomeRole.COAST, 2, 4, 0, 1.0F);
        registerProfile(RealisticBiomeBase.coastMangrove, BiomeRole.COAST, 3, 3, 0, 0.8F);
        registerProfile(RealisticBiomeBase.coastOasis, BiomeRole.COAST, 4, 4, 0, 0.8F);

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
        registerPool(snow, 0, 0);
        registerPool(coldSnowy, 1, 1);
        registerPool(cold, 1, 1);
        registerPool(temperate, 2, 2);
        registerPool(warmDry, 3, 3);
        registerPool(wet, 3, 3);
        registerPool(hot, 4, 4);
        registerPool(hotHumid, 4, 4);
        registerSmallPool(small);
    }

    private static void registerPool(List<RealisticBiomeBase> pool, int minBand, int maxBand) {
        if (pool == null) {
            return;
        }
        for (RealisticBiomeBase rb : pool) {
            if (rb != null && !(rb instanceof RealisticBiomeOcean)) {
                registerProfile(rb, BiomeRole.LAND, minBand, maxBand, 0, 1.0F);
            }
        }
    }

    private static void registerSmallPool(List<RealisticBiomeBase> pool) {
        if (pool == null) {
            return;
        }
        for (RealisticBiomeBase rb : pool) {
            if (rb != null && rb.baseBiome != null) {
                registerProfile(rb, BiomeRole.LAND, 0, 4, 0, 0.08F);
            }
        }
    }

    private static void registerRiver(BiomeGenBase biome, int minBand, int maxBand, float weight) {
        if (biome == null) {
            return;
        }
        BiomeRegistry.register(
            new BiomeDescriptor(biome, RWG.MODID).roles(BiomeRole.RIVER)
                .temperatureBands(minBand, maxBand)
                .priority(40)
                .weight(weight)
                .worldTypes(WORLD_TYPE_ID));
    }

    private static void registerProfile(RealisticBiomeBase rb, BiomeRole role, int minBand, int maxBand, int priority,
        float weight) {
        if (rb == null || rb.baseBiome == null) {
            return;
        }
        String profileKey = "rwg:" + rb.biomeID;
        PROFILES.put(profileKey, rb);
        String descriptorKey = role.ordinal() + ":" + profileKey;
        BiomeDescriptor existing = PROFILE_DESCRIPTORS.get(descriptorKey);
        if (existing != null) {
            existing.temperatureBands(
                Math.min(existing.getMinTemperatureBand(), minBand),
                Math.max(existing.getMaxTemperatureBand(), maxBand));
            BiomeRegistry.register(existing);
            return;
        }
        BiomeDescriptor descriptor = new BiomeDescriptor(rb.baseBiome, RWG.MODID).roles(role)
            .temperatureBands(minBand, maxBand)
            .priority(priority)
            .weight(weight)
            .profile(profileKey)
            .worldTypes(WORLD_TYPE_ID);
        PROFILE_DESCRIPTORS.put(descriptorKey, descriptor);
        BiomeRegistry.register(descriptor);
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
        BiomeRole role, int regionX, int regionZ) {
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
