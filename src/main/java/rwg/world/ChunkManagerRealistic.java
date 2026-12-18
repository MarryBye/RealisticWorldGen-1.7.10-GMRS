package rwg.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraftforge.common.BiomeDictionary;

import com.marrybye.rwg.compat.RwgWccCompat;
import com.marrybye.rwg.island.IslandLayer;
import com.marrybye.worldclimatecontroller.api.BiomeRole;
import com.marrybye.worldclimatecontroller.api.WorldClimate;

import rwg.api.RWGBiomes;
import rwg.biomes.realistic.RealisticBiomeBase;
import rwg.biomes.realistic.ocean.RealisticBiomeOcean;
import rwg.config.ConfigRWG;
import rwg.support.Support;
import rwg.support.Support.BiomeCategory;
import rwg.util.CellNoise;
import rwg.util.NoiseGenerator;
import rwg.util.NoiseSelector;

public class ChunkManagerRealistic extends WorldChunkManager {

    public static final float DEEP_OCEAN_MAX = IslandLayer.DEEP_OCEAN_MAX;
    public static final float SHALLOW_OCEAN_MAX = IslandLayer.SHALLOW_OCEAN_MAX;
    public static final float COAST_MAX = 1.38f;
    /** Mask value where the beach reaches its full height; below it the coast slopes into the sea. */
    public static final float COAST_CREST = 1.0f;

    /** Cell size of continent biome regions; deliberately large so continents get broad coherent biomes. */
    private static final double CONTINENT_BIOME_SCALE = 950.0D;
    private static final long ISLAND_BIOME_SALT = 0x243F6A8885A308D3L;

    private List<BiomeGenBase> biomesToSpawnIn;

    private NoiseGenerator perlin;
    private CellNoise cell;
    private IslandLayer islandLayer;
    private WorldClimate climate;
    private long seed;

    private CellNoise biomecell;

    private ArrayList<RealisticBiomeBase> biomes_snow;
    private ArrayList<RealisticBiomeBase> biomes_cold_snowy;
    private ArrayList<RealisticBiomeBase> biomes_cold;
    private ArrayList<RealisticBiomeBase> biomes_temperate;
    private ArrayList<RealisticBiomeBase> biomes_warm_dry;
    private ArrayList<RealisticBiomeBase> biomes_hot;
    private ArrayList<RealisticBiomeBase> biomes_hot_humid;
    private ArrayList<RealisticBiomeBase> biomes_wet;
    private ArrayList<RealisticBiomeBase> biomes_small;
    private int biomes_snowLength;
    private int biomes_coldSnowyLength;
    private int biomes_coldLength;
    private int biomes_temperateLength;
    private int biomes_warmDryLength;
    private int biomes_hotLength;
    private int biomes_hotHumidLength;
    private int biomes_wetLength;
    private int biomes_smallLength;

    private boolean smallEnabled;

    private final ThreadLocal<BiomeCache> biomeDataCache = new ThreadLocal<BiomeCache>() {

        @Override
        protected BiomeCache initialValue() {
            return new BiomeCache();
        }
    };

    private static final class BiomeCache {

        private static final int SIZE = 8192;
        private static final int MASK = SIZE - 1;
        final long[] keys = new long[SIZE];
        final RealisticBiomeBase[] values = new RealisticBiomeBase[SIZE];

        BiomeCache() {
            Arrays.fill(keys, Long.MIN_VALUE);
        }
    }

    private final ThreadLocal<float[]> climateScratch = new ThreadLocal<float[]>() {

        @Override
        protected float[] initialValue() {
            return new float[2];
        }
    };

    private final ThreadLocal<float[]> islandScratch = new ThreadLocal<float[]>() {

        @Override
        protected float[] initialValue() {
            return new float[7];
        }
    };

    private final ThreadLocal<float[]> smallScratch = new ThreadLocal<float[]>() {

        @Override
        protected float[] initialValue() {
            return new float[7];
        }
    };

