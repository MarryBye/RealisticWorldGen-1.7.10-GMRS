package rwg.world;

import static net.minecraftforge.event.terraingen.InitMapGenEvent.EventType.*;
import static net.minecraftforge.event.terraingen.OreGenEvent.GenerateMinable.EventType.*;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockFalling;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.init.Blocks;
import net.minecraft.util.IProgressUpdate;
import net.minecraft.util.MathHelper;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.SpawnerAnimals;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.feature.WorldGenDungeons;
import net.minecraft.world.gen.feature.WorldGenFlowers;
import net.minecraft.world.gen.feature.WorldGenLakes;
import net.minecraft.world.gen.feature.WorldGenLiquids;
import net.minecraft.world.gen.feature.WorldGenMinable;
import net.minecraft.world.gen.structure.MapGenMineshaft;
import net.minecraft.world.gen.structure.MapGenScatteredFeature;
import net.minecraft.world.gen.structure.MapGenStronghold;
import net.minecraft.world.gen.structure.MapGenVillage;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.terraingen.ChunkProviderEvent;
import net.minecraftforge.event.terraingen.DecorateBiomeEvent;
import net.minecraftforge.event.terraingen.OreGenEvent;
import net.minecraftforge.event.terraingen.PopulateChunkEvent;
import net.minecraftforge.event.terraingen.TerrainGen;

import com.marrybye.rwg.compat.CaveGenCompat;
import com.marrybye.rwg.compat.SnowfallCompat;
import com.marrybye.rwg.metrics.GenPhase;
import com.marrybye.rwg.metrics.MetricsRegistry;

import cpw.mods.fml.common.eventhandler.Event.Result;
import rwg.biomes.realistic.RealisticBiomeBase;
import rwg.biomes.realistic.ocean.RealisticBiomeOcean;
import rwg.config.ConfigRWG;
import rwg.deco.DecoClay;
import rwg.support.RealisticBiomeSupport;
import rwg.util.CanyonColor;
import rwg.util.CellNoise;
import rwg.util.NoiseGenerator;
import rwg.util.NoiseSelector;

public class ChunkGeneratorRealistic implements IChunkProvider {

    private final Random rand;
    private final Random mapRand;

    private final World worldObj;
    private final ChunkManagerRealistic cmr;
    private final CaveGenCompat caveCompat;
    private final MapGenStronghold strongholdGenerator;
    private final MapGenMineshaft mineshaftGenerator;
    private final MapGenVillage villageGenerator;
    private final MapGenScatteredFeature scatteredFeatureGenerator;

    private final NoiseGenerator perlin;
    private final CellNoise cell;

    private final RealisticBiomeBase[] biomesForGeneration;
    private final BiomeGenBase[] baseBiomesList;

    private final int sampleSize = 8;
    private final int sampleArraySize;

    private final int parabolicSize;
    private final int parabolicArraySize;
    private final float[] parabolicField;

    private final Block[] chunkBlocks = new Block[65536];
    private final Block[] preCaveBlocks = new Block[65536];
    private final byte[] chunkMetadata = new byte[65536];
    private final float[][] mix4Src = new float[4][];

    private final int[] biomeData;
    private final boolean[] activeBiomeSeen = new boolean[256];
    private final int[] activeBiomes = new int[256];
    private int activeBiomeCount;
    private final float[][] hugeRender;
    private final float[][] smallRender;
    private final float[] testHeight;
    private final float[] riverStrength;
    private final float[] oceanValues = new float[256];
    private final float[] riverColumnScratch = new float[2];
    private final float[] mapGenBiomes;
    private final float[] borderNoise;

    private final long worldSeed;
    private final boolean mapFeaturesEnabled;

    private final WorldGenMinable ore_dirt = new WorldGenMinable(Blocks.dirt, 32);
    private final WorldGenMinable ore_gravel = new WorldGenMinable(Blocks.gravel, 32);
    private final WorldGenMinable ore_coal = new WorldGenMinable(Blocks.coal_ore, 16);
    private final WorldGenMinable ore_iron = new WorldGenMinable(Blocks.iron_ore, 8);
    private final WorldGenMinable ore_gold = new WorldGenMinable(Blocks.gold_ore, 8);
    private final WorldGenMinable ore_redstone = new WorldGenMinable(Blocks.redstone_ore, 7);
    private final WorldGenMinable ore_diamond = new WorldGenMinable(Blocks.diamond_ore, 7);
    private final WorldGenMinable ore_lapis = new WorldGenMinable(Blocks.lapis_ore, 6);
    private final WorldGenMinable ore_emerald = new WorldGenMinable(Blocks.emerald_ore, 1);

    private final WorldGenLakes gen_lakes_water = new WorldGenLakes(Blocks.water);
    private final WorldGenLakes gen_lakes_lava = new WorldGenLakes(Blocks.lava);
    private final WorldGenDungeons gen_dungeons = new WorldGenDungeons();
    private final DecoClay gen_clay = new DecoClay(Blocks.clay, 0, 20);
    private final WorldGenFlowers gen_brown_mushroom = new WorldGenFlowers(Blocks.brown_mushroom);
    private final WorldGenFlowers gen_red_mushroom = new WorldGenFlowers(Blocks.red_mushroom);
    private final WorldGenLiquids gen_liquid_water = new WorldGenLiquids(Blocks.flowing_water);
    private final WorldGenLiquids gen_liquid_lava = new WorldGenLiquids(Blocks.flowing_lava);

