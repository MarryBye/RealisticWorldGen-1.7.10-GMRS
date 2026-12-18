package com.marrybye.rwg.compat;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;

import com.marrybye.worldclimatecontroller.api.PreviewColumn;
import com.marrybye.worldclimatecontroller.api.PreviewDataProvider;
import com.marrybye.worldclimatecontroller.api.PreviewDataSource;
import com.marrybye.worldclimatecontroller.api.PreviewRequest;
import com.marrybye.worldclimatecontroller.api.PreviewStructure;
import com.marrybye.worldclimatecontroller.api.PreviewStructureSource;

import cpw.mods.fml.common.Loader;
import rwg.api.RWGBiomes;
import rwg.biomes.realistic.RealisticBiomeBase;
import rwg.config.ConfigRWG;
import rwg.world.ChunkManagerRealistic;
import rwg.world.RwgWorldSavedData;

/**
 * Registers RWG terrain, biome, height, ocean-mask and structure data with WorldClimateController's shared
 * {@code /wcc_preview} screen. WCC owns the screen and only sees the public preview API, so it never references RWG
 * classes directly.
 */
public final class RwgPreviewProvider implements PreviewDataProvider {

    public static final String ID = "rwg";

    private static final int SHIP_SPACING = 24;
    private static final int SHIP_SEP = 4;
    private static final int SHIP_SALT = 165745295;

    private static final int RUIN_SPACING = 20;
    private static final int RUIN_SEP = 8;
    private static final int RUIN_SALT = 14357621;

    private static final int MON_SPACING = 32;
    private static final int MON_SEP = 5;
    private static final int MON_SALT = 10387313;

    private static final int VILLAGE_SPACING = 32;
    private static final int VILLAGE_SEP = 8;
    private static final int VILLAGE_SALT = 10387312;

    private static final int SCATTER_SPACING = 32;
    private static final int SCATTER_SEP = 8;
    private static final int SCATTER_SALT = 14357617;

    private static final Object CACHE_LOCK = new Object();
    private static long cachedSeed = Long.MIN_VALUE;
    private static long cachedConfigHash = Long.MIN_VALUE;
    private static boolean cachedLegacy;
    private static boolean cachedIsland = true;
    private static ChunkManagerRealistic cachedCmr;

    private static long previewConfigHash() {
        long h = 0x9E3779B97F4A7C15L;
        int[] values = { ConfigRWG.continentSize, ConfigRWG.islandSize, ConfigRWG.islandSizeScale,
            ConfigRWG.islandDistance, ConfigRWG.islandDensity, ConfigRWG.islandSizeVariation,
            ConfigRWG.islandBiomeCount, ConfigRWG.smallIslandBiomeCount, ConfigRWG.smallIslandDensity,
            ConfigRWG.landCoverage, ConfigRWG.coastWidth, ConfigRWG.oceanDepth, ConfigRWG.seaLevel,
            ConfigRWG.enableIslandWorld ? 1 : 0 };
        for (int value : values) {
            h = (h ^ value) * 0x100000001B3L;
        }
        return h;
    }

    private static ChunkManagerRealistic getOrCreateCache(long seed, boolean legacy, boolean island) {
        long configHash = previewConfigHash();
        synchronized (CACHE_LOCK) {
            if (cachedCmr == null || cachedSeed != seed
                || cachedConfigHash != configHash
                || cachedLegacy != legacy
                || cachedIsland != island) {
                cachedSeed = seed;
                cachedConfigHash = configHash;
                cachedLegacy = legacy;
                cachedIsland = island;
                cachedCmr = new ChunkManagerRealistic(seed, legacy);
            }
            return cachedCmr;
        }
    }

    public static void clearCache() {
        synchronized (CACHE_LOCK) {
            cachedCmr = null;
            cachedSeed = Long.MIN_VALUE;
            cachedConfigHash = Long.MIN_VALUE;
        }
    }

    @Override
    public String getId() {
        return ID;
    }

    @Override
    public boolean matchesWorldType(String worldTypeName) {
        return worldTypeName != null && ID.equalsIgnoreCase(worldTypeName);
    }