    protected ChunkManagerRealistic() {
        this.biomesToSpawnIn = new ArrayList<BiomeGenBase>();
        if (RWGBiomes.baseTemperateForest != null) this.biomesToSpawnIn.add(RWGBiomes.baseTemperateForest);
        if (RWGBiomes.baseColdForest != null) this.biomesToSpawnIn.add(RWGBiomes.baseColdForest);
        if (RWGBiomes.baseColdPlains != null) this.biomesToSpawnIn.add(RWGBiomes.baseColdPlains);
        if (RWGBiomes.baseHotPlains != null) this.biomesToSpawnIn.add(RWGBiomes.baseHotPlains);
        if (RWGBiomes.baseHotForest != null) this.biomesToSpawnIn.add(RWGBiomes.baseHotForest);
        if (RWGBiomes.baseJungle != null) this.biomesToSpawnIn.add(RWGBiomes.baseJungle);
        this.biomesToSpawnIn.add(BiomeGenBase.beach);
    }

    public ChunkManagerRealistic(World par1World) {
        this(
            par1World.getSeed(),
            RwgWorldSavedData.getBiomeListVersion(par1World) == RwgWorldSavedData.BIOME_LIST_LEGACY);
    }

    /**
     * World-less constructor used both by {@link #ChunkManagerRealistic(World)} and the client-side world preview tool.
     */
    public ChunkManagerRealistic(long seed, boolean legacy) {
        this();

        this.seed = seed;
        perlin = NoiseSelector.createNoiseGenerator(seed);
        cell = new CellNoise(seed, (short) 0);
        cell.setUseDistance(true);
        biomecell = new CellNoise(seed, (short) 0);
        islandLayer = new IslandLayer(seed, perlin);
        climate = WorldClimate.forSeed(seed);
        RwgWccCompat.registerStaticDescriptors();

        biomes_snow = new ArrayList<RealisticBiomeBase>();
        biomes_cold_snowy = new ArrayList<RealisticBiomeBase>();
        biomes_cold = new ArrayList<RealisticBiomeBase>();
        biomes_temperate = new ArrayList<RealisticBiomeBase>();
        biomes_warm_dry = new ArrayList<RealisticBiomeBase>();
        biomes_hot = new ArrayList<RealisticBiomeBase>();
        biomes_hot_humid = new ArrayList<RealisticBiomeBase>();
        biomes_wet = new ArrayList<RealisticBiomeBase>();
        biomes_small = new ArrayList<RealisticBiomeBase>();

        // Band 0 (Frozen / Snowy, temp < -0.45): always snowy and icy.
        biomes_snow.add(RealisticBiomeBase.polar);
        biomes_snow.add(RealisticBiomeBase.snowHills);
        biomes_snow.add(RealisticBiomeBase.snowRivers);
        biomes_snow.add(RealisticBiomeBase.snowLakes);
        biomes_snow.add(RealisticBiomeBase.redwoodSnow);

        // Cold-to-snowy border inside the colder half of Band 1 (-0.45 <= temp < -0.32), matching 26.4 Snowy Taiga /
        // Grove / Snowy Slopes bordering Frozen zones so winter belts are discoverable and transition smoothly.
        biomes_cold_snowy.add(RealisticBiomeBase.snowHills);
        biomes_cold_snowy.add(RealisticBiomeBase.redwoodSnow);
        biomes_cold_snowy.add(RealisticBiomeBase.snowLakes);
        biomes_cold_snowy.add(RealisticBiomeBase.taigaHills);

        // Band 1 (Cold / Boreal, -0.45 <= temp < -0.15): cool taiga, tundra, redwoods (+ Neorism Vampire Forest).
        biomes_cold.add(RealisticBiomeBase.tundraHills);
        biomes_cold.add(RealisticBiomeBase.tundraPlains);
        biomes_cold.add(RealisticBiomeBase.taigaHills);
        biomes_cold.add(RealisticBiomeBase.taigaPlains);
        biomes_cold.add(RealisticBiomeBase.redwood);
        biomes_cold.add(RealisticBiomeBase.darkRedwood);
        biomes_cold.add(RealisticBiomeBase.darkRedwoodPlains);

        // Band 2 (Temperate, -0.15 <= temp < 0.20): lush forests, hills, and mild woodlands.
        biomes_temperate.add(RealisticBiomeBase.woodhills);
        biomes_temperate.add(RealisticBiomeBase.woodmountains);
        biomes_temperate.add(RealisticBiomeBase.woodhills);
        biomes_temperate.add(RealisticBiomeBase.woodmountains);
        biomes_temperate.add(RealisticBiomeBase.darkRedwoodPlains);
        biomes_temperate.add(RealisticBiomeBase.taigaPlains);

        // Band 3 dry (Warm / Subtropical, 0.20 <= temp < 0.55, humidity < 0.10): savannas and warm forests.
        biomes_warm_dry.add(RealisticBiomeBase.duneValleyForest);
        biomes_warm_dry.add(RealisticBiomeBase.savanna);
        biomes_warm_dry.add(RealisticBiomeBase.savannaForest);
        biomes_warm_dry.add(RealisticBiomeBase.savannaDunes);
        biomes_warm_dry.add(RealisticBiomeBase.stoneMountains);
        biomes_warm_dry.add(RealisticBiomeBase.hotForest);
        biomes_warm_dry.add(RealisticBiomeBase.hotRedwood);
        biomes_warm_dry.add(RealisticBiomeBase.canyonForest);

        // Band 3 wet (Warm / Humid, 0.20 <= temp < 0.55, humidity >= 0.10): revived RWG jungles + mod WET biomes.
        biomes_wet.add(RealisticBiomeBase.rainForestHigh);
        biomes_wet.add(RealisticBiomeBase.jungleHills);
        biomes_wet.add(RealisticBiomeBase.jungleCanyon);
        biomes_wet.add(RealisticBiomeBase.redwoodJungle);

        // Band 4 dry (Hot / Arid, temp >= 0.55): deserts, dunes, mesas, canyons.
        biomes_hot.add(RealisticBiomeBase.desert);
        biomes_hot.add(RealisticBiomeBase.desertMountains);
        biomes_hot.add(RealisticBiomeBase.duneValley);
        biomes_hot.add(RealisticBiomeBase.redDesertMountains);
        biomes_hot.add(RealisticBiomeBase.canyon);
        biomes_hot.add(RealisticBiomeBase.mesa);
        biomes_hot.add(RealisticBiomeBase.mesaPlains);
        biomes_hot.add(RealisticBiomeBase.stoneMountainsCactus);

        // Band 4 humid (Hot + high humidity >= 0.30): oases and lush desert valleys.
        biomes_hot_humid.add(RealisticBiomeBase.oasis);
        biomes_hot_humid.add(RealisticBiomeBase.redDesertOasis);
        biomes_hot_humid.add(RealisticBiomeBase.savannaForest);

        ArrayList<RealisticBiomeBase> supportSnow = Support.getBiomes(BiomeCategory.SNOW, legacy);
        biomes_snow.addAll(supportSnow);
        biomes_cold_snowy.addAll(supportSnow);
        ArrayList<RealisticBiomeBase> supportCold = Support.getBiomes(BiomeCategory.COLD, legacy);
        biomes_cold.addAll(supportCold);
        ArrayList<RealisticBiomeBase> supportHot = Support.getBiomes(BiomeCategory.HOT, legacy);
        biomes_hot.addAll(supportHot);
        biomes_wet.addAll(Support.getBiomes(BiomeCategory.WET, legacy));
        biomes_small.addAll(Support.getBiomes(BiomeCategory.SMALL, legacy));

        biomes_snowLength = biomes_snow.size();
        biomes_coldSnowyLength = biomes_cold_snowy.size();
        biomes_coldLength = biomes_cold.size();
        biomes_temperateLength = biomes_temperate.size();
        biomes_warmDryLength = biomes_warm_dry.size();
        biomes_hotLength = biomes_hot.size();
        biomes_hotHumidLength = biomes_hot_humid.size();
        biomes_wetLength = biomes_wet.size();
        biomes_smallLength = biomes_small.size();

        smallEnabled = biomes_smallLength > (legacy ? 1 : 0);

        RwgWccCompat.registerLandProfiles(
            biomes_snow,
            biomes_cold_snowy,
            biomes_cold,
            biomes_temperate,
            biomes_warm_dry,
            biomes_wet,
            biomes_hot,
            biomes_hot_humid,
            biomes_small);
    }

