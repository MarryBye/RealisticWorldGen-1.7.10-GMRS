package com.marrybye.rwg.island;

import java.util.Arrays;
import java.util.Random;

import rwg.config.ConfigRWG;
import rwg.util.CellNoise;
import rwg.util.NoiseGenerator;

/**
 * Island and ocean mask for the RWG world type.
 *
 * <p>
 * The original RWG generator always produced land and only varied the terrain height. This layer makes water the
 * default and carves land out of it: low-frequency warped continents, bounded-jitter Voronoi islands and a separate
 * grid of tiny open-ocean islets. Each island has a deterministic, non-circular shape (rotated ellipse, warped
 * coastline, asymmetric lobes and an optional bay); main islands are capped so they never touch a neighbour or a
 * continent, and tiny islands are placed only in open ocean well away from continents and main islands. The returned
 * value uses the convention the existing RWG coast biomes already expect: 0 is deep ocean, 1 is the shoreline and 2
 * is inland.
 *
 * <p>
 * Island cells also carry biome partition metadata used by {@code ChunkManagerRealistic}: main islands are divided
 * into large contiguous interior regions via deterministic site points, while tiny islands form their own separate
 * layer with a separate biome limit ({@code smallIslandBiomeCount}, default 1). The coast ring of a multi-biome island
 * is fixed by the island center's climate band and counts as one of that island's biomes, so an island never exceeds
 * its configured total biome limit. Per-thread caches keep lookups safe under concurrent chunk-meshing and map-mod
 * queries.
 */
public final class IslandLayer {

    /** Mask value at the shoreline: below it the column is ocean, above it the column is coast. */
    public static final float SHALLOW_OCEAN_MAX = 0.62F;
    /** Mask value where the shallow shelf ends and the deep ocean floor begins. */
    public static final float DEEP_OCEAN_MAX = 0.35F;

    /**
     * Maximum island-center jitter as a fraction of one island cell. Keeping this well below 1/2 guarantees the
     * nearest center is inside the 3x3 neighbourhood and leaves a predictable Voronoi clearance for island shapes.
     */
    private static final float ISLAND_JITTER = 0.10F;

    /**
     * Maximum island extent as a fraction of the island spacing. With {@link #ISLAND_JITTER} capped at 0.10, two
     * neighbouring centers are at least 0.80 cells apart (Voronoi boundary >= 0.40 cells), so an extent of 0.35 cells
     * keeps a guaranteed open-water gap between islands and clips nothing along straight Voronoi edges.
     */
    private static final float MAX_EXTENT_RATIO = 0.35F;

    /** Amplifies Perlin noise for shape perturbation and clamps it so the overlap bound stays valid. */
    private static final float SHAPE_NOISE_GAIN = 2.0F;

    /** Main islands start this far into the open sea and reach full strength after the range. */
    private static final float SEA_GAP_START = 0.50F;
    private static final float SEA_GAP_RANGE = 0.80F;

    /** Ellipse aspect range (minor / major). Never 1.0 so no island is a plain circle. */
    private static final float MIN_ASPECT = 0.44F;
    private static final float MAX_ASPECT = 0.74F;

    /** Total radial lobe + bay modulation bound. Matches the shape extent bound used for the radius cap. */
    private static final float MOD_MAX = 0.28F;
    /** Domain-warp amplitude as a fraction of base radius; vector magnitude is bounded below. */
    private static final float WARP_FRAC = 0.22F;
    private static final float WARP_VECTOR_MAX = 0.32F;

    // Tiny open-ocean islets are a separate layer on their own fixed grid, independent of main island spacing.
    private static final int SMALL_ISLAND_SPACING = 300;
    private static final float SMALL_ISLAND_JITTER = 0.22F;
    private static final float SMALL_ISLAND_BAND = 16.0F;
    private static final float SMALL_ISLAND_MIN_RADIUS = 10.0F;
    private static final float SMALL_ISLAND_RADIUS_RANGE = 10.0F;
    private static final float SMALL_ISLAND_MIN_ASPECT = 0.55F;
    private static final float SMALL_ISLAND_MAX_ASPECT = 0.85F;
    /** Signed mask value below the shallow shoreline threshold; tiny-island biome columns must stay above this. */
    private static final float SHALLOW_SIGNED_MIN = -(1.0F - SHALLOW_OCEAN_MAX);
    /** Extra signed-mask margin so bilinear ocean interpolation never falls through to a global coast biome. */
    private static final float SMALL_ISLAND_SAMPLE_MARGIN = 0.30F;