    @Override
    public String createServerContext(World world) {
        boolean legacy = world != null
            && RwgWorldSavedData.getBiomeListVersion(world) == RwgWorldSavedData.BIOME_LIST_LEGACY;
        return legacy ? "legacy=1" : "legacy=0";
    }

    @Override
    public PreviewDataSource createDataSource(PreviewRequest request) {
        boolean legacy = request.getContext()
            .contains("legacy=1");
        boolean islandMode = ConfigRWG.enableIslandWorld;
        ChunkManagerRealistic cmr = getOrCreateCache(request.getSeed(), legacy, islandMode);
        return new Source(request.getSeed(), cmr, islandMode, ConfigRWG.seaLevel);
    }

    private static final class Source implements PreviewDataSource, PreviewStructureSource {

        private final long seed;
        private final ChunkManagerRealistic cmr;
        private final boolean islandMode;
        private final int seaLevel;

        private Source(long seed, ChunkManagerRealistic cmr, boolean islandMode, int seaLevel) {
            this.seed = seed;
            this.cmr = cmr;
            this.islandMode = islandMode;
            this.seaLevel = seaLevel;
        }

        @Override
        public PreviewColumn sampleColumn(int blockX, int blockZ) {
            float ocean = cmr.getOceanValue(blockX, blockZ);
            RealisticBiomeBase rb = cmr.getBiomeDataAt(blockX, blockZ, ocean);
            BiomeGenBase base = rb != null ? rb.baseBiome : BiomeGenBase.plains;
            float height = cmr.getPreviewHeightAt(blockX, blockZ, ocean, rb);
            byte kind;
            if (!islandMode) {
                kind = PreviewColumn.KIND_LAND;
            } else if (ocean < ChunkManagerRealistic.DEEP_OCEAN_MAX) {
                kind = PreviewColumn.KIND_DEEP_OCEAN;
            } else if (ocean < ChunkManagerRealistic.SHALLOW_OCEAN_MAX) {
                kind = PreviewColumn.KIND_OCEAN;
            } else if (ocean <= ChunkManagerRealistic.COAST_MAX) {
                kind = PreviewColumn.KIND_COAST;
            } else {
                kind = PreviewColumn.KIND_LAND;
            }
            return new PreviewColumn(base, height, kind);
        }

        @Override
        public int getSeaLevel() {
            return seaLevel;
        }

        @Override
        public void close() {}

        @Override
        public List<PreviewStructure> scanStructures(int minCX, int minCZ, int maxCX, int maxCZ) {
            List<PreviewStructure> out = new ArrayList<PreviewStructure>();
            if (minCX > maxCX || minCZ > maxCZ) {
                return out;
            }
            try {
                scanStructuresInternal(minCX, minCZ, maxCX, maxCZ, out);
            } catch (Throwable ignored) {
                return Collections.emptyList();
            }
            return out;
        }

        private void scanStructuresInternal(int minCX, int minCZ, int maxCX, int maxCZ, List<PreviewStructure> out) {
            boolean hasAqua = Loader.isModLoaded("aquaacrobatics");
            if (hasAqua) {
                scanShipwrecks(minCX, minCZ, maxCX, maxCZ, out);
                scanRuins(minCX, minCZ, maxCX, maxCZ, out);
                scanMonuments(minCX, minCZ, maxCX, maxCZ, out);
            }
            if (ConfigRWG.generateVillages) {
                scanVillages(minCX, minCZ, maxCX, maxCZ, out);
            }
            scanScattered(minCX, minCZ, maxCX, maxCZ, out);
        }

        private void scanShipwrecks(int minCX, int minCZ, int maxCX, int maxCZ, List<PreviewStructure> out) {
            int rx0 = Math.floorDiv(minCX, SHIP_SPACING);
            int rx1 = Math.floorDiv(maxCX, SHIP_SPACING);
            int rz0 = Math.floorDiv(minCZ, SHIP_SPACING);
            int rz1 = Math.floorDiv(maxCZ, SHIP_SPACING);
            for (int rx = rx0; rx <= rx1; rx++) {
                if (Thread.currentThread()
                    .isInterrupted()) {
                    return;
                }
                for (int rz = rz0; rz <= rz1; rz++) {
                    long rs = (long) rx * 341873128712L + (long) rz * 132897987541L + seed + SHIP_SALT;
                    Random r = new Random(rs);
                    int range = SHIP_SPACING - SHIP_SEP;
                    int ocx = rx * SHIP_SPACING + r.nextInt(range);
                    int ocz = rz * SHIP_SPACING + r.nextInt(range);
                    if (ocx < minCX || ocx > maxCX || ocz < minCZ || ocz > maxCZ) {
                        continue;
                    }
                    int wx = ocx * 16 + 16;
                    int wz = ocz * 16 + 16;
                    if (isOceanOrBeach(cmr.getBiomeGenAt(wx, wz))) {
                        out.add(new PreviewStructure("shipwreck", ocx, ocz, wx, wz));
                    }
                }
            }
        }