    public WorldClimate getClimate() {
        return climate;
    }

    public IslandLayer getIslandLayer() {
        return islandLayer;
    }

    public int[] getBiomesGens(int par1, int par2, int par3, int par4) {
        int[] d = new int[par3 * par4];

        for (int i = 0; i < par3; i++) {
            for (int j = 0; j < par4; j++) {
                d[j * par3 + i] = getBiomeGenAt(par1 + i, par2 + j).biomeID;
            }
        }
        return d;
    }

    public RealisticBiomeBase[] getBiomesGensData(int par1, int par2, int par3, int par4) {
        RealisticBiomeBase[] data = new RealisticBiomeBase[par3 * par4];

        for (int i = 0; i < par3; i++) {
            for (int j = 0; j < par4; j++) {
                data[j * par3 + i] = getBiomeDataAt(par1 + i, par2 + j);
            }
        }
        return data;
    }

    public float getOceanValue(int x, int y) {
        if (ConfigRWG.enableIslandWorld) {
            return islandLayer.getOceanValue(x, y);
        }
        return getLegacyOceanValue(x, y);
    }

    public float getLegacyOceanValue(int x, int y) {
        float base = 0f;
        float sample1 = perlin.noise2(x / 1200f, y / 1200f) + base;
        float sample2 = 0f, sa = 0f, highest = 0f;

        if (sample1 == 0f) {
            highest = 1f;
        }

        if (diff(sample1, sample2 = perlin.noise2((x - 100f) / 1200f, y / 1200f) + base, base)) {
            sa = sample1 * (1 / Math.abs(sample1 - sample2));
            highest = 1f - Math.abs(sa) > highest ? 1f - Math.abs(sa) : highest;
        } else if (diff(sample1, sample2 = perlin.noise2((x + 100f) / 1200f, y / 1200f) + base, base)) {
            sa = sample1 * (1 / Math.abs(sample1 - sample2));
            highest = 1f - Math.abs(sa) > highest ? 1f - Math.abs(sa) : highest;
        }

        if (diff(sample1, sample2 = perlin.noise2(x / 1200f, (y + 100f) / 1200f) + base, base)) {
            sa = sample1 * (1 / Math.abs(sample1 - sample2));
            highest = 1f - Math.abs(sa) > highest ? 1f - Math.abs(sa) : highest;
        } else if (diff(sample1, sample2 = perlin.noise2(x / 1200f, (y - 100f) / 1200f) + base, base)) {
            sa = sample1 * (1 / Math.abs(sample1 - sample2));
            highest = 1f - Math.abs(sa) > highest ? 1f - Math.abs(sa) : highest;
        }

        if (sample1 > 0f) {
            highest = 2f - highest;
        }

        return highest;
    }

