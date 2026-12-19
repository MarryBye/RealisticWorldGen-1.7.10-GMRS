package rwg.support;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.biome.BiomeGenBase;

import com.marrybye.rwg.compat.RwgWccCompat;

import biomesoplenty.api.content.BOPCBiomes;
import rwg.api.RWGBiomes;
import rwg.support.Support.BiomeCategory;
import rwg.support.Support.BiomeTier;
import rwg.support.edit.EditBase;
import rwg.support.edit.EditRiverOasis;
import rwg.surface.SurfaceBase;
import rwg.surface.SurfaceCanyon;
import rwg.surface.SurfaceDuneValley;
import rwg.surface.SurfaceGrassland;
import rwg.surface.SurfaceGrasslandMix1;
import rwg.surface.SurfaceMarshFix;
import rwg.surface.SurfaceMountainSnow;
import rwg.surface.SurfaceMountainStone;
import rwg.surface.SurfacePolar;
import rwg.surface.river.SurfaceRiverOasis;
import rwg.terrain.TerrainBase;
import rwg.terrain.TerrainCanyon;
import rwg.terrain.TerrainDuneValley;
import rwg.terrain.TerrainFlatLakes;
import rwg.terrain.TerrainGrasslandHills;
import rwg.terrain.TerrainHighland;
import rwg.terrain.TerrainHilly;
import rwg.terrain.TerrainMarsh;
import rwg.terrain.TerrainMountainRiver;
import rwg.terrain.TerrainMountainSpikes;
import rwg.terrain.TerrainPolar;
import rwg.terrain.TerrainSwampMountain;
import rwg.terrain.TerrainSwampRiver;

/**
 * Full RWG terrain support for every Biomes O' Plenty 1.7.10 overworld biome (main, sub, ocean and river biomes).
 * Each profile carries its BOP climate tier as a WCC descriptor constraint and a BOP-derived placement weight/scale.
 */
public class SupportBOP {

    public static void init() {
        initSnow();
        initCold();
        initTemperate();
        initWarmDry();
        initWet();
        initHot();
        initHotHumid();
        initWater();
    }