        private void scanRuins(int minCX, int minCZ, int maxCX, int maxCZ, List<PreviewStructure> out) {
            int rx0 = Math.floorDiv(minCX, RUIN_SPACING);
            int rx1 = Math.floorDiv(maxCX, RUIN_SPACING);
            int rz0 = Math.floorDiv(minCZ, RUIN_SPACING);
            int rz1 = Math.floorDiv(maxCZ, RUIN_SPACING);
            for (int rx = rx0; rx <= rx1; rx++) {
                if (Thread.currentThread()
                    .isInterrupted()) {
                    return;
                }
                for (int rz = rz0; rz <= rz1; rz++) {
                    long rs = (long) rx * 341873128712L + (long) rz * 132897987541L + seed + RUIN_SALT;
                    Random r = new Random(rs);
                    int range = RUIN_SPACING - RUIN_SEP;
                    int ocx = rx * RUIN_SPACING + r.nextInt(range);
                    int ocz = rz * RUIN_SPACING + r.nextInt(range);
                    if (ocx < minCX || ocx > maxCX || ocz < minCZ || ocz > maxCZ) {
                        continue;
                    }
                    int wx = ocx * 16 + 8;
                    int wz = ocz * 16 + 8;
                    if (isOcean(cmr.getBiomeGenAt(wx, wz))) {
                        out.add(new PreviewStructure("ocean_ruins", ocx, ocz, wx, wz));
                    }
                }
            }
        }

        private void scanMonuments(int minCX, int minCZ, int maxCX, int maxCZ, List<PreviewStructure> out) {
            int rx0 = Math.floorDiv(minCX, MON_SPACING);
            int rx1 = Math.floorDiv(maxCX, MON_SPACING);
            int rz0 = Math.floorDiv(minCZ, MON_SPACING);
            int rz1 = Math.floorDiv(maxCZ, MON_SPACING);
            for (int rx = rx0; rx <= rx1; rx++) {
                if (Thread.currentThread()
                    .isInterrupted()) {
                    return;
                }
                for (int rz = rz0; rz <= rz1; rz++) {
                    long rs = (long) rx * 341873128712L + (long) rz * 132897987541L + seed + MON_SALT;
                    Random r = new Random(rs);
                    int range = MON_SPACING - MON_SEP;
                    int ocx = rx * MON_SPACING + (r.nextInt(range) + r.nextInt(range)) / 2;
                    int ocz = rz * MON_SPACING + (r.nextInt(range) + r.nextInt(range)) / 2;
                    if (ocx < minCX || ocx > maxCX || ocz < minCZ || ocz > maxCZ) {
                        continue;
                    }
                    int wx = ocx * 16 + 8;
                    int wz = ocz * 16 + 8;
                    BiomeGenBase center = cmr.getBiomeGenAt(wx, wz);
                    if (isDeepOcean(center) && isOcean(cmr.getBiomeGenAt(wx - 29, wz - 29))
                        && isOcean(cmr.getBiomeGenAt(wx + 29, wz - 29))
                        && isOcean(cmr.getBiomeGenAt(wx - 29, wz + 29))
                        && isOcean(cmr.getBiomeGenAt(wx + 29, wz + 29))) {
                        out.add(new PreviewStructure("monument", ocx, ocz, wx, wz));
                    }
                }
            }
        }