    public boolean diff(float sample1, float sample2, float base) {
        return (sample1 < base && sample2 > base) || (sample1 > base && sample2 < base);
    }

    public BiomeGenBase getBiomeGenAt(int par1, int par2) {
        return getBiomeDataAt(par1, par2, getOceanValue(par1, par2)).baseBiome;
    }

    public RealisticBiomeBase getBiomeDataAt(int par1, int par2) {
        return getBiomeDataAt(par1, par2, getOceanValue(par1, par2));
    }

    public RealisticBiomeBase getBiomeDataAt(int par1, int par2, float ocean) {
        BiomeCache cache = biomeDataCache.get();
        long coords = (((long) par1) << 32) | (par2 & 0xFFFFFFFFL);
        int slot = ((par1 * 73856093) ^ (par2 * 19349663)) & BiomeCache.MASK;
        if (cache.keys[slot] == coords) {
            return cache.values[slot];
        }

        float[] scratch = climateScratch.get();
        RealisticBiomeBase output = null;

        if (ConfigRWG.enableIslandWorld) {
            if (ocean < SHALLOW_OCEAN_MAX) {
                output = RwgWccCompat.selectOcean(seed, par1, par2, ocean < DEEP_OCEAN_MAX);
            } else {
                float[] small = smallScratch.get();
                if (islandLayer.sampleSmallIsland(par1, par2, small)) {
                    int centerX = Math.round(small[0]);
                    int centerZ = Math.round(small[1]);
                    climate.sampleClimate(centerX, centerZ, scratch);
                    int cellX = Math.round(small[5]);
                    int cellZ = Math.round(small[6]);
                    int budget = islandLayer.getSmallIslandBiomeCount();
                    int siteIndex = Math.round(small[3]);
                    BiomeRole role;
                    int regionX;
                    int regionZ;
                    if (budget <= 1) {
                        role = BiomeRole.LAND;
                        regionX = cellX * 16;
                        regionZ = cellZ * 16;
                    } else if (ocean <= COAST_MAX) {
                        role = BiomeRole.COAST;
                        regionX = cellX * 16;
                        regionZ = cellZ * 16;
                    } else {
                        role = BiomeRole.LAND;
                        regionX = cellX * 16 + siteIndex;
                        regionZ = cellZ * 16 + siteIndex;
                    }
                    output = RwgWccCompat.selectLand(seed, par1, par2, scratch[0], scratch[1], role, regionX, regionZ);
                } else {
                    float[] island = islandScratch.get();
                    if (islandLayer.sampleIsland(par1, par2, island)) {
                        int centerX = Math.round(island[0]);
                        int centerZ = Math.round(island[1]);
                        climate.sampleClimate(centerX, centerZ, scratch);
                        int cellX = Math.round(island[5]);
                        int cellZ = Math.round(island[6]);
                        int budget = islandLayer.getIslandBiomeCount();
                        int siteIndex = Math.round(island[3]);
                        BiomeRole role;
                        int regionX;
                        int regionZ;
                        if (budget <= 1) {
                            role = BiomeRole.LAND;
                            regionX = cellX * 16;
                            regionZ = cellZ * 16;
                        } else if (ocean <= COAST_MAX) {
                            role = BiomeRole.COAST;
                            regionX = cellX * 16;
                            regionZ = cellZ * 16;
                        } else {
                            role = BiomeRole.LAND;
                            regionX = cellX * 16 + siteIndex;
                            regionZ = cellZ * 16 + siteIndex;
                        }
                        output = RwgWccCompat
                            .selectLand(seed, par1, par2, scratch[0], scratch[1], role, regionX, regionZ);
                    } else if (ocean <= COAST_MAX) {
                        climate.sampleClimate(par1, par2, scratch);
                        output = RwgWccCompat.selectLand(
                            seed,
                            par1,
                            par2,
                            scratch[0],
                            scratch[1],
                            BiomeRole.COAST,
                            par1 >> 5,
                            par2 >> 5);
                    }
                }
            }
        }

        if (output == null) {
            climate.sampleClimate(par1, par2, scratch);
            output = RwgWccCompat
                .selectLand(seed, par1, par2, scratch[0], scratch[1], BiomeRole.LAND, par1 >> 5, par2 >> 5);
        }
        if (output == null) {
            output = RealisticBiomeBase.woodhills;
        }

        cache.keys[slot] = coords;
        cache.values[slot] = output;
        return output;
    }

