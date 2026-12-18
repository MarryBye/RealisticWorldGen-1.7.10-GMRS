package com.marrybye.rwg.client;

import com.marrybye.configui.api.ConfigCategory;
import com.marrybye.configui.api.ConfigScreenBuilder;
import com.marrybye.configui.api.ConfigScreenProvider;
import com.marrybye.configui.ui.UiIcons;

import rwg.RWG;
import rwg.config.ConfigRWG;

public class RwgConfigProvider implements ConfigScreenProvider {

    private static final String[] BIOME_KEYS = { "iceRiver", "coldRiver", "temperateRiver", "hotRiver", "wetRiver",
        "riverOasis", "iceOcean", "coldOcean", "temperateOcean", "hotOcean", "wetOcean", "oceanOasis", "snowDesert",
        "snowForest", "coldPlains", "coldForest", "hotPlains", "hotForest", "hotDesert", "plains", "tropicalIsland",
        "redwood", "jungle", "oasis", "temperateForest" };

    @Override
    public String getModId() {
        return RWG.MODID;
    }

    @Override
    public String getTitleKey() {
        return "config.rwg.title";
    }

    @Override
    public void build(ConfigScreenBuilder builder) {
        ConfigCategory world = builder.category("world", "config.rwg.category.world", UiIcons.MAP);
        builder.bool(
            world,
            "config.rwg.enableIslandWorld",
            "config.rwg.enableIslandWorld.tooltip",
            () -> ConfigRWG.enableIslandWorld,
            value -> ConfigRWG.enableIslandWorld = value,
            true);
        builder.integer(
            world,
            "config.rwg.continentSize",
            "config.rwg.continentSize.tooltip",
            () -> ConfigRWG.continentSize,
            value -> ConfigRWG.continentSize = value,
            1200,
            400,
            8000,
            100);
        builder.integer(
            world,
            "config.rwg.landCoverage",
            "config.rwg.landCoverage.tooltip",
            () -> ConfigRWG.landCoverage,
            value -> ConfigRWG.landCoverage = value,
            36,
            5,
            90,
            1);
        builder.integer(
            world,
            "config.rwg.islandSize",
            "config.rwg.islandSize.tooltip",
            () -> ConfigRWG.islandSize,
            value -> ConfigRWG.islandSize = value,
            120,
            0,
            2000,
            20);
        builder.integer(
            world,
            "config.rwg.islandSizeScale",
            "config.rwg.islandSizeScale.tooltip",
            () -> ConfigRWG.islandSizeScale,
            value -> ConfigRWG.islandSizeScale = value,
            100,
            25,
            300,
            5);
        builder.integer(
            world,
            "config.rwg.islandDistance",
            "config.rwg.islandDistance.tooltip",
            () -> ConfigRWG.islandDistance,
            value -> ConfigRWG.islandDistance = value,
            1600,
            300,
            8000,
            50);
        builder.integer(
            world,
            "config.rwg.islandDensity",
            "config.rwg.islandDensity.tooltip",
            () -> ConfigRWG.islandDensity,
            value -> ConfigRWG.islandDensity = value,
            25,
            0,
            100,
            5);
        builder.integer(
            world,
            "config.rwg.islandSizeVariation",
            "config.rwg.islandSizeVariation.tooltip",
            () -> ConfigRWG.islandSizeVariation,
            value -> ConfigRWG.islandSizeVariation = value,
            60,
            0,
            100,
            5);
        builder.integer(
            world,
            "config.rwg.islandBiomeCount",
            "config.rwg.islandBiomeCount.tooltip",
            () -> ConfigRWG.islandBiomeCount,
            value -> ConfigRWG.islandBiomeCount = value,
            3,
            1,
            3,
            1);
        builder.integer(
            world,
            "config.rwg.smallIslandBiomeCount",
            "config.rwg.smallIslandBiomeCount.tooltip",
            () -> ConfigRWG.smallIslandBiomeCount,
            value -> ConfigRWG.smallIslandBiomeCount = value,
            1,
            1,
            3,
            1);
        builder.integer(
            world,
            "config.rwg.smallIslandDensity",
            "config.rwg.smallIslandDensity.tooltip",
            () -> ConfigRWG.smallIslandDensity,
            value -> ConfigRWG.smallIslandDensity = value,
            65,
            0,
            100,
            5);
        builder.integer(
            world,
            "config.rwg.coastWidth",
            "config.rwg.coastWidth.tooltip",
            () -> ConfigRWG.coastWidth,
            value -> ConfigRWG.coastWidth = value,
            40,
            8,
            256,
            4);
        builder.integer(
            world,
            "config.rwg.oceanDepth",
            "config.rwg.oceanDepth.tooltip",
            () -> ConfigRWG.oceanDepth,
            value -> ConfigRWG.oceanDepth = value,
            26,
            8,
            60,
            1);
        builder.integer(
            world,
            "config.rwg.oceanClimateVariation",
            "config.rwg.oceanClimateVariation.tooltip",
            () -> ConfigRWG.oceanClimateVariation,
            value -> ConfigRWG.oceanClimateVariation = value,
            25,
            0,
            100,
            5);
        builder.integer(
            world,
            "config.rwg.seaLevel",
            "config.rwg.seaLevel.tooltip",
            () -> ConfigRWG.seaLevel,
            value -> ConfigRWG.seaLevel = value,
            63,
            40,
            100,
            1);

        ConfigCategory generation = builder
            .category("generation", "config.rwg.category.generation", UiIcons.DIAMOND_ORE);
        builder.bool(
            generation,
            "config.rwg.generateMineshafts",
            "config.rwg.generateMineshafts.tooltip",
            () -> ConfigRWG.generateMineshafts,
            value -> ConfigRWG.generateMineshafts = value,
            true);
        builder.bool(
            generation,
            "config.rwg.generateVillages",
            "config.rwg.generateVillages.tooltip",
            () -> ConfigRWG.generateVillages,
            value -> ConfigRWG.generateVillages = value,
            true);
        builder.bool(
            generation,
            "config.rwg.generateUndergroundLakes",
            "config.rwg.generateUndergroundLakes.tooltip",
            () -> ConfigRWG.generateUndergroundLakes,
            value -> ConfigRWG.generateUndergroundLakes = value,
            true);
        builder.bool(
            generation,
            "config.rwg.generateUndergroundLavaLakes",
            "config.rwg.generateUndergroundLavaLakes.tooltip",
            () -> ConfigRWG.generateUndergroundLavaLakes,
            value -> ConfigRWG.generateUndergroundLavaLakes = value,
            true);
        builder.bool(
            generation,
            "config.rwg.generateEmeralds",
            "config.rwg.generateEmeralds.tooltip",
            () -> ConfigRWG.generateEmeralds,
            value -> ConfigRWG.generateEmeralds = value,
            true);
        builder.bool(
            generation,
            "config.rwg.enableCobblestoneBoulders",
            "config.rwg.enableCobblestoneBoulders.tooltip",
            () -> ConfigRWG.enableCobblestoneBoulders,
            value -> ConfigRWG.enableCobblestoneBoulders = value,
            true);
        builder.bool(
            generation,
            "config.rwg.generateLargeThaumcraftBiomes",
            "config.rwg.generateLargeThaumcraftBiomes.tooltip",
            () -> ConfigRWG.generateLargeThaumcraftBiomes,
            value -> ConfigRWG.generateLargeThaumcraftBiomes = value,
            false);
        builder.bool(
            generation,
            "config.rwg.fixedBiomeListsForNewWorlds",
            "config.rwg.fixedBiomeListsForNewWorlds.tooltip",
            () -> ConfigRWG.fixedBiomeListsForNewWorlds,
            value -> ConfigRWG.fixedBiomeListsForNewWorlds = value,
            true);

        ConfigCategory compat = builder.category("compat", "config.rwg.category.compat", UiIcons.COMPASS);
        builder.bool(
            compat,
            "config.rwg.snowfallCompat",
            "config.rwg.snowfallCompat.tooltip",
            () -> ConfigRWG.snowfallCompat,
            value -> ConfigRWG.snowfallCompat = value,
            true);
        builder.bool(
            compat,
            "config.rwg.neorismCompat",
            "config.rwg.neorismCompat.tooltip",
            () -> ConfigRWG.neorismCompat,
            value -> ConfigRWG.neorismCompat = value,
            true);
        builder.bool(
            compat,
            "config.rwg.aquaCompat",
            "config.rwg.aquaCompat.tooltip",
            () -> ConfigRWG.aquaCompat,
            value -> ConfigRWG.aquaCompat = value,
            true);
        builder.bool(
            compat,
            "config.rwg.immersiveCavegenCompat",
            "config.rwg.immersiveCavegenCompat.tooltip",
            () -> ConfigRWG.immersiveCavegenCompat,
            value -> ConfigRWG.immersiveCavegenCompat = value,
            true);

        ConfigCategory biomes = builder.category("biomes", "config.rwg.category.biomes", UiIcons.GRASS);
        for (int i = 0; i < BIOME_KEYS.length; i++) {
            final int index = i;
            builder.integer(
                biomes,
                "config.rwg.biome." + BIOME_KEYS[i],
                "config.rwg.biome.tooltip",
                () -> ConfigRWG.biomeIDs[index],
                value -> ConfigRWG.biomeIDs[index] = value,
                200 + i,
                40,
                255,
                1);
        }

        builder.bool(
            world,
            "config.rwg.debugLogging",
            "config.rwg.debugLogging.tooltip",
            () -> ConfigRWG.debugLogging,
            value -> ConfigRWG.debugLogging = value,
            false);

        builder.onSave(ConfigRWG::save);
    }
}