        private void scanVillages(int minCX, int minCZ, int maxCX, int maxCZ, List<PreviewStructure> out) {
            int rx0 = Math.floorDiv(minCX, VILLAGE_SPACING);
            int rx1 = Math.floorDiv(maxCX, VILLAGE_SPACING);
            int rz0 = Math.floorDiv(minCZ, VILLAGE_SPACING);
            int rz1 = Math.floorDiv(maxCZ, VILLAGE_SPACING);
            for (int rx = rx0; rx <= rx1; rx++) {
                if (Thread.currentThread()
                    .isInterrupted()) {
                    return;
                }
                for (int rz = rz0; rz <= rz1; rz++) {
                    long rs = (long) rx * 341873128712L + (long) rz * 132897987541L + seed + VILLAGE_SALT;
                    Random r = new Random(rs);
                    int range = VILLAGE_SPACING - VILLAGE_SEP;
                    int ocx = rx * VILLAGE_SPACING + r.nextInt(range);
                    int ocz = rz * VILLAGE_SPACING + r.nextInt(range);
                    if (ocx < minCX || ocx > maxCX || ocz < minCZ || ocz > maxCZ) {
                        continue;
                    }
                    int wx = ocx * 16 + 8;
                    int wz = ocz * 16 + 8;
                    if (cmr.areBiomesViable(wx, wz, 0, null)) {
                        out.add(new PreviewStructure("village", ocx, ocz, wx, wz));
                    }
                }
            }
        }

        private void scanScattered(int minCX, int minCZ, int maxCX, int maxCZ, List<PreviewStructure> out) {
            int rx0 = Math.floorDiv(minCX, SCATTER_SPACING);
            int rx1 = Math.floorDiv(maxCX, SCATTER_SPACING);
            int rz0 = Math.floorDiv(minCZ, SCATTER_SPACING);
            int rz1 = Math.floorDiv(maxCZ, SCATTER_SPACING);
            for (int rx = rx0; rx <= rx1; rx++) {
                if (Thread.currentThread()
                    .isInterrupted()) {
                    return;
                }
                for (int rz = rz0; rz <= rz1; rz++) {
                    long rs = (long) rx * 341873128712L + (long) rz * 132897987541L + seed + SCATTER_SALT;
                    Random r = new Random(rs);
                    int range = SCATTER_SPACING - SCATTER_SEP;
                    int ocx = rx * SCATTER_SPACING + r.nextInt(range);
                    int ocz = rz * SCATTER_SPACING + r.nextInt(range);
                    if (ocx < minCX || ocx > maxCX || ocz < minCZ || ocz > maxCZ) {
                        continue;
                    }
                    int wx = ocx * 16 + 8;
                    int wz = ocz * 16 + 8;
                    BiomeGenBase b = cmr.getBiomeGenAt(wx, wz);
                    if (b != null && !isOcean(b)
                        && (b == RWGBiomes.baseHotDesert || b == RWGBiomes.baseJungle
                            || b == BiomeGenBase.desert
                            || b == BiomeGenBase.jungle
                            || b == BiomeGenBase.swampland
                            || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.SANDY)
                            || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.JUNGLE)
                            || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.SWAMP))) {
                        out.add(new PreviewStructure("scattered", ocx, ocz, wx, wz));
                    }
                }
            }
        }
    }

    private static boolean isOcean(BiomeGenBase b) {
        if (b == null) return false;
        if (b == BiomeGenBase.ocean || b == BiomeGenBase.deepOcean || b == BiomeGenBase.frozenOcean) return true;
        if (BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.OCEAN)) return true;
        return b.biomeName != null && b.biomeName.toLowerCase(Locale.ROOT)
            .contains("ocean");
    }

    private static boolean isDeepOcean(BiomeGenBase b) {
        if (!isOcean(b)) return false;
        if (b == BiomeGenBase.deepOcean || b.rootHeight <= -1.4F) return true;
        return b.biomeName != null && b.biomeName.toLowerCase(Locale.ROOT)
            .contains("deep");
    }

    private static boolean isOceanOrBeach(BiomeGenBase b) {
        if (b == null) return false;
        if (isOcean(b)) return true;
        return b == BiomeGenBase.beach || b == BiomeGenBase.coldBeach
            || b == BiomeGenBase.stoneBeach
            || BiomeDictionary.isBiomeOfType(b, BiomeDictionary.Type.BEACH);
    }
}