    public float getNoiseAt(int x, int y) {
        float ocean = getOceanValue(x, y);
        float riverStrength = getRiverStrength(x, y);
        float river = riverStrength + 1f;
        RealisticBiomeBase biome = getBiomeDataAt(x, y, ocean);
        float h = biome.rNoise(perlin, cell, x, y, ocean, 1f, river);
        if (!ConfigRWG.enableIslandWorld || ocean > SHALLOW_OCEAN_MAX) {
            h = calculateRiver(x, y, riverStrength, h);
        }
        if (isSmallIslandColumn(x, y, ocean)) {
            h = getSmallIslandHeight(x, y, ocean);
        }
        return applyCoastProfile(x, y, h, ocean);
    }

    /** True when this column is part of a tiny open-ocean island. */
    public boolean isSmallIslandColumn(int x, int z, float ocean) {
        return ConfigRWG.enableIslandWorld && ocean >= SHALLOW_OCEAN_MAX && islandLayer.isSmallIslandColumn(x, z);
    }

    /**
     * Gentle low islet height profile for tiny open-ocean islands. Their mask value determines the rise above sea
     * level, keeping the islets small and visible regardless of the chosen biome's full-size mountain noise.
     */
    public float getSmallIslandHeight(int x, int z, float ocean) {
        float signed = ocean - 1.0F;
        if (signed < -(1.0F - SHALLOW_OCEAN_MAX)) {
            signed = -(1.0F - SHALLOW_OCEAN_MAX);
        }
        if (signed > 1.0F) {
            signed = 1.0F;
        }
        float relief = perlin.noise2(x / 17.0F, z / 17.0F) * 1.4F + perlin.noise2(x / 7.0F, z / 7.0F) * 0.5F;
        if (relief > 1.8F) {
            relief = 1.8F;
        } else if (relief < -1.8F) {
            relief = -1.8F;
        }
        float mask = Math.max(0.25F, Math.min(1.0F, signed + 0.5F));
        return ConfigRWG.seaLevel + 3.0F + signed * 7.0F + relief * mask;
    }