    private static void initSnow() {
        add(
            BOPCBiomes.alps,
            BiomeCategory.SNOW,
            BiomeTier.SNOW,
            5,
            RWGBiomes.baseRiverIce,
            new TerrainMountainRiver(),
            mountainSnow(BOPCBiomes.alps));
        add(
            BOPCBiomes.arctic,
            BiomeCategory.SNOW,
            BiomeTier.SNOW,
            10,
            RWGBiomes.baseRiverIce,
            new TerrainPolar(),
            polar(BOPCBiomes.arctic));
        add(
            BOPCBiomes.snowyConiferousForest,
            BiomeCategory.SNOW,
            BiomeTier.SNOW,
            10,
            RWGBiomes.baseRiverIce,
            new TerrainMountainRiver(),
            mountainSnow(BOPCBiomes.snowyConiferousForest));
        add(
            BOPCBiomes.frostForest,
            BiomeCategory.SNOW,
            BiomeTier.SNOW,
            7,
            RWGBiomes.baseRiverIce,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.frostForest));
        add(
            BOPCBiomes.tundra,
            BiomeCategory.SNOW,
            BiomeTier.SNOW,
            7,
            RWGBiomes.baseRiverIce,
            new TerrainGrasslandHills(90f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.tundra));
        add(
            BOPCBiomes.alpsForest,
            BiomeCategory.SNOW,
            BiomeTier.SNOW,
            5,
            RWGBiomes.baseRiverIce,
            new TerrainHighland(6f, 120f, 65f, 180f),
            mountainSnow(BOPCBiomes.alpsForest));
        add(
            BOPCBiomes.glacier,
            BiomeCategory.SNOW,
            BiomeTier.SNOW,
            5,
            RWGBiomes.baseRiverIce,
            new TerrainPolar(),
            polar(BOPCBiomes.glacier));
    }

    private static void initCold() {
        add(
            BOPCBiomes.borealForest,
            BiomeCategory.COLD,
            BiomeTier.COLD,
            10,
            RWGBiomes.baseRiverCold,
            new TerrainMountainSpikes(),
            bopMountainSnow(BOPCBiomes.borealForest, true));
        add(
            BOPCBiomes.coniferousForest,
            BiomeCategory.COLD,
            BiomeTier.COLD,
            10,
            RWGBiomes.baseRiverCold,
            new TerrainMountainRiver(),
            mountainSnow(BOPCBiomes.coniferousForest));
        add(
            BOPCBiomes.deadForest,
            BiomeCategory.COLD,
            BiomeTier.COLD,
            5,
            RWGBiomes.baseRiverTemperate,
            new TerrainGrasslandHills(50f, 180f, 13f, 100f, 28f, 260f, 70f),
            grass(BOPCBiomes.deadForest));
        add(
            BOPCBiomes.fen,
            BiomeCategory.HOT,
            BiomeTier.COLD,
            10,
            RWGBiomes.baseRiverHot,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.fen));
        add(
            BOPCBiomes.mapleWoods,
            BiomeCategory.COLD,
            BiomeTier.COLD,
            10,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.mapleWoods));
        add(
            BOPCBiomes.shield,
            BiomeCategory.COLD,
            BiomeTier.COLD,
            7,
            RWGBiomes.baseRiverCold,
            new TerrainGrasslandHills(90f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.shield));
        add(
            BOPCBiomes.spruceWoods,
            BiomeCategory.COLD,
            BiomeTier.COLD,
            5,
            RWGBiomes.baseRiverCold,
            new TerrainMountainSpikes(),
            mountain(BOPCBiomes.spruceWoods, 1.2f));
    }

    private static void initTemperate() {
        add(
            BOPCBiomes.bog,
            BiomeCategory.HOT,
            BiomeTier.TEMPERATE,
            7,
            RWGBiomes.baseRiverWet,
            new TerrainMarsh(),
            grass(BOPCBiomes.bog));
        add(
            BOPCBiomes.cherryBlossomGrove,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            3,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(6f, 120f, 65f, 200f),
            mountain(BOPCBiomes.cherryBlossomGrove, 0.45f));
        add(
            BOPCBiomes.deadSwamp,
            BiomeCategory.WET,
            BiomeTier.TEMPERATE,
            5,
            RWGBiomes.baseRiverWet,
            new TerrainMarsh(),
            grass(BOPCBiomes.deadSwamp));
        add(
            BOPCBiomes.garden,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            3,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(0f, 140f, 68f, 150f),
            grass(BOPCBiomes.garden));
        add(
            BOPCBiomes.grassland,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            10,
            RWGBiomes.baseRiverTemperate,
            new TerrainGrasslandHills(90f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.grassland));
        add(
            BOPCBiomes.grove,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            7,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.grove));
        add(
            BOPCBiomes.highland,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            7,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(0f, 140f, 68f, 150f),
            mountain(BOPCBiomes.highland, 1.0f));
        add(
            BOPCBiomes.landOfLakes,
            BiomeCategory.HOT,
            BiomeTier.TEMPERATE,
            5,
            RWGBiomes.baseRiverTemperate,
            new TerrainFlatLakes(),
            grass(BOPCBiomes.landOfLakes));
        add(
            BOPCBiomes.landOfLakesMarsh,
            BiomeCategory.WET,
            BiomeTier.TEMPERATE,
            5,
            RWGBiomes.baseRiverWet,
            new TerrainMarsh(),
            grass(BOPCBiomes.landOfLakesMarsh));
        add(
            BOPCBiomes.marsh,
            BiomeCategory.WET,
            BiomeTier.TEMPERATE,
            7,
            RWGBiomes.baseRiverWet,
            new TerrainMarsh(),
            grass(BOPCBiomes.marsh));
        add(
            BOPCBiomes.meadow,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            10,
            RWGBiomes.baseRiverTemperate,
            new TerrainGrasslandHills(90f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.meadow));
        add(
            BOPCBiomes.meadowForest,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            5,
            RWGBiomes.baseRiverTemperate,
            new TerrainGrasslandHills(90f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.meadowForest));
        add(
            BOPCBiomes.moor,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            7,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.moor));
        add(
            BOPCBiomes.mysticGrove,
            BiomeCategory.WET,
            BiomeTier.TEMPERATE,
            2,
            RWGBiomes.baseRiverWet,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.mysticGrove));
        add(
            BOPCBiomes.ominousWoods,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            2,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.ominousWoods));
        add(
            BOPCBiomes.orchard,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            3,
            RWGBiomes.baseRiverTemperate,
            new TerrainGrasslandHills(40f, 180f, 13f, 100f, 28f, 260f, 70f),
            grass(BOPCBiomes.orchard));
        add(
            BOPCBiomes.sacredSprings,
            BiomeCategory.WET,
            BiomeTier.TEMPERATE,
            3,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(0f, 120f, 68f, 200f),
            grass(BOPCBiomes.sacredSprings));
        add(
            BOPCBiomes.seasonalForest,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            10,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.seasonalForest));
        add(
            BOPCBiomes.seasonalForestClearing,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            5,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.seasonalForestClearing));
        add(
            BOPCBiomes.silkglades,
            BiomeCategory.WET,
            BiomeTier.TEMPERATE,
            5,
            RWGBiomes.baseRiverWet,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.silkglades));
        add(
            BOPCBiomes.shrubland,
            BiomeCategory.HOT,
            BiomeTier.TEMPERATE,
            10,
            RWGBiomes.baseRiverHot,
            new TerrainGrasslandHills(90f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.shrubland));
        add(
            BOPCBiomes.temperateRainforest,
            BiomeCategory.WET,
            BiomeTier.TEMPERATE,
            10,
            RWGBiomes.baseRiverWet,
            new TerrainMountainRiver(),
            mountain(BOPCBiomes.temperateRainforest, 0.45f));
        add(
            BOPCBiomes.thicket,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            5,
            RWGBiomes.baseRiverTemperate,
            new TerrainGrasslandHills(70f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.thicket));
        add(
            BOPCBiomes.woodland,
            BiomeCategory.COLD,
            BiomeTier.TEMPERATE,
            10,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.woodland));
    }

    private static void initWarmDry() {
        add(
            BOPCBiomes.chaparral,
            BiomeCategory.HOT,
            BiomeTier.WARM_DRY,
            10,
            RWGBiomes.baseRiverHot,
            new TerrainGrasslandHills(90f, 180f, 13f, 100f, 38f, 260f, 71f),
            new SurfaceGrasslandMix1(
                top(BOPCBiomes.chaparral),
                fill(BOPCBiomes.chaparral),
                Blocks.sand,
                Blocks.stone,
                Blocks.cobblestone,
                26f,
                0.35f));
        add(
            BOPCBiomes.crag,
            BiomeCategory.COLD,
            BiomeTier.WARM_DRY,
            3,
            RWGBiomes.baseRiverHot,
            new TerrainMountainSpikes(),
            mountain(BOPCBiomes.crag, 0.95f));
        addDune(BOPCBiomes.heathland, BiomeCategory.HOT, BiomeTier.WARM_DRY, 10, RWGBiomes.baseRiverOasis, true);
        add(
            BOPCBiomes.mountain,
            BiomeCategory.HOT,
            BiomeTier.WARM_DRY,
            10,
            RWGBiomes.baseRiverHot,
            new TerrainMountainRiver(),
            bopMountainStone(BOPCBiomes.mountain, true));
        add(
            BOPCBiomes.prairie,
            BiomeCategory.HOT,
            BiomeTier.WARM_DRY,
            10,
            RWGBiomes.baseRiverHot,
            new TerrainGrasslandHills(90f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.prairie));
        add(
            BOPCBiomes.steppe,
            BiomeCategory.HOT,
            BiomeTier.WARM_DRY,
            5,
            RWGBiomes.baseRiverHot,
            new TerrainGrasslandHills(70f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.steppe));
    }

    private static void initWet() {
        add(
            BOPCBiomes.bayou,
            BiomeCategory.WET,
            BiomeTier.WET,
            10,
            RWGBiomes.baseRiverWet,
            new TerrainSwampRiver(),
            grass(BOPCBiomes.bayou));
        add(
            BOPCBiomes.deciduousForest,
            BiomeCategory.HOT,
            BiomeTier.WET,
            10,
            RWGBiomes.baseRiverHot,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.deciduousForest));
        add(
            BOPCBiomes.denseForest,
            BiomeCategory.WET,
            BiomeTier.WET,
            7,
            RWGBiomes.baseRiverWet,
            new TerrainGrasslandHills(70f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.denseForest));
        add(
            BOPCBiomes.flowerField,
            BiomeCategory.COLD,
            BiomeTier.WET,
            3,
            RWGBiomes.baseRiverTemperate,
            new TerrainGrasslandHills(40f, 180f, 13f, 100f, 28f, 260f, 70f),
            grass(BOPCBiomes.flowerField));
        add(
            BOPCBiomes.fungiForest,
            BiomeCategory.WET,
            BiomeTier.WET,
            3,
            RWGBiomes.baseRiverWet,
            new TerrainSwampMountain(135f, 300f),
            mountain(BOPCBiomes.fungiForest, 0.95f));
        add(
            BOPCBiomes.jadeCliffs,
            BiomeCategory.HOT,
            BiomeTier.WET,
            3,
            RWGBiomes.baseRiverHot,
            new TerrainHilly(230f, 120f, 0f),
            mountain(BOPCBiomes.jadeCliffs, 0.95f));
        add(
            BOPCBiomes.lavenderFields,
            BiomeCategory.COLD,
            BiomeTier.WET,
            3,
            RWGBiomes.baseRiverTemperate,
            new TerrainMountainSpikes(),
            mountain(BOPCBiomes.lavenderFields, 1.2f));
        add(
            BOPCBiomes.lushSwamp,
            BiomeCategory.WET,
            BiomeTier.WET,
            10,
            RWGBiomes.baseRiverWet,
            new TerrainSwampRiver(),
            grass(BOPCBiomes.lushSwamp));
        add(
            BOPCBiomes.mangrove,
            BiomeCategory.WET,
            BiomeTier.WET,
            5,
            RWGBiomes.baseRiverWet,
            new TerrainSwampRiver(),
            grass(BOPCBiomes.mangrove));
        add(
            BOPCBiomes.originValley,
            BiomeCategory.COLD,
            BiomeTier.WET,
            1,
            RWGBiomes.baseRiverTemperate,
            new TerrainHighland(10f, 80f, 68f, 200f),
            grass(BOPCBiomes.originValley));
        add(
            BOPCBiomes.quagmire,
            BiomeCategory.WET,
            BiomeTier.WET,
            5,
            RWGBiomes.baseRiverWet,
            new TerrainMarsh(),
            new SurfaceMarshFix(top(BOPCBiomes.quagmire), fill(BOPCBiomes.quagmire), Blocks.stone, Blocks.cobblestone));
        add(
            BOPCBiomes.rainforest,
            BiomeCategory.WET,
            BiomeTier.WET,
            7,
            RWGBiomes.baseRiverWet,
            new TerrainSwampMountain(120f, 300f),
            mountain(BOPCBiomes.rainforest, 1.3f));
        add(
            BOPCBiomes.redwoodForest,
            BiomeCategory.COLD,
            BiomeTier.WET,
            5,
            RWGBiomes.baseRiverTemperate,
            new TerrainGrasslandHills(80f, 180f, 13f, 100f, 38f, 260f, 71f),
            mountain(BOPCBiomes.redwoodForest, 0.4f));
        add(
            BOPCBiomes.sludgepit,
            BiomeCategory.WET,
            BiomeTier.WET,
            5,
            RWGBiomes.baseRiverWet,
            new TerrainMarsh(),
            grass(BOPCBiomes.sludgepit));
        add(
            BOPCBiomes.wetland,
            BiomeCategory.WET,
            BiomeTier.WET,
            7,
            RWGBiomes.baseRiverWet,
            new TerrainMarsh(),
            grass(BOPCBiomes.wetland));
    }

    private static void initHot() {
        add(
            BOPCBiomes.brushland,
            BiomeCategory.HOT,
            BiomeTier.HOT,
            10,
            RWGBiomes.baseRiverHot,
            new TerrainGrasslandHills(90f, 180f, 13f, 100f, 38f, 260f, 71f),
            new SurfaceGrasslandMix1(
                top(BOPCBiomes.brushland),
                fill(BOPCBiomes.brushland),
                Blocks.sand,
                Blocks.stone,
                Blocks.cobblestone,
                13f,
                0.27f));
        add(
            BOPCBiomes.canyon,
            BiomeCategory.HOT,
            BiomeTier.HOT,
            5,
            RWGBiomes.baseRiverHot,
            new TerrainCanyon(true, 35f, 160f, 60f, 40f, 69f),
            new SurfaceCanyon(top(BOPCBiomes.canyon), fill(BOPCBiomes.canyon), (byte) 0, 0));
        add(
            BOPCBiomes.lushDesert,
            BiomeCategory.HOT,
            BiomeTier.HOT,
            5,
            RWGBiomes.baseRiverHot,
            new TerrainGrasslandHills(90f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.lushDesert));
        addDune(BOPCBiomes.outback, BiomeCategory.HOT, BiomeTier.HOT, 7, RWGBiomes.baseRiverOasis, false);
        add(
            BOPCBiomes.volcano,
            BiomeCategory.HOT,
            BiomeTier.HOT,
            5,
            RWGBiomes.baseRiverHot,
            new TerrainMountainSpikes(),
            bopMountainStone(BOPCBiomes.volcano, false));
        add(
            BOPCBiomes.wasteland,
            BiomeCategory.HOT,
            BiomeTier.HOT,
            3,
            RWGBiomes.baseRiverOasis,
            new TerrainHighland(10f, 80f, 68f, 200f),
            grass(BOPCBiomes.wasteland));
        addDune(BOPCBiomes.xericShrubland, BiomeCategory.HOT, BiomeTier.HOT, 5, RWGBiomes.baseRiverOasis, true);
        add(
            BOPCBiomes.canyonRavine,
            BiomeCategory.HOT,
            BiomeTier.HOT,
            5,
            RWGBiomes.baseRiverHot,
            new TerrainCanyon(true, 35f, 140f, 50f, 35f, 69f),
            new SurfaceCanyon(top(BOPCBiomes.canyonRavine), fill(BOPCBiomes.canyonRavine), (byte) 0, 0));
        add(
            BOPCBiomes.scrubland,
            BiomeCategory.HOT,
            BiomeTier.HOT,
            5,
            RWGBiomes.baseRiverHot,
            new TerrainGrasslandHills(70f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.scrubland));
    }

    private static void initHotHumid() {
        add(
            BOPCBiomes.bambooForest,
            BiomeCategory.WET,
            BiomeTier.HOT_HUMID,
            5,
            RWGBiomes.baseRiverWet,
            new TerrainSwampMountain(135f, 300f),
            mountain(BOPCBiomes.bambooForest, 0.95f));
        add(
            BOPCBiomes.eucalyptusForest,
            BiomeCategory.HOT,
            BiomeTier.HOT_HUMID,
            7,
            RWGBiomes.baseRiverWet,
            new TerrainHilly(230f, 120f, 0f),
            mountain(BOPCBiomes.eucalyptusForest, 0.95f));
        add(
            BOPCBiomes.tropicalRainforest,
            BiomeCategory.WET,
            BiomeTier.HOT_HUMID,
            5,
            RWGBiomes.baseRiverWet,
            new TerrainHighland(0f, 140f, 68f, 200f),
            grass(BOPCBiomes.tropicalRainforest));
        add(
            BOPCBiomes.tropics,
            BiomeCategory.HOT,
            BiomeTier.HOT_HUMID,
            5,
            RWGBiomes.baseRiverWet,
            new TerrainGrasslandHills(90f, 180f, 13f, 100f, 38f, 260f, 71f),
            grass(BOPCBiomes.tropics));
        addDune(BOPCBiomes.oasis, BiomeCategory.HOT, BiomeTier.HOT_HUMID, 5, RWGBiomes.baseRiverOasis, true);
    }

    private static void initWater() {
        if (BOPCBiomes.coralReef != null) {
            RwgWccCompat
                .registerSupportOcean(BOPCBiomes.coralReef, false, 1, 3, descriptorWeight(5), placementScale(5));
        }
        if (BOPCBiomes.kelpForest != null) {
            RwgWccCompat
                .registerSupportOcean(BOPCBiomes.kelpForest, false, 1, 3, descriptorWeight(5), placementScale(5));
            RwgWccCompat
                .registerSupportOcean(BOPCBiomes.kelpForest, true, 1, 3, descriptorWeight(5), placementScale(5));
        }
        if (BOPCBiomes.lushRiver != null) {
            RwgWccCompat
                .registerSupportRiver(BOPCBiomes.lushRiver, 1, 3, -1.0F, 1.0F, descriptorWeight(4), placementScale(4));
        }
        if (BOPCBiomes.dryRiver != null) {
            RwgWccCompat
                .registerSupportRiver(BOPCBiomes.dryRiver, 2, 4, -1.0F, 0.10F, descriptorWeight(4), placementScale(4));
        }
    }

    private static void add(BiomeGenBase biome, BiomeCategory legacyCategory, BiomeTier tier, int bopWeight,
        BiomeGenBase riverBiome, TerrainBase terrain, SurfaceBase surface) {
        if (biome == null) {
            return;
        }
        RealisticBiomeSupport profile = new RealisticBiomeSupport(biome, riverBiome, terrain, surface);
        Support.addBiome(profile, legacyCategory, tier, descriptorWeight(bopWeight), placementScale(bopWeight));
    }

    private static void addDune(BiomeGenBase biome, BiomeCategory legacyCategory, BiomeTier tier, int bopWeight,
        BiomeGenBase riverBiome, boolean oasis) {
        if (biome == null) {
            return;
        }
        RealisticBiomeSupport profile = new RealisticBiomeSupport(
            biome,
            riverBiome,
            new TerrainDuneValley(300f),
            new SurfaceBase[] { new SurfaceDuneValley(top(biome), fill(biome), 300f, false, oasis),
                new SurfaceRiverOasis(), },
            new EditBase[] { new EditRiverOasis() });
        Support.addBiome(profile, legacyCategory, tier, descriptorWeight(bopWeight), placementScale(bopWeight));
    }

    private static float descriptorWeight(int bopWeight) {
        int clamped = Math.max(1, Math.min(10, bopWeight));
        return 0.10F + clamped * 0.055F;
    }

    private static float placementScale(int bopWeight) {
        if (bopWeight <= 3) {
            return 0.65F;
        }
        if (bopWeight <= 5) {
            return 0.8F;
        }
        return 1.0F;
    }

    private static Block top(BiomeGenBase biome) {
        return biome != null && biome.topBlock != null ? biome.topBlock : Blocks.grass;
    }

    private static Block fill(BiomeGenBase biome) {
        return biome != null && biome.fillerBlock != null ? biome.fillerBlock : Blocks.dirt;
    }

    private static SurfaceBase grass(BiomeGenBase biome) {
        return new SurfaceGrassland(top(biome), fill(biome), Blocks.stone, Blocks.cobblestone);
    }

    private static SurfaceBase mountain(BiomeGenBase biome, float minCliff) {
        return new SurfaceMountainStone(top(biome), fill(biome), false, null, minCliff);
    }

    private static SurfaceBase mountainSnow(BiomeGenBase biome) {
        return new SurfaceMountainSnow(top(biome), fill(biome), false, null, 0.45f);
    }

    private static SurfaceBase bopMountainSnow(BiomeGenBase biome, boolean beach) {
        return new SurfaceMountainSnow(
            top(biome),
            fill(biome),
            beach,
            Blocks.sand,
            0.45f,
            1.5f,
            60f,
            65f,
            0.4f,
            130f,
            50f,
            1.5f);
    }

    private static SurfaceBase bopMountainStone(BiomeGenBase biome, boolean beach) {
        return new SurfaceMountainStone(top(biome), fill(biome), beach, Blocks.sand, 0.75f);
    }

    private static SurfaceBase polar(BiomeGenBase biome) {
        return new SurfacePolar(top(biome), fill(biome));
    }
}
