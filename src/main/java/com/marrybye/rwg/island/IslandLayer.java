package com.marrybye.rwg.island;

import java.util.Arrays;

import net.minecraft.world.ChunkCoordIntPair;

import gnu.trove.map.hash.TLongFloatHashMap;
import rwg.config.ConfigRWG;
import rwg.util.CellNoise;
import rwg.util.NoiseGenerator;

/**
 * Island and ocean mask for the RWG world type.
 *
 * <p>
 * The original RWG generator always produced land and only varied the terrain height. This layer makes water the
 * default and carves land out of it: low-frequency continents plus jittered circular islands. The returned value uses
 * the convention the existing RWG coast biomes already expect: 0 is deep ocean, 1 is the shoreline and 2 is inland.
 *
 * <p>
 * The Continents datapack was used as a design reference for the continent/ocean split only. Its code is not copied;
 * this implementation is original and uses the noise generators already shipped with RWG.
 */
public final class IslandLayer {

    private final NoiseGenerator perlin;
    private final CellNoise islandDistanceNoise;
    private final CellNoise islandHashNoise;
    private final CellNoise islandSizeNoise;
    private final TLongFloatHashMap cache = new TLongFloatHashMap();
    private final float continentThreshold;
    private final float continentBand;
    private final float islandBand;

    public IslandLayer(long seed, NoiseGenerator perlin) {
        this.perlin = perlin;
        this.islandDistanceNoise = new CellNoise(seed ^ 0x6A09E667F3BCC909L, (short) 0);
        this.islandDistanceNoise.setUseDistance(true);
        this.islandHashNoise = new CellNoise(seed ^ 0x6A09E667F3BCC909L, (short) 0);
        this.islandSizeNoise = new CellNoise(seed ^ 0xBB67AE8584CAA73BL, (short) 0);

        this.continentThreshold = sampleContinentThreshold();
        this.continentBand = Math.max(0.005F, ConfigRWG.coastWidth / (float) ConfigRWG.continentSize);
        // Island field is already measured in blocks (radius minus distance), so its band is a block width too.
        this.islandBand = Math.max(8.0F, ConfigRWG.coastWidth);
    }

    /**
     * Approximate the requested land coverage by sampling the same continent field that generation will use. The
     * threshold is fixed once per world so the mask is deterministic.
     */
    private float sampleContinentThreshold() {
        float[] samples = new float[4096];
        float span = ConfigRWG.continentSize * 8.0F;
        int index = 0;
        for (int i = 0; i < 64; i++) {
            for (int j = 0; j < 64; j++) {
                float x = (i - 32) * (span / 64.0F);
                float z = (j - 32) * (span / 64.0F);
                samples[index++] = continentField(x, z);
            }
        }
        Arrays.sort(samples);
        float coverage = Math.max(0.0F, Math.min(100.0F, ConfigRWG.landCoverage));
        int target = Math.max(0, Math.min(samples.length - 1, (int) ((1.0F - coverage / 100.0F) * samples.length)));
        return samples[target];
    }

    private float continentField(float x, float z) {
        float warpX = x + perlin.noise2(x / 1100.0F, z / 1100.0F) * 180.0F;
        float warpZ = z + perlin.noise2(x / 1100.0F + 37.0F, z / 1100.0F + 37.0F) * 180.0F;
        float size = Math.max(300.0F, ConfigRWG.continentSize);
        return perlin.noise2(warpX / size, warpZ / size) * 0.62F
            + perlin.noise2(warpX / (size * 0.42F), warpZ / (size * 0.42F)) * 0.28F
            + perlin.noise2(warpX / (size * 0.18F), warpZ / (size * 0.18F)) * 0.10F;
    }

    private float islandRadius(float x, float z) {
        if (ConfigRWG.islandSize <= 0.0F) {
            return 0.0F;
        }
        float shape = 0.75F + 0.5F * ((perlin.noise2(x / 96.0F, z / 96.0F) + 1.0F) * 0.5F);
        return ConfigRWG.islandSize * 0.5F * shape;
    }

    /**
     * Returns the sea/land mask for the column: 0 deep ocean, 1 shoreline, 2 inland.
     */
    public float getOceanValue(int x, int z) {
        long key = ChunkCoordIntPair.chunkXZ2Int(x, z);
        if (cache.containsKey(key)) {
            return cache.get(key);
        }

        float continent = (continentField(x, z) - continentThreshold) / continentBand;
        float island = -1.0F;
        if (ConfigRWG.islandSize > 0.0F && ConfigRWG.islandDistance > 0) {
            double cellX = x / (double) ConfigRWG.islandDistance;
            double cellZ = z / (double) ConfigRWG.islandDistance;
            float hash = (islandHashNoise.noise(cellX, cellZ, 1.0D) + 1.0F) * 0.5F;
            if (hash <= ConfigRWG.islandDensity / 100.0F) {
                float distance = islandDistanceNoise.noise(cellX, cellZ, 1.0D) * ConfigRWG.islandDistance;
                float sizeHash = (islandSizeNoise.noise(cellX, cellZ, 1.0D) + 1.0F) * 0.5F;
                float variation = ConfigRWG.islandSizeVariation / 100.0F;
                float sizeScale = 1.0F + (sizeHash * 2.0F - 1.0F) * variation * 0.7F;
                float radius = islandRadius(x, z) * Math.max(0.2F, sizeScale);
                island = (radius - distance) / islandBand;
            }
        }

        float signedLand = Math.max(continent, island);
        float ocean = 1.0F + signedLand;
        ocean = ocean < 0.0F ? 0.0F : ocean > 2.0F ? 2.0F : ocean;

        if (cache.size() > 16384) {
            cache.clear();
        }
        cache.put(key, ocean);
        return ocean;
    }

    public static float seaFloor(NoiseGenerator perlin, int x, int z, float ocean) {
        float depth = Math.max(1.0F, ConfigRWG.oceanDepth) * (1.0F - Math.min(1.0F, ocean));
        float floor = ConfigRWG.seaLevel - 4.0F - depth;
        floor += perlin.noise2(x / 70.0F, z / 70.0F) * 3.5F;
        floor += perlin.noise2(x / 22.0F, z / 22.0F) * 1.4F;
        return Math.max(5.0F, floor);
    }
}