    public float getNoiseWithRiverOceanAt(int x, int y, float river, float ocean) {
        return applyCoastProfile(x, y, getBiomeDataAt(x, y, ocean).rNoise(perlin, cell, x, y, ocean, 1f, river), ocean);
    }

    /**
     * Produces a single continuous coastal slope from the shallow shelf into the island/continent interior.
     *
     * <p>
     * RWG blends biome heights across a ~32-block parabolic kernel, so coast and inland biomes bleed positive elevation
     * offshore into {@code ocean <= SHALLOW_OCEAN_MAX}. Leaving {@code ocean <= SHALLOW_OCEAN_MAX} unclamped while
     * pulling {@code ocean > SHALLOW_OCEAN_MAX} down to a shelf created a thin offshore sandbar ring and an inner
     * underwater moat around every island. Anchoring {@code ocean <= SHALLOW_OCEAN_MAX} to {@link IslandLayer#seaFloor}
     * and smoothly interpolating from that exact boundary floor up to the full biome height at {@link #COAST_CREST}
     * keeps the entire seabed-to-beach transition monotonic and seam-free.
     */
    public float applyCoastProfile(int x, int z, float height, float ocean) {
        if (!ConfigRWG.enableIslandWorld || ocean >= COAST_CREST) {
            return height;
        }
        if (ocean <= SHALLOW_OCEAN_MAX) {
            return IslandLayer.seaFloor(perlin, x, z, ocean);
        }
        float shore = (ocean - SHALLOW_OCEAN_MAX) / (COAST_CREST - SHALLOW_OCEAN_MAX);
        if (shore >= 1.0f) {
            return height;
        }
        float smooth = shore * shore * (3.0f - 2.0f * shore);
        float shelf = IslandLayer.seaFloor(perlin, x, z, SHALLOW_OCEAN_MAX);
        return shelf + (height - shelf) * smooth;
    }

    /**
     * Precomputes the per-column river carving factor once per {@code (x, y)} column so height blending across multiple
     * biomes does not re-evaluate {@code CellNoise.border} for every biome weight.
     */
    public void computeRiverColumn(int x, int y, float st, float[] out) {
        if (st < 0f) {
            float pX = x + (perlin.noise1(y / 240f) * 220f);
            float pY = y + (perlin.noise1(x / 240f) * 220f);
            float r = cell.border(pX / 1250D, pY / 1250D, 50D / 1300D, 1f);
            float riverFloor = ConfigRWG.seaLevel - 4f;
            float bed = riverFloor + perlin.noise2(x / 12f, y / 12f) * 2f + perlin.noise2(x / 8f, y / 8f) * 1.5f;
            out[0] = r;
            out[1] = bed;
        } else {
            out[0] = 0f;
            out[1] = 0f;
        }
    }

    public float applyRiverColumn(float r, float bed, float biomeHeight) {
        float riverFloor = ConfigRWG.seaLevel - 4f;
        if (r < 0f && biomeHeight > riverFloor) {
            return (biomeHeight * (r + 1f)) + (bed * (-r));
        }
        return biomeHeight;
    }