    // Deterministic per-cell salts.
    private static final long SALT_PRESENCE = 0x517CC1B727220A95L;
    private static final long SALT_SIZE = 0xA54FF53A5F1D36F1L;
    private static final long SALT_ASPECT = 0xBB67AE8584CAA73BL;
    private static final long SALT_ROTATION = 0x3C6EF372FE94F82BL;
    private static final long SALT_SHAPE_A = 0x9B05688C2B3E6C1FL;
    private static final long SALT_SHAPE_B = 0x1F83D9ABFB41BD6BL;
    private static final long SALT_SHAPE_C = 0x5BE0CD19137E2179L;
    private static final long SALT_SHAPE_D = 0xCBBB9D5DC1059ED8L;
    private static final long SALT_BAY = 0x629A292A367CD507L;
    private static final long SALT_SITE_COUNT = 0x510E527FADE682D1L;
    private static final long SMALL_SALT = 0x6C62272E07BB0142L;

    private final NoiseGenerator perlin;
    private final long islandSeed;
    private final long islandSeedOffset;
    private final long smallSeed;
    private final long smallSeedOffset;
    private final boolean islandActive;
    private final boolean smallIslandActive;
    private final float continentSize;
    private final float islandSize;
    private final int islandDistance;
    private final float islandSizeScale;
    private final int islandBiomeCount;
    private final int smallIslandBiomeCount;
    private final float islandDensity;
    private final float islandSizeVariation;
    private final float smallIslandDensity;
    private final float continentThreshold;
    private final float continentBand;
    private final float islandBand;
    private final float smallOpenOceanGap;

    private final ThreadLocal<GridCache> gridCache = new ThreadLocal<GridCache>() {

        @Override
        protected GridCache initialValue() {
            return new GridCache();
        }
    };

    public IslandLayer(long seed, NoiseGenerator perlin) {
        this.perlin = perlin;
        this.islandSeed = seed ^ 0x6A09E667F3BCC909L;
        this.islandSeedOffset = new Random(this.islandSeed).nextLong();
        this.smallSeed = seed ^ 0x3C6EF372FE94F82BL;
        this.smallSeedOffset = new Random(this.smallSeed).nextLong();

        // Snapshot world-creation config values so live MBUI edits never create mixed-threshold seams.
        this.continentSize = Math.max(300.0F, ConfigRWG.continentSize);
        this.islandSize = Math.max(0.0F, ConfigRWG.islandSize);
        this.islandSizeScale = Math.max(25, Math.min(300, ConfigRWG.islandSizeScale)) / 100.0F;
        this.islandDistance = Math.max(0, ConfigRWG.islandDistance);
        this.islandBiomeCount = Math.max(1, Math.min(3, ConfigRWG.islandBiomeCount));
        this.smallIslandBiomeCount = Math.max(1, Math.min(3, ConfigRWG.smallIslandBiomeCount));
        this.islandDensity = Math.max(0.0F, Math.min(100.0F, ConfigRWG.islandDensity)) / 100.0F;
        this.smallIslandDensity = Math.max(0.0F, Math.min(100.0F, ConfigRWG.smallIslandDensity)) / 100.0F;
        this.islandSizeVariation = Math.max(0.0F, Math.min(100.0F, ConfigRWG.islandSizeVariation)) / 100.0F;
        float coastWidth = Math.max(8.0F, ConfigRWG.coastWidth);

        this.islandActive = islandSize > 0.0F && islandDistance > 0 && islandDensity > 0.0F;
        this.smallIslandActive = smallIslandDensity > 0.0F;
        this.continentThreshold = sampleContinentThreshold();
        this.continentBand = Math.max(0.005F, coastWidth / this.continentSize);
        // Island field is already measured in blocks (radius minus distance), so its band is a block width too.
        this.islandBand = coastWidth;
        float minSmallSqrtAspect = (float) Math.sqrt(SMALL_ISLAND_MIN_ASPECT);
        float maxSmallShapeExtent = (SMALL_ISLAND_MIN_RADIUS + SMALL_ISLAND_RADIUS_RANGE)
            * ((1.0F + MOD_MAX) / minSmallSqrtAspect + WARP_VECTOR_MAX);
        float maxSmallVisibleExtent = maxSmallShapeExtent
            + (-SHALLOW_SIGNED_MIN + SMALL_ISLAND_SAMPLE_MARGIN) * SMALL_ISLAND_BAND / minSmallSqrtAspect
            + 1.0F;
        this.smallOpenOceanGap = 0.90F + maxSmallVisibleExtent / islandBand;
    }

    public int getIslandBiomeCount() {
        return islandBiomeCount;
    }

    public int getSmallIslandBiomeCount() {
        return smallIslandBiomeCount;
    }