    public ChunkGeneratorRealistic(World world, long l) {
        worldObj = world;
        cmr = (ChunkManagerRealistic) worldObj.getWorldChunkManager();
        caveCompat = new CaveGenCompat(world);
        mapFeaturesEnabled = worldObj.getWorldInfo()
            .isMapFeaturesEnabled();

        rand = new Random(l);
        perlin = NoiseSelector.createNoiseGenerator(l);
        cell = new CellNoise(l, (short) 0);
        cell.setUseDistance(true);

        mapRand = new Random(l);
        worldSeed = l;

        Map<String, String> m = new HashMap<>();
        m.put("size", "0");
        m.put("distance", "24");
        villageGenerator = (MapGenVillage) TerrainGen.getModdedMapGen(new MapGenVillage(m), VILLAGE);
        strongholdGenerator = (MapGenStronghold) TerrainGen.getModdedMapGen(new MapGenStronghold(), STRONGHOLD);
        mineshaftGenerator = (MapGenMineshaft) TerrainGen.getModdedMapGen(new MapGenMineshaft(), MINESHAFT);
        scatteredFeatureGenerator = (MapGenScatteredFeature) TerrainGen
            .getModdedMapGen(new MapGenScatteredFeature(), SCATTERED_FEATURE);

        CanyonColor.init(l);

        sampleArraySize = sampleSize * 2 + 5;

        parabolicSize = sampleSize;
        parabolicArraySize = parabolicSize * 2 + 1;
        parabolicField = new float[parabolicArraySize * parabolicArraySize];
        float parabolicFieldTotal = 0f;
        for (int j = -parabolicSize; j <= parabolicSize; ++j) {
            for (int k = -parabolicSize; k <= parabolicSize; ++k) {
                float f = 0.445f / MathHelper.sqrt_float((float) ((j * 1) * (j * 1) + (k * 1) * (k * 1)) + 0.3F);
                parabolicField[j + parabolicSize + (k + parabolicSize) * parabolicArraySize] = f;
                parabolicFieldTotal += f;
            }
        }
        for (int j = 0; j < parabolicField.length; j++) {
            parabolicField[j] /= parabolicFieldTotal;
        }

        baseBiomesList = new BiomeGenBase[256];
        biomeData = new int[sampleArraySize * sampleArraySize];
        hugeRender = new float[81][256];
        smallRender = new float[625][256];
        testHeight = new float[256];
        riverStrength = new float[256];
        mapGenBiomes = new float[256];
        borderNoise = new float[256];
        biomesForGeneration = new RealisticBiomeBase[256];
    }

    public Chunk provideChunk(int cx, int cy) {
        long chunkStart = System.nanoTime();
        rand.setSeed((long) cx * 0x4f9939f508L + (long) cy * 0x1ef1565bd5L);
        Arrays.fill(chunkMetadata, (byte) 0);
        Arrays.fill(biomesForGeneration, null);
        int k;

        long phaseStart;
        generateTerrain(cmr, cx, cy, chunkBlocks, chunkMetadata, biomesForGeneration);

        for (int a = 0; a < activeBiomeCount; a++) {
            int biomeId = activeBiomes[a];
            if (mapGenBiomes[biomeId] > 0f) {
                RealisticBiomeBase rb = RealisticBiomeBase.getBiome(biomeId);
                if (rb.hasCustomMapGen()) {
                    rb.generateMapGen(
                        chunkBlocks,
                        chunkMetadata,
                        worldSeed,
                        worldObj,
                        cmr,
                        mapRand,
                        cx,
                        cy,
                        perlin,
                        cell,
                        testHeight);
                }
                mapGenBiomes[biomeId] = 0f;
            }
        }
        for (k = 0; k < 256; k++) {
            baseBiomesList[k] = biomesForGeneration[k].baseBiome;
        }

        boolean track = MetricsRegistry.isRecording();
        phaseStart = track ? System.nanoTime() : 0L;
        replaceBlocksForBiome(cx, cy, chunkBlocks, chunkMetadata, biomesForGeneration, baseBiomesList, testHeight);
        if (track) {
            MetricsRegistry.recordPhase(worldObj, GenPhase.SURFACE, System.nanoTime() - phaseStart);
        }
        phaseStart = track ? System.nanoTime() : 0L;
        // Snapshot the generated terrain before cave/ravine carving. Submerged columns must keep their original
        // water and seafloor: ICG's custom carvers can breach the ocean floor or flood huge cavities under it, which
        // leaves floating water sheets, air pockets and phantom underwater caves when the chunk loads.
        System.arraycopy(chunkBlocks, 0, preCaveBlocks, 0, chunkBlocks.length);
        caveCompat.generate(this, worldObj, cx, cy, chunkBlocks);
        restoreSubmergedColumns();
        if (track) {
            MetricsRegistry.recordPhase(worldObj, GenPhase.CAVES, System.nanoTime() - phaseStart);
        }

        if (mapFeaturesEnabled) {
            phaseStart = track ? System.nanoTime() : 0L;
            if (ConfigRWG.generateMineshafts) {
                mineshaftGenerator.func_151539_a(this, this.worldObj, cx, cy, chunkBlocks);
            }
            strongholdGenerator.func_151539_a(this, this.worldObj, cx, cy, chunkBlocks);
            if (ConfigRWG.generateVillages) {
                villageGenerator.func_151539_a(this, this.worldObj, cx, cy, chunkBlocks);
            }
            scatteredFeatureGenerator.func_151539_a(this, this.worldObj, cx, cy, chunkBlocks);
            if (track) {
                MetricsRegistry.recordPhase(worldObj, GenPhase.STRUCTURES, System.nanoTime() - phaseStart);
            }
        }

        phaseStart = track ? System.nanoTime() : 0L;
        Chunk chunk = new Chunk(this.worldObj, chunkBlocks, chunkMetadata, cx, cy);
        byte[] abyte1 = chunk.getBiomeArray();
        for (k = 0; k < abyte1.length; ++k) {
            abyte1[k] = (byte) this.baseBiomesList[k].biomeID;
        }
        chunk.generateSkylightMap();
        if (track) {
            MetricsRegistry.recordPhase(worldObj, GenPhase.SKYLIGHT, System.nanoTime() - phaseStart);
            MetricsRegistry.recordPhase(worldObj, GenPhase.TOTAL, System.nanoTime() - chunkStart);
            MetricsRegistry.recordChunkGenerated(worldObj);
        }
        return chunk;
    }