    public float calculateRiver(int x, int y, float st, float biomeHeight) {
        float riverFloor = ConfigRWG.seaLevel - 4f;
        if (st < 0f && biomeHeight > riverFloor) {
            float pX = x + (perlin.noise1(y / 240f) * 220f);
            float pY = y + (perlin.noise1(x / 240f) * 220f);
            float r = cell.border(pX / 1250D, pY / 1250D, 50D / 1300D, 1f);
            return (biomeHeight * (r + 1f))
                + ((riverFloor + perlin.noise2(x / 12f, y / 12f) * 2f + perlin.noise2(x / 8f, y / 8f) * 1.5f) * (-r));
        } else {
            return biomeHeight;
        }
    }

    public float getRiverStrength(int x, int y) {
        return cell.border(
            (x + (perlin.noise1(y / 240f) * 220f)) / 1250D,
            (y + (perlin.noise1(x / 240f) * 220f)) / 1250D,
            50D / 300D,
            1f);
    }

    public boolean isBorderlessAt(int x, int y) {
        float[] localBorder = new float[256];
        for (int bx = -2; bx <= 2; bx++) {
            for (int by = -2; by <= 2; by++) {
                localBorder[getBiomeDataAt(x + bx * 16, y + by * 16).biomeID] += 0.04f;
            }
        }
        for (int bx = 0; bx < 256; bx++) {
            if (localBorder[bx] > 0.98f) {
                return true;
            }
        }
        return false;
    }

    public List getBiomesToSpawnIn() {
        return this.biomesToSpawnIn;
    }

    public float[] getRainfall(float[] par1ArrayOfFloat, int par2, int par3, int par4, int par5) {
        if (par1ArrayOfFloat == null || par1ArrayOfFloat.length < par4 * par5) {
            par1ArrayOfFloat = new float[par4 * par5];
        }

        for (int j = 0; j < par5; j++) {
            for (int i = 0; i < par4; i++) {
                float var8 = (float) getBiomeGenAt(par2 + i, par3 + j).getIntRainfall() / 65536.0F;
                if (var8 > 1.0F) {
                    var8 = 1.0F;
                }
                par1ArrayOfFloat[j * par4 + i] = var8;
            }
        }

        return par1ArrayOfFloat;
    }

    @Override
    public float getTemperatureAtHeight(float par1, int par2) {
        // Delegate to super so client weather/temperature hooks (such as Snowfall absolute winter) run cleanly.
        return super.getTemperatureAtHeight(par1, par2);
    }

    public BiomeGenBase[] getBiomesForGeneration(BiomeGenBase[] par1ArrayOfBiomeGenBase, int par2, int par3, int par4,
        int par5) {
        if (par1ArrayOfBiomeGenBase == null || par1ArrayOfBiomeGenBase.length < par4 * par5) {
            par1ArrayOfBiomeGenBase = new BiomeGenBase[par4 * par5];
        }

        for (int j = 0; j < par5; j++) {
            for (int i = 0; i < par4; i++) {
                par1ArrayOfBiomeGenBase[j * par4 + i] = getBiomeGenAt(par2 + i, par3 + j);
            }
        }

        return par1ArrayOfBiomeGenBase;
    }

    public BiomeGenBase[] loadBlockGeneratorData(BiomeGenBase[] par1ArrayOfBiomeGenBase, int par2, int par3, int par4,
        int par5) {
        return this.getBiomeGenAt(par1ArrayOfBiomeGenBase, par2, par3, par4, par5, true);
    }

    public BiomeGenBase[] getBiomeGenAt(BiomeGenBase[] par1ArrayOfBiomeGenBase, int par2, int par3, int par4, int par5,
        boolean par6) {
        return getBiomesForGeneration(par1ArrayOfBiomeGenBase, par2, par3, par4, par5);
    }