    /**
     * Approximate the requested land coverage by sampling the same continent field that generation will use. The
     * threshold is fixed once per world so the mask is deterministic.
     */
    private float sampleContinentThreshold() {
        float[] samples = new float[4096];
        float span = continentSize * 8.0F;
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

    /**
     * Multi-octave continent field with three scales of domain warping. The large warp bends entire continents, the
     * medium warp creates peninsulas and broad bays, and the fine warp adds coves and headlands without producing
     * noisy speckles or isolated shoals.
     */
    private float continentField(float x, float z) {
        float largeScale = continentSize * 1.25F;
        float largeX = x + perlin.noise2(x / largeScale, z / largeScale) * (continentSize * 0.21F);
        float largeZ = z + perlin.noise2(x / largeScale + 37.0F, z / largeScale + 37.0F) * (continentSize * 0.21F);

        float mediumScale = continentSize * 0.37F;
        float fineScale = continentSize * 0.11F;
        float warpedX = largeX
            + perlin.noise2(largeX / mediumScale + 31.7F, largeZ / mediumScale - 17.3F) * (continentSize * 0.058F)
            + perlin.noise2(largeX / fineScale + 7.1F, largeZ / fineScale - 3.9F) * (continentSize * 0.017F);
        float warpedZ = largeZ
            + perlin.noise2(largeX / mediumScale - 19.1F, largeZ / mediumScale + 43.9F) * (continentSize * 0.058F)
            + perlin.noise2(largeX / fineScale - 11.3F, largeZ / fineScale + 15.7F) * (continentSize * 0.017F);

        return perlin.noise2(warpedX / continentSize, warpedZ / continentSize) * 0.58F
            + perlin.noise2(warpedX / (continentSize * 0.46F), warpedZ / (continentSize * 0.46F)) * 0.26F
            + perlin.noise2(warpedX / (continentSize * 0.20F), warpedZ / (continentSize * 0.20F)) * 0.11F
            + perlin.noise2(warpedX / (continentSize * 0.085F), warpedZ / (continentSize * 0.085F)) * 0.05F;
    }

    private float continentSigned(int x, int z) {
        return (continentField(x, z) - continentThreshold) / continentBand;
    }

    /**
     * Returns the sea/land mask for the column: 0 deep ocean, 1 shoreline, 2 inland. Evaluated on a 4-block grid with
     * bilinear interpolation and a fixed-size zero-GC per-thread cache, cutting Voronoi cost by ~12x while staying
     * completely smooth across coastlines and islands.
     */
    public float getOceanValue(int x, int z) {
        int gx = x >> 2;
        int gz = z >> 2;
        int fx = x & 3;
        int fz = z & 3;
        GridCache c = gridCache.get();
        if (fx == 0 && fz == 0) {
            return c.values[nodeSlot(c, gx, gz)];
        }
        float v00 = c.values[nodeSlot(c, gx, gz)];
        float v10 = fx != 0 ? c.values[nodeSlot(c, gx + 1, gz)] : v00;
        float v01 = fz != 0 ? c.values[nodeSlot(c, gx, gz + 1)] : v00;
        float v11 = (fx != 0 && fz != 0) ? c.values[nodeSlot(c, gx + 1, gz + 1)] : (fx != 0 ? v10 : v01);
        float tx = fx * 0.25F;
        float tz = fz * 0.25F;
        float a = v00 + (v10 - v00) * tx;
        float b = v01 + (v11 - v01) * tx;
        return a + (b - a) * tz;
    }

    private int nodeSlot(GridCache c, int gx, int gz) {
        long key = (((long) gx) << 32) | (gz & 0xFFFFFFFFL);
        int slot = ((gx * 73856093) ^ (gz * 19349663)) & GridCache.MASK;
        if (c.keys[slot] != key) {
            c.keys[slot] = key;
            evaluateOceanExact(gx << 2, gz << 2, c, slot);
        }
        return slot;
    }

    private void evaluateOceanExact(int x, int z, GridCache c, int slot) {
        float continent = continentSigned(x, z);

        int[] cellScratch = c.cellScratch;
        float island = mainIslandField(x, z, continent, cellScratch);
        int islandCellX = cellScratch[0];
        int islandCellZ = cellScratch[1];
        byte kind = 0;
        int winnerCellX = 0;
        int winnerCellZ = 0;
        if (islandCellX != Integer.MIN_VALUE && island > continent) {
            kind = 1;
            winnerCellX = islandCellX;
            winnerCellZ = islandCellZ;
        }

        float signedLand = Math.max(continent, island);
        if (smallIslandActive) {
            int scx = Math.floorDiv(x, SMALL_ISLAND_SPACING);
            int scz = Math.floorDiv(z, SMALL_ISLAND_SPACING);
            SmallCell small = smallCell(c, scx, scz);
            if (small.present) {
                float smallField = smallIslandField(x, z, small, scx, scz);
                if (smallField > signedLand) {
                    signedLand = smallField;
                }
            }
        }

        float ocean = 1.0F + signedLand;
        ocean = ocean < 0.0F ? 0.0F : (ocean > 2.0F ? 2.0F : ocean);
        c.values[slot] = ocean;
        c.islandKinds[slot] = kind;
        c.islandCellXs[slot] = winnerCellX;
        c.islandCellZs[slot] = winnerCellZ;
    }

    /**
     * Evaluates the main grid-island field at block column (x,z). {@code winnerCell[0]} is set to
     * {@link Integer#MIN_VALUE} when no island affects the column; otherwise it holds the winning cell coordinates
     * and the returned value is the island's signed mask field (which may still be below the continent field).
     */
    private float mainIslandField(int x, int z, float continent, int[] winnerCell) {
        winnerCell[0] = Integer.MIN_VALUE;
        winnerCell[1] = 0;
        if (!islandActive) {
            return -1.0F;
        }
        double cellSize = islandDistance;
        double cellX = x / cellSize;
        double cellZ = z / cellSize;
        int xInt = (int) Math.floor(cellX);
        int zInt = (int) Math.floor(cellZ);

        double minDistSq = Double.MAX_VALUE;
        int bestCellX = xInt;
        int bestCellZ = zInt;
        double bestCenterCellX = xInt;
        double bestCenterCellZ = zInt;

        // Bounded jitter (<= 0.10 cell) keeps the nearest center inside this 3x3 neighbourhood.
        for (int zCur = zInt - 1; zCur <= zInt + 1; zCur++) {
            for (int xCur = xInt - 1; xCur <= xInt + 1; xCur++) {
                double xPos = xCur + CellNoise.valueNoise2D(xCur, zCur, islandSeed) * ISLAND_JITTER;
                double zPos = zCur + CellNoise.valueNoise2D(xCur, zCur, islandSeedOffset) * ISLAND_JITTER;
                double dx = xPos - cellX;
                double dz = zPos - cellZ;
                double dSq = dx * dx + dz * dz;
                if (dSq < minDistSq) {
                    minDistSq = dSq;
                    bestCellX = xCur;
                    bestCellZ = zCur;
                    bestCenterCellX = xPos;
                    bestCenterCellZ = zPos;
                }
            }
        }

        float presenceHash = cellUnitHash(bestCellX, bestCellZ, SALT_PRESENCE);
        float seaDistance = -continent;
        if (presenceHash > islandDensity || seaDistance <= SEA_GAP_START) {
            return -1.0F;
        }
        // Smooth water gap between small islands and the continental shoreline.
        float gap = (seaDistance - SEA_GAP_START) / SEA_GAP_RANGE;
        gap = gap < 0.0F ? 0.0F : (gap > 1.0F ? 1.0F : gap);
        gap = gap * gap * (3.0F - 2.0F * gap);

        float aspect = cellAspect(bestCellX, bestCellZ);
        float baseRadius = cellBaseRadius(bestCellX, bestCellZ, aspect);
        float centerX = (float) (bestCenterCellX * cellSize);
        float centerZ = (float) (bestCenterCellZ * cellSize);
        float rotation = cellRotation(bestCellX, bestCellZ);
        float cos = (float) Math.cos(rotation);
        float sin = (float) Math.sin(rotation);

        float dx = x - centerX;
        float dz = z - centerZ;
        float coarseScale = baseRadius * 1.45F + 28.0F;
        float fineScale = baseRadius * 0.5F + 10.0F;
        float ox = bestCellX * 19.37F;
        float oz = bestCellZ * 23.11F;

        float n1x = perlin.noise2(x / coarseScale + ox + 13.7F, z / coarseScale + oz - 21.3F);
        float n2x = perlin.noise2(x / fineScale + ox - 5.1F, z / fineScale + oz + 9.7F);
        float warpX = clampNoise(n1x * 0.68F + n2x * 0.32F) * (baseRadius * WARP_FRAC);
        float n1z = perlin.noise2(x / coarseScale + ox - 27.1F, z / coarseScale + oz + 11.9F);
        float n2z = perlin.noise2(x / fineScale + ox + 8.3F, z / fineScale + oz + 17.1F);
        float warpZ = clampNoise(n1z * 0.68F + n2z * 0.32F) * (baseRadius * WARP_FRAC);

        float wx = dx + warpX;
        float wz = dz + warpZ;
        float lx = wx * cos + wz * sin;
        float lz = -wx * sin + wz * cos;

        float sqrtAspect = (float) Math.sqrt(aspect);
        float semiMajor = baseRadius / sqrtAspect;
        float semiMinor = baseRadius * sqrtAspect;
        float nx = lx / semiMajor;
        float nz = lz / semiMinor;
        float rNorm = (float) Math.sqrt(nx * nx + nz * nz);
        float theta = (float) Math.atan2(lz, lx);
        float modulation = islandModulation(theta, bestCellX, bestCellZ, 0L);

        float signed = ((1.0F + modulation - rNorm) * baseRadius) / islandBand;
        winnerCell[0] = bestCellX;
        winnerCell[1] = bestCellZ;
        return signed * gap - (1.0F - gap);
    }

    /**
     * Returns whether this column belongs to a main grid island and, if so, fills {@code out} with its biome
     * partition metadata:
     *
     * <pre>
     * out[0] = island center X (block)
     * out[1] = island center Z (block)
     * out[2] = island base radius (blocks)
     * out[3] = biome site index (0..out[4]-1)
     * out[4] = biome site count (1..islandBiomeCount-1 for multi-biome islands, 1 when the limit is 1)
     * out[5] = island cell X
     * out[6] = island cell Z
     * </pre>
     *
     * The array must have length at least 7. Continent columns return {@code false}.
     */
    public boolean sampleIsland(int x, int z, float[] out) {
        if (!islandActive) {
            return false;
        }
        GridCache c = gridCache.get();
        int slot = nodeSlot(c, x >> 2, z >> 2);
        if (c.islandKinds[slot] != 1) {
            return false;
        }
        int cellX = c.islandCellXs[slot];
        int cellZ = c.islandCellZs[slot];
        double cellSize = islandDistance;
        double centerX = (cellX + CellNoise.valueNoise2D(cellX, cellZ, islandSeed) * ISLAND_JITTER) * cellSize;
        double centerZ = (cellZ + CellNoise.valueNoise2D(cellX, cellZ, islandSeedOffset) * ISLAND_JITTER) * cellSize;
        float aspect = cellAspect(cellX, cellZ);
        float baseRadius = cellBaseRadius(cellX, cellZ, aspect);
        float rotation = cellRotation(cellX, cellZ);
        float cos = (float) Math.cos(rotation);
        float sin = (float) Math.sin(rotation);

        float dx = (float) (x - centerX);
        float dz = (float) (z - centerZ);
        float lx = dx * cos + dz * sin;
        float lz = -dx * sin + dz * cos;

        int siteCount = cellSiteCount(cellX, cellZ, baseRadius);
        int siteIndex = nearestSite(lx, lz, baseRadius, siteCount);

        out[0] = (float) centerX;
        out[1] = (float) centerZ;
        out[2] = baseRadius;
        out[3] = siteIndex;
        out[4] = siteCount;
        out[5] = cellX;
        out[6] = cellZ;
        return true;
    }

    /**
     * Returns whether this column belongs to a tiny open-ocean island and, if so, fills {@code out} with the same
     * metadata layout as {@link #sampleIsland(int, int, float[])}. Tiny islands live in a separate grid layer and use
     * {@code smallIslandBiomeCount}.
     */
    public boolean sampleSmallIsland(int x, int z, float[] out) {
        return checkSmallIsland(x, z, out);
    }

    /** Fast boolean variant used by chunk terrain generation when no site metadata is needed. */
    public boolean isSmallIslandColumn(int x, int z) {
        return checkSmallIsland(x, z, null);
    }

    private boolean checkSmallIsland(int x, int z, float[] out) {
        if (!smallIslandActive) {
            return false;
        }
        GridCache c = gridCache.get();
        int scx = Math.floorDiv(x, SMALL_ISLAND_SPACING);
        int scz = Math.floorDiv(z, SMALL_ISLAND_SPACING);
        SmallCell small = smallCell(c, scx, scz);
        if (!small.present) {
            return false;
        }
        float signed = smallIslandField(x, z, small, scx, scz);
        if (signed < SHALLOW_SIGNED_MIN - SMALL_ISLAND_SAMPLE_MARGIN) {
            return false;
        }
        if (out != null) {
            float dx = x - small.centerX;
            float dz = z - small.centerZ;
            float lx = dx * small.cos + dz * small.sin;
            float lz = -dx * small.sin + dz * small.cos;
            int siteCount = smallSiteCount(scx, scz);
            int siteIndex = nearestSite(lx, lz, small.baseRadius, siteCount);
            out[0] = small.centerX;
            out[1] = small.centerZ;
            out[2] = small.baseRadius;
            out[3] = siteIndex;
            out[4] = siteCount;
            out[5] = scx;
            out[6] = scz;
        }
        return true;
    }

    private SmallCell smallCell(GridCache c, int scx, int scz) {
        long key = (((long) scx) << 32) | (scz & 0xFFFFFFFFL);
        int slot = ((scx * 73856093) ^ (scz * 19349663)) & GridCache.SMALL_MASK;
        if (c.smallKeys[slot] != key) {
            c.smallKeys[slot] = key;
            SmallCell small = c.smallCells[slot];
            if (small == null) {
                small = new SmallCell();
                c.smallCells[slot] = small;
            }
            populateSmallCell(c, small, scx, scz);
        }
        return c.smallCells[slot];
    }

    private void populateSmallCell(GridCache c, SmallCell small, int scx, int scz) {
        small.present = false;
        if (!smallIslandActive) {
            return;
        }
        float presenceHash = cellUnitHash(scx, scz, SALT_PRESENCE ^ SMALL_SALT);
        if (presenceHash > smallIslandDensity) {
            return;
        }
        float centerX = (scx + 0.5F + (float) CellNoise.valueNoise2D(scx, scz, smallSeed) * SMALL_ISLAND_JITTER)
            * SMALL_ISLAND_SPACING;
        float centerZ = (scz + 0.5F + (float) CellNoise.valueNoise2D(scx, scz, smallSeedOffset) * SMALL_ISLAND_JITTER)
            * SMALL_ISLAND_SPACING;

        // Only grow tiny islets in genuinely open ocean, well away from continents and main islands.
        int bx = (int) Math.floor(centerX + 0.5F);
        int bz = (int) Math.floor(centerZ + 0.5F);
        float continent = continentSigned(bx, bz);
        float main = mainIslandField(bx, bz, continent, c.cellScratch);
        int mainCellX = c.cellScratch[0];
        float baseLand = continent;
        if (mainCellX != Integer.MIN_VALUE && main > baseLand) {
            baseLand = main;
        }
        if (baseLand > -smallOpenOceanGap) {
            return;
        }

        small.centerX = centerX;
        small.centerZ = centerZ;
        small.aspect = SMALL_ISLAND_MIN_ASPECT
            + (SMALL_ISLAND_MAX_ASPECT - SMALL_ISLAND_MIN_ASPECT) * cellUnitHash(scx, scz, SALT_ASPECT ^ SMALL_SALT);
        small.rotation = cellUnitHash(scx, scz, SALT_ROTATION ^ SMALL_SALT) * 6.28318530718F;
        small.cos = (float) Math.cos(small.rotation);
        small.sin = (float) Math.sin(small.rotation);
        small.baseRadius = SMALL_ISLAND_MIN_RADIUS
            + SMALL_ISLAND_RADIUS_RANGE * cellUnitHash(scx, scz, SALT_SIZE ^ SMALL_SALT);
        float sqrtAspect = (float) Math.sqrt(small.aspect);
        small.semiMajor = small.baseRadius / sqrtAspect;
        small.semiMinor = small.baseRadius * sqrtAspect;
        float extentFactor = (1.0F + MOD_MAX) / sqrtAspect + WARP_VECTOR_MAX;
        small.maxExtent = small.baseRadius * extentFactor + 1.25F * SMALL_ISLAND_BAND / sqrtAspect + 1.5F;
        small.present = true;
    }

    private float smallIslandField(int x, int z, SmallCell small, int scx, int scz) {
        float dx = x - small.centerX;
        float dz = z - small.centerZ;
        float maxExtent = small.maxExtent;
        if (dx > maxExtent || dx < -maxExtent || dz > maxExtent || dz < -maxExtent) {
            return -100.0F;
        }
        if (dx * dx + dz * dz > maxExtent * maxExtent) {
            return -100.0F;
        }
        float coarseScale = small.baseRadius * 1.8F + 14.0F;
        float fineScale = small.baseRadius * 0.6F + 6.0F;
        float ox = scx * 19.37F;
        float oz = scz * 23.11F;
        float warpAmp = small.baseRadius * WARP_FRAC;
        float n1x = perlin.noise2(x / coarseScale + ox + 13.7F, z / coarseScale + oz - 21.3F);
        float n2x = perlin.noise2(x / fineScale + ox - 5.1F, z / fineScale + oz + 9.7F);
        float warpX = clampNoise(n1x * 0.68F + n2x * 0.32F) * warpAmp;
        float n1z = perlin.noise2(x / coarseScale + ox - 27.1F, z / coarseScale + oz + 11.9F);
        float n2z = perlin.noise2(x / fineScale + ox + 8.3F, z / fineScale + oz + 17.1F);
        float warpZ = clampNoise(n1z * 0.68F + n2z * 0.32F) * warpAmp;

        float wx = dx + warpX;
        float wz = dz + warpZ;
        float lx = wx * small.cos + wz * small.sin;
        float lz = -wx * small.sin + wz * small.cos;
        float nx = lx / small.semiMajor;
        float nz = lz / small.semiMinor;
        float rNorm = (float) Math.sqrt(nx * nx + nz * nz);
        float theta = (float) Math.atan2(lz, lx);
        float modulation = islandModulation(theta, scx, scz, SMALL_SALT);
        return ((1.0F + modulation - rNorm) * small.baseRadius) / SMALL_ISLAND_BAND;
    }

    private float cellAspect(int cx, int cz) {
        return MIN_ASPECT + (MAX_ASPECT - MIN_ASPECT) * cellUnitHash(cx, cz, SALT_ASPECT);
    }

    private float cellRotation(int cx, int cz) {
        return cellUnitHash(cx, cz, SALT_ROTATION) * 6.28318530718F;
    }

    /**
     * Base (area-radius) of an island cell after size variation, the requested size scale and the Voronoi/water-gap
     * cap. The cap is computed from the validated shape bound so large configured islands never overlap neighbours.
     */
    private float cellBaseRadius(int cx, int cz, float aspect) {
        float desiredRadius = islandSize * 0.5F * islandSizeScale;
        float sizeHash = cellUnitHash(cx, cz, SALT_SIZE);
        float sizeScale = 1.0F + (sizeHash * 2.0F - 1.0F) * islandSizeVariation * 0.45F;
        if (islandSizeVariation > 0.0F && sizeScale < 0.62F) {
            sizeScale = 0.62F;
        }
        float raw = desiredRadius * sizeScale;

        float extentFactor = (1.0F + MOD_MAX) / (float) Math.sqrt(aspect) + WARP_VECTOR_MAX;
        float cap = (MAX_EXTENT_RATIO * islandDistance) / extentFactor;
        // Avoid micro islands relative to the requested size while never exceeding the overlap cap.
        float floor = Math.min(desiredRadius * 0.70F, cap);
        if (raw < floor) {
            raw = floor;
        }
        if (raw > cap) {
            raw = cap;
        }
        return Math.max(1.0F, raw);
    }

    private int cellSiteCount(int cx, int cz, float baseRadius) {
        if (islandBiomeCount <= 1) {
            return 1;
        }
        // The coast ring is one fixed biome of the island's budget; interior sites share the remaining slots.
        int maxInterior = islandBiomeCount - 1;
        int allow = Math.min(maxInterior, baseRadius >= 42.0F ? 2 : 1);
        if (allow <= 1) {
            return 1;
        }
        float h = cellUnitHash(cx, cz, SALT_SITE_COUNT);
        int count = 1 + (int) (h * allow);
        return Math.max(1, Math.min(allow, count));
    }

    private int smallSiteCount(int scx, int scz) {
        if (smallIslandBiomeCount <= 1) {
            return 1;
        }
        int maxInterior = smallIslandBiomeCount - 1;
        if (maxInterior <= 1) {
            return 1;
        }
        float h = cellUnitHash(scx, scz, SALT_SITE_COUNT ^ SMALL_SALT);
        int count = 1 + (int) (h * maxInterior);
        return Math.max(1, Math.min(maxInterior, count));
    }

    private static int nearestSite(float lx, float lz, float radius, int count) {
        if (count <= 1) {
            return 0;
        }
        if (count == 2) {
            float offset = radius * 0.42F;
            float d0 = (lx + offset) * (lx + offset) + lz * lz;
            float d1 = (lx - offset) * (lx - offset) + lz * lz;
            return d1 < d0 ? 1 : 0;
        }
        float aX = -0.44F * radius;
        float bX = 0.26F * radius;
        float bZ = 0.36F * radius;
        float d0 = (lx - aX) * (lx - aX) + lz * lz;
        float d1 = (lx - bX) * (lx - bX) + (lz - bZ) * (lz - bZ);
        float d2 = (lx - bX) * (lx - bX) + (lz + bZ) * (lz + bZ);
        int best = 0;
        float bestDist = d0;
        if (d1 < bestDist) {
            bestDist = d1;
            best = 1;
        }
        if (d2 < bestDist) {
            best = 2;
        }
        return best;
    }

    /** Bounded radial shape modulation: asymmetric lobes plus a single cove/bay. */
    private static float islandModulation(float theta, int cx, int cz, long saltMask) {
        float hA = cellUnitHash(cx, cz, SALT_SHAPE_A ^ saltMask);
        float hB = cellUnitHash(cx, cz, SALT_SHAPE_B ^ saltMask);
        float hC = cellUnitHash(cx, cz, SALT_SHAPE_C ^ saltMask);
        float hD = cellUnitHash(cx, cz, SALT_SHAPE_D ^ saltMask);
        float amplitude = 0.20F + 0.08F * hA;

        float phase2 = hB * 6.28318530718F;
        float phase3 = hC * 6.28318530718F;
        float phase4 = hD * 6.28318530718F;
        float bayPhase = cellUnitHash(cx, cz, SALT_BAY ^ saltMask) * 6.28318530718F;

        float w2 = 0.28F + 0.20F * hB;
        float w3 = 0.34F + 0.24F * hC;
        float w4 = 0.15F + 0.15F * hD;
        float wBay = 0.18F;
        float total = w2 + w3 + w4 + wBay;

        float bayCos = (float) Math.cos(theta - bayPhase);
        float bay = bayCos > 0.0F ? bayCos * bayCos * bayCos : 0.0F;
        float raw = w2 * (float) Math.cos(2.0F * theta + phase2) + w3 * (float) Math.cos(3.0F * theta + phase3)
            + w4 * (float) Math.cos(4.0F * theta + phase4)
            - wBay * bay;
        return raw * (amplitude / total);
    }

    private static float clampNoise(float noise) {
        float scaled = noise * SHAPE_NOISE_GAIN;
        return scaled < -1.0F ? -1.0F : (scaled > 1.0F ? 1.0F : scaled);
    }

    private static final class GridCache {

        private static final int SIZE = 4096;
        private static final int MASK = SIZE - 1;
        private static final int SMALL_SIZE = 1024;
        private static final int SMALL_MASK = SMALL_SIZE - 1;
        final long[] keys = new long[SIZE];
        final float[] values = new float[SIZE];
        final byte[] islandKinds = new byte[SIZE];
        final int[] islandCellXs = new int[SIZE];
        final int[] islandCellZs = new int[SIZE];
        final long[] smallKeys = new long[SMALL_SIZE];
        final SmallCell[] smallCells = new SmallCell[SMALL_SIZE];
        final int[] cellScratch = new int[2];

        GridCache() {
            Arrays.fill(keys, Long.MIN_VALUE);
            Arrays.fill(smallKeys, Long.MIN_VALUE);
        }
    }

    private static final class SmallCell {

        boolean present;
        float centerX;
        float centerZ;
        float baseRadius;
        float aspect;
        float rotation;
        float cos;
        float sin;
        float semiMajor;
        float semiMinor;
        float maxExtent;
    }

    /** Deterministic 24-bit unit hash used by island shape, site and biome selection. */
    public static float unitHash(int cx, int cz, long salt) {
        return cellUnitHash(cx, cz, salt);
    }

    private static float cellUnitHash(int cx, int cz, long salt) {
        long h = cx * 341873128712L ^ cz * 132897987541L ^ salt;
        h ^= h >>> 33;
        h *= 0xff51afd7ed558ccdL;
        h ^= h >>> 33;
        h *= 0xc4ceb9fe1a85ec53L;
        h ^= h >>> 33;
        return (h & 0xFFFFFFL) / (float) 0xFFFFFFL;
    }

    /** Depth of the shallow shelf at the shoreline boundary, in blocks below sea level. */
    private static final float SHORE_SHELF_DEPTH = 2.5F;
    /** Fraction of the shelf spent easing into and out of the linear middle section of the seabed profile. */
    private static final float SHELF_EASE_FRACTION = 0.18F;

    /**
     * Computes a smooth seabed descent from the shoreline to the deep ocean floor plus multi-scale underwater relief:
     * broad basins and shelves, oceanic ridges/seamounts, rolling seabed hills, and fine sandbars. The depth transition
     * is spread across the whole ocean mask between {@link #SHALLOW_OCEAN_MAX} and open ocean instead of dropping at
     * {@link #DEEP_OCEAN_MAX}, so beaches enter shallow water and the floor deepens gradually for both islands and
     * continents. Relief amplitude also grows gradually offshore so the coastal slope stays gentle while deep oceans
     * keep undulating floors for ruins and shipwrecks.
     */
    public static float seaFloor(NoiseGenerator perlin, int x, int z, float ocean) {
        float t = Math.max(0.0F, Math.min(SHALLOW_OCEAN_MAX, ocean));
        float maxDepth = Math.max(1.0F, ConfigRWG.oceanDepth);

        // u = 0 at the shoreline boundary (SHALLOW_OCEAN_MAX), u = 1 in open ocean at ocean == 0.
        float u = 1.0F - t / SHALLOW_OCEAN_MAX;
        float progress = shelfProgress(u);
        float shoreFloor = ConfigRWG.seaLevel - SHORE_SHELF_DEPTH;
        // Preserve the existing abyssal basin depth while distributing the drop across the entire shelf.
        float deepFloor = ConfigRWG.seaLevel - 6.0F - maxDepth;
        float baseFloor = shoreFloor + (deepFloor - shoreFloor) * progress;
        float reliefScale = 0.10F + 0.90F * progress;
        float maxCeiling = (ConfigRWG.seaLevel - 1.0F) - 9.0F * progress;

        // Multi-scale relief: basins/plateaus + oceanic ridges/seamounts + rolling seabed hills + fine ripples.
        float basins = perlin.noise2(x / 170.0F, z / 170.0F) * 8.5F;
        float ridgeRaw = 1.0F - Math.abs(perlin.noise2(x / 88.0F + 19.3F, z / 88.0F - 11.7F));
        float ridges = (ridgeRaw * ridgeRaw - 0.35F) * 12.0F;
        float hills = perlin.noise2(x / 38.0F, z / 38.0F) * 4.2F;
        float ripples = perlin.noise2(x / 14.0F, z / 14.0F) * 1.5F;

        float floor = baseFloor + (basins + ridges + hills + ripples) * reliefScale;
        if (floor > maxCeiling) {
            floor = maxCeiling;
        }
        return Math.max(8.0F, floor);
    }

    /**
     * Monotonic C1 shelf profile from 0 to 1 with a nearly linear middle and short eased ends. Compared with a plain
     * smoothstep it keeps the peak slope about 20% lower, which keeps the underwater coastal slope gentle even when
     * the mask changes over the minimum configured coast width.
     */
    private static float shelfProgress(float u) {
        float clamped = u < 0.0F ? 0.0F : (u > 1.0F ? 1.0F : u);
        float ease = SHELF_EASE_FRACTION;
        float slope = 1.0F / (1.0F - ease);
        if (clamped < ease) {
            return 0.5F * slope * clamped * clamped / ease;
        }
        float endStart = 1.0F - ease;
        if (clamped > endStart) {
            float remaining = 1.0F - clamped;
            return 1.0F - 0.5F * slope * remaining * remaining / ease;
        }
        return 0.5F * slope * ease + slope * (clamped - ease);
    }
}