    /** Restores every column whose terrain top was below sea level, keeping water and seabed cave-free. */
    private void restoreSubmergedColumns() {
        int waterColumnTop = Math.max(0, Math.min(255, ConfigRWG.seaLevel - 1));
        for (int colBase = 0; colBase < 65536; colBase += 256) {
            if (preCaveBlocks[colBase + waterColumnTop] == Blocks.water) {
                System.arraycopy(preCaveBlocks, colBase, chunkBlocks, colBase, 256);
            }
        }
    }

    public void generateTerrain(ChunkManagerRealistic cmr, int cx, int cy, Block[] blocks, byte[] metadata,
        RealisticBiomeBase biomes[]) {
        int p, h;
        boolean track = MetricsRegistry.isRecording();
        long phaseStart = track ? System.nanoTime() : 0L;
        float[] noise = getNewNoise(cmr, cx * 16, cy * 16, biomes);
        if (track) {
            MetricsRegistry.recordPhase(worldObj, GenPhase.NOISE, System.nanoTime() - phaseStart);
            phaseStart = System.nanoTime();
        }
        int seaLevel = ConfigRWG.seaLevel;
        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 16; j++) {
                h = (int) noise[j * 16 + i];

                int colBase = (j * 16 + i) * 256;
                int topStone = Math.min(255, h);
                for (int k = 0; k <= topStone; k++) {
                    blocks[colBase + k] = Blocks.stone;
                }
                int topWater = Math.min(255, seaLevel - 1);
                for (int k = Math.max(0, topStone + 1); k <= topWater; k++) {
                    blocks[colBase + k] = Blocks.water;
                }
                for (int k = Math.max(0, Math.max(topStone, topWater) + 1); k < 256; k++) {
                    blocks[colBase + k] = Blocks.air;
                }
            }
        }
        if (track) {
            MetricsRegistry.recordPhase(worldObj, GenPhase.TERRAIN, System.nanoTime() - phaseStart);
        }
    }

    public float[] getNewNoise(ChunkManagerRealistic cmr, int x, int y, RealisticBiomeBase biomes[]) {
        int i, j, k, l;

        // Track only the biome IDs present in this chunk's 21x21 sample window (typically 1..4 instead of 256).
        for (i = 0; i < activeBiomeCount; i++) {
            activeBiomeSeen[activeBiomes[i]] = false;
        }
        activeBiomeCount = 0;

        for (i = -sampleSize; i < sampleSize + 5; i++) {
            for (j = -sampleSize; j < sampleSize + 5; j++) {
                int id = cmr.getBiomeDataAt(x + ((i * 8) - 8), y + ((j * 8) - 8)).biomeID;
                biomeData[(i + sampleSize) * sampleArraySize + (j + sampleSize)] = id;
                if (!activeBiomeSeen[id]) {
                    activeBiomeSeen[id] = true;
                    activeBiomes[activeBiomeCount++] = id;
                }
            }
        }

        // Fast path: when the entire 21x21 window is a single biome (e.g. open ocean or large continent interior),
        // skip all 345 mix4 passes completely.
        if (activeBiomeCount == 1) {
            RealisticBiomeBase soleBiome = RealisticBiomeBase.getBiome(activeBiomes[0]);
            Arrays.fill(biomes, soleBiome);
            mapGenBiomes[soleBiome.biomeID] = 1f;
            boolean isOceanBiome = soleBiome instanceof RealisticBiomeOcean;
            for (i = 0; i < 16; i++) {
                for (j = 0; j < 16; j++) {
                    int wx = x + i;
                    int wy = y + j;
                    float ocean = cmr.getOceanValue(wx, wy);
                    oceanValues[i * 16 + j] = ocean;
                    float river = isOceanBiome ? 0f : cmr.getRiverStrength(wx, wy);
                    riverStrength[i * 16 + j] = river;
                    float raw = soleBiome.rNoise(perlin, cell, wx, wy, ocean, 1f, river + 1f);
                    testHeight[i * 16 + j] = isOceanBiome ? raw
                        : cmr.applyCoastProfile(wx, wy, cmr.calculateRiver(wx, wy, river, raw), ocean);
                }
            }
            return testHeight;
        }

        for (i = -1; i < 4; i++) {
            for (j = -1; j < 4; j++) {
                float[] dst = hugeRender[(i * 2 + 2) * 9 + (j * 2 + 2)];
                for (int a = 0; a < activeBiomeCount; a++) {
                    dst[activeBiomes[a]] = 0f;
                }
                for (k = -parabolicSize; k <= parabolicSize; k++) {
                    for (l = -parabolicSize; l <= parabolicSize; l++) {
                        dst[biomeData[(i + k + sampleSize + 1) * sampleArraySize
                            + (j + l + sampleSize + 1)]] += parabolicField[k + parabolicSize
                                + (l + parabolicSize) * parabolicArraySize];
                    }
                }
            }
        }

        // MAIN BIOME CHECK
        RealisticBiomeBase b = null;
        for (int a = 0; a < activeBiomeCount; a++) {
            int id = activeBiomes[a];
            if (hugeRender[4 * 9 + 4][id] > 0.95f) {
                b = RealisticBiomeBase.getBiome(id);
            }
        }

        // RENDER HUGE 1
        for (i = 0; i < 4; i++) {
            for (j = 0; j < 4; j++) {
                mix4Src[0] = hugeRender[(i * 2) * 9 + (j * 2)];
                mix4Src[1] = hugeRender[(i * 2 + 2) * 9 + (j * 2)];
                mix4Src[2] = hugeRender[(i * 2) * 9 + (j * 2 + 2)];
                mix4Src[3] = hugeRender[(i * 2 + 2) * 9 + (j * 2 + 2)];
                mix4Active(mix4Src, hugeRender[(i * 2 + 1) * 9 + (j * 2 + 1)]);
            }
        }

        // RENDER HUGE 2
        for (i = 0; i < 7; i++) {
            for (j = 0; j < 7; j++) {
                if (!(i % 2 == 0 && j % 2 == 0) && !(i % 2 != 0 && j % 2 != 0)) {
                    mix4Src[0] = hugeRender[(i) * 9 + (j + 1)];
                    mix4Src[1] = hugeRender[(i + 1) * 9 + (j)];
                    mix4Src[2] = hugeRender[(i + 1) * 9 + (j + 2)];
                    mix4Src[3] = hugeRender[(i + 2) * 9 + (j + 1)];
                    mix4Active(mix4Src, smallRender[(i * 4) * 25 + (j * 4)]);
                } else {
                    float[] src = hugeRender[(i + 1) * 9 + (j + 1)];
                    float[] dst = smallRender[(i * 4) * 25 + (j * 4)];
                    for (int a = 0; a < activeBiomeCount; a++) {
                        int id = activeBiomes[a];
                        dst[id] = src[id];
                    }
                }
            }
        }

        // RENDER SMALL 1
        for (i = 0; i < 6; i++) {
            for (j = 0; j < 6; j++) {
                mix4Src[0] = smallRender[(i * 4) * 25 + (j * 4)];
                mix4Src[1] = smallRender[(i * 4 + 4) * 25 + (j * 4)];
                mix4Src[2] = smallRender[(i * 4) * 25 + (j * 4 + 4)];
                mix4Src[3] = smallRender[(i * 4 + 4) * 25 + (j * 4 + 4)];
                mix4Active(mix4Src, smallRender[(i * 4 + 2) * 25 + (j * 4 + 2)]);
            }
        }

        // RENDER SMALL 2
        for (i = 0; i < 11; i++) {
            for (j = 0; j < 11; j++) {
                if (!(i % 2 == 0 && j % 2 == 0) && !(i % 2 != 0 && j % 2 != 0)) {
                    mix4Src[0] = smallRender[(i * 2) * 25 + (j * 2 + 2)];
                    mix4Src[1] = smallRender[(i * 2 + 2) * 25 + (j * 2)];
                    mix4Src[2] = smallRender[(i * 2 + 2) * 25 + (j * 2 + 4)];
                    mix4Src[3] = smallRender[(i * 2 + 4) * 25 + (j * 2 + 2)];
                    mix4Active(mix4Src, smallRender[(i * 2 + 2) * 25 + (j * 2 + 2)]);
                }
            }
        }

        // RENDER SMALL 3
        for (i = 0; i < 9; i++) {
            for (j = 0; j < 9; j++) {
                mix4Src[0] = smallRender[(i * 2 + 2) * 25 + (j * 2 + 2)];
                mix4Src[1] = smallRender[(i * 2 + 4) * 25 + (j * 2 + 2)];
                mix4Src[2] = smallRender[(i * 2 + 2) * 25 + (j * 2 + 4)];
                mix4Src[3] = smallRender[(i * 2 + 4) * 25 + (j * 2 + 4)];
                mix4Active(mix4Src, smallRender[(i * 2 + 3) * 25 + (j * 2 + 3)]);
            }
        }

        // RENDER SMALL 4
        for (i = 0; i < 16; i++) {
            for (j = 0; j < 16; j++) {
                if (!(i % 2 == 0 && j % 2 == 0) && !(i % 2 != 0 && j % 2 != 0)) {
                    mix4Src[0] = smallRender[(i + 3) * 25 + (j + 4)];
                    mix4Src[1] = smallRender[(i + 4) * 25 + (j + 3)];
                    mix4Src[2] = smallRender[(i + 4) * 25 + (j + 5)];
                    mix4Src[3] = smallRender[(i + 5) * 25 + (j + 4)];
                    mix4Active(mix4Src, smallRender[(i + 4) * 25 + (j + 4)]);
                }
            }
        }

        // CREATE BIOMES ARRAY: pick the dominant biome deterministically per column. The height still blends all
        // active biomes smoothly below, but biome IDs/borders stay coherent instead of dithering with 15-block noise.
        boolean pickBiome = b == null;
        if (!pickBiome) {
            Arrays.fill(biomes, b);
        }

        float river, ocean;
        for (i = 0; i < 16; i++) {
            for (j = 0; j < 16; j++) {
                int wx = x + i;
                int wy = y + j;

                ocean = cmr.getOceanValue(wx, wy);
                oceanValues[i * 16 + j] = ocean;
                l = (i + 4) * 25 + (j + 4);
                float[] weights = smallRender[l];

                testHeight[i * 16 + j] = 0f;

                // Skip river Voronoi search in open ocean.
                boolean openSea = ConfigRWG.enableIslandWorld && ocean < ChunkManagerRealistic.SHALLOW_OCEAN_MAX;
                river = openSea ? 0f : cmr.getRiverStrength(wx, wy);
                riverStrength[i * 16 + j] = river;
                if (!openSea && river < 0f) {
                    cmr.computeRiverColumn(wx, wy, river, riverColumnScratch);
                } else {
                    riverColumnScratch[0] = 0f;
                }

                float rFactor = riverColumnScratch[0];
                float rBed = riverColumnScratch[1];
                int bestBiome = activeBiomes[0];
                float bestWeight = -1f;
                boolean smallColumn = ConfigRWG.enableIslandWorld && cmr.isSmallIslandColumn(wx, wy, ocean);

                for (int a = 0; a < activeBiomeCount; a++) {
                    k = activeBiomes[a];
                    float w = weights[k];
                    if (w > 0f) {
                        RealisticBiomeBase rb = RealisticBiomeBase.getBiome(k);
                        if (pickBiome && w > bestWeight) {
                            bestWeight = w;
                            bestBiome = k;
                        }

                        if (l == 312) {
                            mapGenBiomes[k] = w;
                        }

                        float raw = rb.rNoise(perlin, cell, wx, wy, ocean, w, river + 1f);
                        float h = (rFactor < 0f) ? cmr.applyRiverColumn(rFactor, rBed, raw) : raw;
                        testHeight[i * 16 + j] += h * w;
                    }
                }
                if (smallColumn) {
                    // Tiny open-ocean islets are smaller than RWG's biome blending kernel: use their single biome
                    // directly and a gentle low-islet height profile so they stay visible and keep their biome limit.
                    biomes[j * 16 + i] = cmr.getBiomeDataAt(wx, wy, ocean);
                    testHeight[i * 16 + j] = cmr.getSmallIslandHeight(wx, wy, ocean);
                } else if (pickBiome) {
                    biomes[j * 16 + i] = RealisticBiomeBase.getBiome(bestBiome);
                }
                testHeight[i * 16 + j] = cmr.applyCoastProfile(wx, wy, testHeight[i * 16 + j], ocean);
            }
        }

        return testHeight;
    }

    private void mix4Active(float[][] ingredients, float[] result) {
        for (int a = 0; a < activeBiomeCount; a++) {
            int id = activeBiomes[a];
            result[id] = (ingredients[0][id] + ingredients[1][id] + ingredients[2][id] + ingredients[3][id]) * 0.25f;
        }
    }

    public void replaceBlocksForBiome(int cx, int cy, Block[] blocks, byte[] metadata, RealisticBiomeBase[] biomes,
        BiomeGenBase[] base, float[] n) {
        ChunkProviderEvent.ReplaceBiomeBlocks event = new ChunkProviderEvent.ReplaceBiomeBlocks(
            this,
            cx,
            cy,
            blocks,
            metadata,
            base,
            worldObj);
        MinecraftForge.EVENT_BUS.post(event);
        if (event.getResult() == Result.DENY) return;

        int i, j, depth;
        float river;
        for (i = 0; i < 16; i++) {
            for (j = 0; j < 16; j++) {
                RealisticBiomeBase biome = biomes[i * 16 + j];
                float ocean = oceanValues[j * 16 + i];
                boolean allowRiver = !(biome instanceof RealisticBiomeOcean)
                    && (!ConfigRWG.enableIslandWorld || ocean > ChunkManagerRealistic.SHALLOW_OCEAN_MAX);

                river = allowRiver ? -riverStrength[j * 16 + i] : 0f;
                if (allowRiver && river > 0.05f
                    && river + (perlin.noise2((cx * 16 + j) / 10f, (cy * 16 + i) / 10f) * 0.15f) > 0.8f) {
                    base[i * 16 + j] = com.marrybye.rwg.compat.AquaCompat.getRiver(biome.riverBiome);
                }

                depth = -1;

                biome.rReplace(
                    blocks,
                    metadata,
                    cx * 16 + j,
                    cy * 16 + i,
                    i,
                    j,
                    depth,
                    worldObj,
                    rand,
                    perlin,
                    cell,
                    n,
                    river,
                    base);

                int colBase = (j * 16 + i) * 256;
                blocks[colBase] = Blocks.bedrock;
                blocks[colBase + rand.nextInt(2)] = Blocks.bedrock;
                blocks[colBase + rand.nextInt(3)] = Blocks.bedrock;
                blocks[colBase + rand.nextInt(4)] = Blocks.bedrock;
                blocks[colBase + rand.nextInt(5)] = Blocks.bedrock;
            }
        }
    }

    public Chunk loadChunk(int par1, int par2) {
        return provideChunk(par1, par2);
    }

    public boolean chunkExists(int par1, int par2) {
        return true;
    }

    public void populate(IChunkProvider ichunkprovider, int i, int j) {
        boolean track = MetricsRegistry.isRecording();
        long populateStart = track ? System.nanoTime() : 0L;
        try {
            populateChunk(ichunkprovider, i, j);
        } finally {
            if (track) {
                MetricsRegistry.recordPhase(worldObj, GenPhase.POPULATE, System.nanoTime() - populateStart);
            }
        }
    }

    private void populateChunk(IChunkProvider ichunkprovider, int i, int j) {
        BlockFalling.fallInstantly = true;
        int x = i * 16;
        int y = j * 16;
        RealisticBiomeBase primaryBiome = cmr.getBiomeDataAt(x + 16, y + 16);
        this.rand.setSeed(this.worldObj.getSeed());
        long i1 = this.rand.nextLong() / 2L * 2L + 1L;
        long j1 = this.rand.nextLong() / 2L * 2L + 1L;
        this.rand.setSeed((long) i * i1 + (long) j * j1 ^ this.worldObj.getSeed());
        boolean flag = false;

        MinecraftForge.EVENT_BUS.post(new PopulateChunkEvent.Pre(ichunkprovider, worldObj, rand, i, j, flag));

        if (mapFeaturesEnabled) {
            if (ConfigRWG.generateMineshafts) {
                mineshaftGenerator.generateStructuresInChunk(worldObj, rand, i, j);
            }
            strongholdGenerator.generateStructuresInChunk(worldObj, rand, i, j);
            if (ConfigRWG.generateVillages) {
                flag = villageGenerator.generateStructuresInChunk(worldObj, rand, i, j);
            }
            scatteredFeatureGenerator.generateStructuresInChunk(worldObj, rand, i, j);
        }

        boolean gen = false;

        if (!flag && ConfigRWG.generateUndergroundLakes) {
            gen = TerrainGen.populate(this, worldObj, rand, i, j, flag, PopulateChunkEvent.Populate.EventType.LAKE);
            if (gen && rand.nextInt(10) == 0) {
                int i2 = x + rand.nextInt(16) + 8;
                int l4 = rand.nextInt(50);
                int i8 = y + rand.nextInt(16) + 8;
                gen_lakes_water.generate(worldObj, rand, i2, l4, i8);
            }
        }

        if (!flag && ConfigRWG.generateUndergroundLavaLakes) {
            gen = TerrainGen.populate(this, worldObj, rand, i, j, flag, PopulateChunkEvent.Populate.EventType.LAVA);
            if (gen && rand.nextInt(18) == 0) {
                int j2 = x + rand.nextInt(16) + 8;
                int i5 = rand.nextInt(rand.nextInt(45) + 8);
                int j8 = y + rand.nextInt(16) + 8;
                if (i5 < 64 || rand.nextInt(10) == 0) {
                    gen_lakes_lava.generate(worldObj, rand, j2, i5, j8);
                }
            }
        }

        gen = TerrainGen.populate(this, worldObj, rand, i, j, flag, PopulateChunkEvent.Populate.EventType.DUNGEON);
        for (int k1 = 0; k1 < 8 && gen; k1++) {
            int j5 = x + rand.nextInt(16) + 8;
            int k8 = rand.nextInt(128);
            int j11 = y + rand.nextInt(16) + 8;
            gen_dungeons.generate(worldObj, rand, j5, k8, j11);
        }

        float centerOcean = cmr.getOceanValue(x + 16, y + 16);
        float river = (!ConfigRWG.enableIslandWorld || centerOcean > ChunkManagerRealistic.SHALLOW_OCEAN_MAX)
            ? -cmr.getRiverStrength(x + 16, y + 16)
            : 0f;

        // Support biomes (Neorism, BOP, EBXL, Thaumcraft, ChromatiCraft) delegate directly to BiomeGenBase.decorate,
        // which already runs the biome's own decorator and ore events. RWG still posts the standard Pre/Post events
        // around them so mod listeners (such as Immersive Cavegen's cave decoration pass) run in every biome type.
        if (primaryBiome instanceof RealisticBiomeSupport) {
            MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Pre(worldObj, rand, x, y));
            ((RealisticBiomeSupport) primaryBiome).decoratePrimary(this.worldObj, this.rand, x, y, perlin, cell, river);
            MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Post(worldObj, rand, x, y));
        } else {
            MinecraftForge.ORE_GEN_BUS.post(new OreGenEvent.Pre(worldObj, rand, x, y));

            if (river > 0.85f) {
                int clayBase = Math.max(8, ConfigRWG.seaLevel - 10);
                for (int j2 = 0; j2 < 3; j2++) {
                    int l5 = x + rand.nextInt(16) + 8;
                    int i9 = clayBase + rand.nextInt(15);
                    int l11 = y + rand.nextInt(16) + 8;
                    gen_clay.generate(worldObj, rand, l5, i9, l11);
                }
            }

            if (TerrainGen.generateOre(worldObj, rand, ore_dirt, x, y, DIRT)) {
                for (int j2 = 0; j2 < 10; j2++) {
                    int l5 = x + rand.nextInt(16);
                    int i9 = rand.nextInt(64);
                    int l11 = y + rand.nextInt(16);
                    ore_dirt.generate(worldObj, rand, l5, i9, l11);
                }
            }

            if (TerrainGen.generateOre(worldObj, rand, ore_gravel, x, y, GRAVEL)) {
                for (int k2 = 0; k2 < 5; k2++) {
                    int i6 = x + rand.nextInt(16);
                    int j9 = rand.nextInt(64);
                    int i12 = y + rand.nextInt(16);
                    ore_gravel.generate(worldObj, rand, i6, j9, i12);
                }
            }

            if (TerrainGen.generateOre(worldObj, rand, ore_coal, x, y, COAL)) {
                for (int i3 = 0; i3 < 20; i3++) {
                    int j6 = x + rand.nextInt(16);
                    int k9 = rand.nextInt(128);
                    int j12 = y + rand.nextInt(16);
                    ore_coal.generate(worldObj, rand, j6, k9, j12);
                }
            }

            if (TerrainGen.generateOre(worldObj, rand, ore_iron, x, y, IRON)) {
                for (int j3 = 0; j3 < 20; j3++) {
                    int k6 = x + rand.nextInt(16);
                    int l9 = rand.nextInt(64);
                    int k12 = y + rand.nextInt(16);
                    ore_iron.generate(worldObj, rand, k6, l9, k12);
                }
            }

            if (TerrainGen.generateOre(worldObj, rand, ore_gold, x, y, GOLD)) {
                for (int k3 = 0; k3 < 2; k3++) {
                    int l6 = x + rand.nextInt(16);
                    int i10 = rand.nextInt(32);
                    int l12 = y + rand.nextInt(16);
                    ore_gold.generate(worldObj, rand, l6, i10, l12);
                }
            }

            if (TerrainGen.generateOre(worldObj, rand, ore_redstone, x, y, REDSTONE)) {
                for (int l3 = 0; l3 < 8; l3++) {
                    int i7 = x + rand.nextInt(16);
                    int j10 = rand.nextInt(16);
                    int i13 = y + rand.nextInt(16);
                    ore_redstone.generate(worldObj, rand, i7, j10, i13);
                }
            }

            if (TerrainGen.generateOre(worldObj, rand, ore_diamond, x, y, DIAMOND)) {
                for (int i4 = 0; i4 < 1; i4++) {
                    int j7 = x + rand.nextInt(16);
                    int k10 = rand.nextInt(16);
                    int j13 = y + rand.nextInt(16);
                    ore_diamond.generate(worldObj, rand, j7, k10, j13);
                }
            }

            if (TerrainGen.generateOre(worldObj, rand, ore_lapis, x, y, LAPIS)) {
                for (int j4 = 0; j4 < 1; j4++) {
                    int k7 = x + rand.nextInt(16);
                    int l10 = rand.nextInt(16) + rand.nextInt(16);
                    int k13 = y + rand.nextInt(16);
                    ore_lapis.generate(worldObj, rand, k7, l10, k13);
                }
            }

            if (ConfigRWG.generateEmeralds && TerrainGen
                .generateOre(worldObj, rand, ore_emerald, x, y, OreGenEvent.GenerateMinable.EventType.CUSTOM)) {
                for (int g12 = 0; g12 < 4; ++g12) {
                    int n1 = x + rand.nextInt(16);
                    int m1 = rand.nextInt(28) + 4;
                    int p1 = y + rand.nextInt(16);

                    if (worldObj.getBlock(n1, m1, p1)
                        .isReplaceableOreGen(worldObj, n1, m1, p1, Blocks.stone)) {
                        worldObj.setBlock(n1, m1, p1, Blocks.emerald_ore, 0, 2);
                    }
                }
            }

            MinecraftForge.ORE_GEN_BUS.post(new OreGenEvent.Post(worldObj, rand, x, y));

            if (rand.nextInt(5) == 0) {
                int k15 = x + rand.nextInt(16) + 8;
                int k17 = rand.nextInt(64);
                int k20 = y + rand.nextInt(16) + 8;

                if (rand.nextBoolean()) {
                    gen_brown_mushroom.generate(worldObj, rand, k15, k17, k20);
                } else {
                    gen_red_mushroom.generate(worldObj, rand, k15, k17, k20);
                }
            }

            // Fast path for open ocean chunks: skip the 9x9 borderNoise sweep and empty ocean rDecorate loop when
            // the chunk center and all 4 corners of the 9x9 window are open ocean.
            boolean pureOpenOcean = primaryBiome instanceof RealisticBiomeOcean
                && cmr.getBiomeDataAt(x - 40, y - 40) instanceof RealisticBiomeOcean
                && cmr.getBiomeDataAt(x + 88, y - 40) instanceof RealisticBiomeOcean
                && cmr.getBiomeDataAt(x - 40, y + 88) instanceof RealisticBiomeOcean
                && cmr.getBiomeDataAt(x + 88, y + 88) instanceof RealisticBiomeOcean;

            if (!pureOpenOcean) {
                for (int bx = -4; bx <= 4; bx++) {
                    for (int by = -4; by <= 4; by++) {
                        borderNoise[cmr.getBiomeDataAt(x + 24 + bx * 16, y + 24 + by * 16).biomeID] += 0.01234569f;
                    }
                }
            }

            MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Pre(worldObj, rand, x, y));

            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.SAND);
            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.CLAY);
            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.SAND_PASS2);
            boolean doTrees = TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.TREE);
            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.BIG_SHROOM);

            if (!pureOpenOcean) {
                for (int bn = 0; bn < 256; bn++) {
                    if (borderNoise[bn] > 0f) {
                        if (borderNoise[bn] >= 1f) {
                            borderNoise[bn] = 1f;
                        }
                        RealisticBiomeBase b = RealisticBiomeBase.getBiome(bn);
                        if (doTrees && !(b instanceof RealisticBiomeSupport)) {
                            b.rDecorate(this.worldObj, this.rand, x, y, perlin, cell, borderNoise[bn], river);
                        }
                        borderNoise[bn] = 0f;
                    }
                }
            }

            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.FLOWERS);
            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.GRASS);
            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.DEAD_BUSH);
            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.LILYPAD);
            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.SHROOM);
            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.REED);
            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.PUMPKIN);
            TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.CACTUS);
            boolean doSprings = TerrainGen.decorate(worldObj, rand, x, y, DecorateBiomeEvent.Decorate.EventType.LAKE);

            MinecraftForge.EVENT_BUS.post(new DecorateBiomeEvent.Post(worldObj, rand, x, y));

            if (doSprings) {
                for (int l18 = 0; l18 < 50; l18++) {
                    int l21 = x + rand.nextInt(16) + 8;
                    int k23 = rand.nextInt(rand.nextInt(120) + 8);
                    int l24 = y + rand.nextInt(16) + 8;
                    gen_liquid_water.generate(worldObj, rand, l21, k23, l24);
                }

                for (int i19 = 0; i19 < 20; i19++) {
                    int i22 = x + rand.nextInt(16) + 8;
                    int l23 = rand.nextInt(rand.nextInt(rand.nextInt(112) + 8) + 8);
                    int i25 = y + rand.nextInt(16) + 8;
                    gen_liquid_lava.generate(worldObj, rand, i22, l23, i25);
                }
            }
        }

        if (TerrainGen.populate(this, worldObj, rand, i, j, flag, PopulateChunkEvent.Populate.EventType.ANIMALS)) {
            SpawnerAnimals.performWorldGenSpawning(
                this.worldObj,
                worldObj.getBiomeGenForCoords(x + 16, y + 16),
                x + 8,
                y + 8,
                16,
                16,
                this.rand);
        }

        // Exact per-column 26.4 snow & freeze pass (runs before PopulateChunkEvent.Post, matching vanilla Forge):
        // strictly obeys each column's actual biome temperature (< 0.15F) so warm biomes never receive bleed snow and
        // cold/frozen zones freeze water source blocks and accumulate snow cleanly.
        boolean doIce = TerrainGen
            .populate(this, worldObj, rand, i, j, flag, PopulateChunkEvent.Populate.EventType.ICE);
        if (doIce && !SnowfallCompat.isAbsoluteWinter(worldObj)) {
            int ox = x + 8;
            int oz = y + 8;
            // Quick warm-chunk reject: if the chunk's climate is well above Band 1 and its primary biome is warm,
            // skip the 256-column precipitation scan completely.
            float centerClimateTemp = cmr.getClimateLayer()
                .getTemperature(ox + 8, oz + 8);
            boolean skipWarmChunk = centerClimateTemp > 0.15f && primaryBiome.baseBiome != null
                && !primaryBiome.baseBiome.getEnableSnow()
                && primaryBiome.baseBiome.temperature >= 0.45f;
            if (!skipWarmChunk) {
                for (int dx = 0; dx < 16; ++dx) {
                    for (int dz = 0; dz < 16; ++dz) {
                        int wx = ox + dx;
                        int wz = oz + dz;
                        BiomeGenBase colBiome = worldObj.getBiomeGenForCoords(wx, wz);
                        if (colBiome == null) continue;
                        if (!colBiome.getEnableSnow() && colBiome.temperature >= 0.45f
                            && cmr.getClimateLayer()
                                .getTemperature(wx, wz) >= com.marrybye.rwg.climate.ClimateLayer.TEMP_COLD_MAX) {
                            continue;
                        }
                        int wy = worldObj.getPrecipitationHeight(wx, wz);
                        if (wy <= 1 || wy >= 255) continue;

                        // Snowfall and tree canopies sit above the real terrain column. Never let a high leaf/log
                        // column reach the altitude snow line or receive a RWG snow cap: snow layer on cold-forest
                        // leaves looked like stone blocks and Snowfall then tinted the leaves white.
                        Block below = worldObj.getBlock(wx, wy - 1, wz);
                        boolean waterBelow = below == Blocks.water || below == Blocks.flowing_water;
                        Material belowMaterial = below.getMaterial();
                        if (!waterBelow && (belowMaterial == Material.leaves || belowMaterial == Material.wood
                            || belowMaterial == Material.plants
                            || belowMaterial == Material.vine
                            || !below.isOpaqueCube())) {
                            continue;
                        }

                        boolean coldPeak = wy >= 96 && cmr.getClimateLayer()
                            .getTemperature(wx, wz) < com.marrybye.rwg.climate.ClimateLayer.TEMP_COLD_MAX;
                        boolean coldEnough = colBiome.getEnableSnow()
                            || colBiome.getFloatTemperature(wx, wy, wz) < 0.15f
                            || coldPeak;
                        if (!coldEnough) continue;

                        // 26.4 Frozen Ocean open-water channels so sea ice forms realistic floes rather than a flat
                        // slab.
                        boolean isOcean = BiomeDictionary.isBiomeOfType(colBiome, BiomeDictionary.Type.OCEAN)
                            || colBiome == BiomeGenBase.frozenOcean;
                        if (isOcean && cmr.getClimateLayer()
                            .isFrozenOceanOpenWater(wx, wz)) {
                            continue;
                        }

                        if ((below == Blocks.water || below == Blocks.flowing_water)
                            && worldObj.getBlockMetadata(wx, wy - 1, wz) == 0
                            && worldObj.getSavedLightValue(EnumSkyBlock.Block, wx, wy - 1, wz) < 10) {
                            worldObj.setBlock(wx, wy - 1, wz, Blocks.ice, 0, 2);
                            continue;
                        }

                        Block at = worldObj.getBlock(wx, wy, wz);
                        if (at != Blocks.snow_layer && wy > ConfigRWG.seaLevel - 1
                            && below != Blocks.ice
                            && below != Blocks.packed_ice
                            && below != Blocks.water
                            && below != Blocks.flowing_water
                            && worldObj.getSavedLightValue(EnumSkyBlock.Block, wx, wy, wz) < 10
                            && Blocks.snow_layer.canPlaceBlockAt(worldObj, wx, wy, wz)) {
                            worldObj.setBlock(wx, wy, wz, Blocks.snow_layer, 0, 2);
                        }
                    }
                }
            }
        }

        MinecraftForge.EVENT_BUS.post(new PopulateChunkEvent.Post(ichunkprovider, worldObj, rand, i, j, flag));

        BlockFalling.fallInstantly = false;
    }

    public boolean saveChunks(boolean par1, IProgressUpdate par2IProgressUpdate) {
        return true;
    }

    public boolean unloadQueuedChunks() {
        return false;
    }

    public boolean unload100OldestChunks() {
        return false;
    }

    public boolean canSave() {
        return true;
    }

    public String makeString() {
        return "RandomLevelSource";
    }

    public List getPossibleCreatures(EnumCreatureType par1EnumCreatureType, int par2, int par3, int par4) {
        BiomeGenBase var5 = this.worldObj.getBiomeGenForCoords(par2, par4);
        if (par1EnumCreatureType == EnumCreatureType.monster
            && this.scatteredFeatureGenerator.func_143030_a(par2, par3, par4)) {
            return this.scatteredFeatureGenerator.getScatteredFeatureSpawnList();
        }
        return var5 == null ? null : var5.getSpawnableList(par1EnumCreatureType);
    }

    public ChunkPosition func_147416_a(World par1World, String par2Str, int par3, int par4, int par5) {
        return "Stronghold".equals(par2Str) && this.strongholdGenerator != null
            ? this.strongholdGenerator.func_151545_a(par1World, par3, par4, par5)
            : null;
    }

    public int getLoadedChunkCount() {
        return 0;
    }

    public void saveExtraData() {}

    public void recreateStructures(int par1, int par2) {
        if (!mapFeaturesEnabled) return;
        strongholdGenerator.func_151539_a(this, worldObj, par1, par2, (Block[]) null);
        if (ConfigRWG.generateMineshafts) {
            mineshaftGenerator.func_151539_a(this, worldObj, par1, par2, (Block[]) null);
        }
        if (ConfigRWG.generateVillages) {
            villageGenerator.func_151539_a(this, this.worldObj, par1, par2, (Block[]) null);
        }
        scatteredFeatureGenerator.func_151539_a(this, this.worldObj, par1, par2, (Block[]) null);
    }
}