    private static boolean wantsOcean(List allowed) {
        if (allowed == null || allowed.isEmpty()) return false;
        for (Object obj : allowed) {
            if (obj instanceof BiomeGenBase) {
                BiomeGenBase b = (BiomeGenBase) obj;
                if (b == BiomeGenBase.ocean || b == BiomeGenBase.deepOcean
                    || b == BiomeGenBase.frozenOcean
                    || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.OCEAN)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isOceanBiome(RealisticBiomeBase rb) {
        if (rb instanceof RealisticBiomeOcean) return true;
        BiomeGenBase b = rb.baseBiome;
        return b == BiomeGenBase.ocean || b == BiomeGenBase.deepOcean
            || b == BiomeGenBase.frozenOcean
            || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.OCEAN);
    }

    public boolean areBiomesViable(int x, int y, int radius, List par4List) {
        // Ocean-structure check (e.g. Et Futurum Ocean Monuments): allow deep/open ocean within radius.
        if (wantsOcean(par4List)) {
            int step = Math.max(8, radius / 2);
            for (int dx = -radius; dx <= radius; dx += step) {
                for (int dz = -radius; dz <= radius; dz += step) {
                    if (!isOceanBiome(getBiomeDataAt(x + dx, y + dz))) {
                        return false;
                    }
                }
            }
            return true;
        }

        // Land-structure check (villages, scattered features, strongholds): verify dry land and reasonable flatness.
        RealisticBiomeBase centerBiome = getBiomeDataAt(x, y);
        if (isOceanBiome(centerBiome)) {
            return false;
        }
        float centerNoise = getNoiseAt(x, y);
        if (centerNoise < ConfigRWG.seaLevel - 1) {
            return false;
        }

        float lowestNoise = centerNoise;
        float highestNoise = centerNoise;
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                if (i != 0 || j != 0) {
                    float n = getNoiseAt(x + i * 16, y + j * 16);
                    if (n < lowestNoise) {
                        lowestNoise = n;
                    }
                    if (n > highestNoise) {
                        highestNoise = n;
                    }
                }
            }
        }

        return (highestNoise - lowestNoise) < 22f;
    }

    /**
     * Searches within {@code radius} around {@code (centerX, centerZ)} for a matching land/biome position so new world
     * spawns and Strongholds land on continents or islands instead of defaulting into open ocean.
     */
    public ChunkPosition findBiomePosition(int centerX, int centerZ, int radius, List allowedBiomes, Random rand) {
        int step = Math.max(16, radius / 12);
        ChunkPosition bestExact = null;
        ChunkPosition bestLand = null;
        int exactMatches = 0;
        int landMatches = 0;

        for (int dz = -radius; dz <= radius; dz += step) {
            for (int dx = -radius; dx <= radius; dx += step) {
                int wx = centerX + dx;
                int wz = centerZ + dz;
                float ocean = getOceanValue(wx, wz);
                if (ConfigRWG.enableIslandWorld && ocean < COAST_MAX) {
                    continue;
                }
                RealisticBiomeBase rb = getBiomeDataAt(wx, wz, ocean);
                if (isOceanBiome(rb)) {
                    continue;
                }
                BiomeGenBase b = rb.baseBiome;
                if (allowedBiomes != null && !allowedBiomes.isEmpty() && allowedBiomes.contains(b)) {
                    exactMatches++;
                    if (bestExact == null || rand.nextInt(exactMatches) == 0) {
                        bestExact = new ChunkPosition(wx, 0, wz);
                    }
                } else {
                    landMatches++;
                    if (bestLand == null || rand.nextInt(landMatches) == 0) {
                        bestLand = new ChunkPosition(wx, 0, wz);
                    }
                }
            }
        }
        if (bestExact != null) return bestExact;
        if (bestLand != null) return bestLand;

        // If the initial spawn radius is all ocean in an island world, expand outward to guarantee a dry-land spawn.
        if (ConfigRWG.enableIslandWorld) {
            for (int r = radius + 64; r <= Math.max(2048, radius * 4); r += 64) {
                for (int angleStep = 0; angleStep < 16; angleStep++) {
                    double angle = (angleStep * Math.PI * 2.0D) / 16.0D;
                    int wx = centerX + (int) Math.round(Math.cos(angle) * r);
                    int wz = centerZ + (int) Math.round(Math.sin(angle) * r);
                    float ocean = getOceanValue(wx, wz);
                    if (ocean >= COAST_MAX && !isOceanBiome(getBiomeDataAt(wx, wz, ocean))) {
                        return new ChunkPosition(wx, 0, wz);
                    }
                }
            }
        }
        return null;
    }

    public void cleanupCache() {}
}
