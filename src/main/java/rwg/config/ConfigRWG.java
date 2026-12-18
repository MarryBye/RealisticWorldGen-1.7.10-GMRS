package rwg.config;

import net.minecraftforge.common.config.Configuration;

import cpw.mods.fml.common.event.FMLPreInitializationEvent;

public class ConfigRWG {

    public static Configuration config;
    public static int[] biomeIDs = new int[25];

    public static boolean generateEmeralds = true;
    public static boolean enableCobblestoneBoulders = true;
    public static boolean generateMineshafts = true;
    public static boolean generateVillages = true;
    public static boolean generateUndergroundLakes = true;
    public static boolean generateUndergroundLavaLakes = true;
    public static boolean generateLargeThaumcraftBiomes = false;
    public static boolean fixedBiomeListsForNewWorlds = true;
    public static boolean debugLogging = false;

    // Island and ocean world generation.
    public static boolean enableIslandWorld = true;
    public static int continentSize = 1200;
    public static int islandSize = 120;
    public static int islandSizeScale = 100;
    public static int islandDistance = 1600;
    public static int islandDensity = 25;
    public static int islandSizeVariation = 60;
    public static int islandBiomeCount = 3;
    public static int smallIslandDensity = 65;
    public static int smallIslandBiomeCount = 1;
    public static int landCoverage = 36;
    public static int coastWidth = 40;
    public static int oceanDepth = 26;
    public static int oceanClimateVariation = 25;
    public static int seaLevel = 63;
    public static boolean snowfallCompat = true;
    public static boolean neorismCompat = true;
    public static boolean aquaCompat = true;
    public static boolean immersiveCavegenCompat = true;

    public static void init(FMLPreInitializationEvent event) {
        config = new Configuration(event.getSuggestedConfigurationFile());
        for (int c = 0; c < biomeIDs.length; c++) {
            biomeIDs[c] = 200 + c;
        }

        try {
            config.load();
            renameOldProperties();
            biomeIDs[0] = config.get("biome ids", "00 Ice River", 200, "Ice River")
                .getInt();
            biomeIDs[1] = config.get("biome ids", "01 Cold River", 201, "Cold River")
                .getInt();
            biomeIDs[2] = config.get("biome ids", "02 Temperate River", 202, "Temperate River")
                .getInt();
            biomeIDs[3] = config.get("biome ids", "03 Hot River", 203, "Hot River")
                .getInt();
            biomeIDs[4] = config.get("biome ids", "04 Wet River", 204, "Wet River")
                .getInt();
            biomeIDs[5] = config.get("biome ids", "05 River Oasis", 205, "River Oasis")
                .getInt();
            biomeIDs[6] = config.get("biome ids", "06 Ice Ocean", 206, "Ice Ocean")
                .getInt();
            biomeIDs[7] = config.get("biome ids", "07 Cold Ocean", 207, "Cold Ocean")
                .getInt();
            biomeIDs[8] = config.get("biome ids", "08 Temperate Ocean", 208, "Temperate Ocean")
                .getInt();
            biomeIDs[9] = config.get("biome ids", "09 Hot Ocean", 209, "Hot Ocean")
                .getInt();
            biomeIDs[10] = config.get("biome ids", "10 Wet Ocean", 210, "Wet Ocean")
                .getInt();
            biomeIDs[11] = config.get("biome ids", "11 Ocean Oasis", 211, "Ocean Oasis")
                .getInt();
            biomeIDs[12] = config.get("biome ids", "12 Snow Desert", 212, "Snow Desert")
                .getInt();
            biomeIDs[13] = config.get("biome ids", "13 Snow Forest", 213, "Snow Forest")
                .getInt();
            biomeIDs[14] = config.get("biome ids", "14 Cold Plains", 214, "Cold Plains")
                .getInt();
            biomeIDs[15] = config.get("biome ids", "15 Cold Forest", 215, "Cold Forest")
                .getInt();
            biomeIDs[16] = config.get("biome ids", "16 Hot Plains", 216, "Hot Plains")
                .getInt();
            biomeIDs[17] = config.get("biome ids", "17 Hot Forest", 217, "Hot Forest")
                .getInt();
            biomeIDs[18] = config.get("biome ids", "18 Hot Desert", 218, "Hot Desert")
                .getInt();
            biomeIDs[19] = config.get("biome ids", "19 Plains (RWG)", 219, "Plains")
                .getInt();
            biomeIDs[20] = config.get("biome ids", "20 Tropical Island", 220, "Tropical Island")
                .getInt();
            biomeIDs[21] = config.get("biome ids", "21 Redwood", 221, "Redwood")
                .getInt();
            biomeIDs[22] = config.get("biome ids", "22 Jungle (RWG)", 222, "Jungle")
                .getInt();
            biomeIDs[23] = config.get("biome ids", "23 Oasis", 223, "Oasis")
                .getInt();
            biomeIDs[24] = config.get("biome ids", "24 Temperate Forest", 224, "Temperate Forest")
                .getInt();

            generateEmeralds = config.getBoolean("Generate Emeralds", "Settings", true, "");
            enableCobblestoneBoulders = config.getBoolean("Enable Cobblestone Boulders", "Settings", true, "");
            generateMineshafts = config.getBoolean("Generate Mineshafts", "Settings", true, "");
            generateVillages = config.getBoolean("Generate Villages", "Settings", true, "");
            generateUndergroundLakes = config.getBoolean("Generate Underground Lakes", "Settings", true, "");
            generateUndergroundLavaLakes = config.getBoolean("Generate Underground Lava Lakes", "Settings", true, "");
            generateLargeThaumcraftBiomes = config
                .getBoolean("Generate large Thaumcraft biomes", "Settings", false, "");
            fixedBiomeListsForNewWorlds = config.getBoolean(
                "Use fixed biome lists for new worlds",
                "Settings",
                true,
                "Only applies when a world is created. Existing worlds keep the biome lists they were generated with.");
            debugLogging = config
                .getBoolean("Debug logging", "Settings", false, "Enable diagnostic log messages (off by default).");

            enableIslandWorld = config.getBoolean(
                "Enable island world",
                "Islands",
                true,
                "Water around land instead of land around water. Off restores the original RWG land world.");
            continentSize = config.getInt(
                "Continent size",
                "Islands",
                1200,
                400,
                8000,
                "Approximate width of a continent in blocks. Larger values make fewer, wider landmasses.");
            islandSize = config.getInt(
                "Island size",
                "Islands",
                120,
                0,
                2000,
                "Approximate diameter of an island in blocks. 0 disables main islands.");
            islandSizeScale = config.getInt(
                "Island size scale",
                "Islands",
                100,
                25,
                300,
                "Scales all main islands relative to Island size. 50 makes them half size, 200 double size.");
            islandDistance = config.getInt(
                "Island spacing",
                "Islands",
                1600,
                300,
                8000,
                "Average distance between main island centers in blocks. Larger values leave more open ocean between islands.");
            islandDensity = config.getInt(
                "Island density",
                "Islands",
                25,
                0,
                100,
                "Percentage of main island grid cells that actually contain an island.");
            islandSizeVariation = config.getInt(
                "Island size variation",
                "Islands",
                60,
                0,
                100,
                "How much island diameters vary around the base size. 0 makes every island the same size.");
            islandBiomeCount = config.getInt(
                "Island biomes",
                "Islands",
                3,
                1,
                3,
                "Maximum total number of biomes on each main island, including its coast ring (1-3).");
            smallIslandBiomeCount = config.getInt(
                "Small island biomes",
                "Islands",
                1,
                1,
                3,
                "Maximum total number of biomes on each tiny open-ocean island (1-3). The default is 1.");
            smallIslandDensity = config.getInt(
                "Small island frequency",
                "Islands",
                65,
                0,
                100,
                "Percentage of tiny-island grid cells that contain an islet in open ocean between continents. 0 disables tiny islands.");
            landCoverage = config.getInt(
                "Land coverage",
                "Islands",
                36,
                5,
                90,
                "Approximate percentage of the world covered by continents before small islands are added.");
            coastWidth = config
                .getInt("Coast width", "Islands", 40, 8, 256, "Width of the beach and shallow coast band in blocks.");
            oceanDepth = config
                .getInt("Ocean depth", "Islands", 26, 8, 60, "Depth of deep ocean below sea level in blocks.");
            oceanClimateVariation = config.getInt(
                "Ocean climate variation",
                "Islands",
                25,
                0,
                100,
                "Scales climate zone frequency from vanilla 26.4 size (0) up to 2x smaller patches (100). Shared across oceans and land.");
            seaLevel = config
                .getInt("Sea level", "Islands", 63, 40, 100, "Water surface height. 63 is the vanilla sea level.");
            snowfallCompat = config.getBoolean(
                "Snowfall compatibility",
                "Compatibility",
                true,
                "Let Snowfall own absolute winter snow and ice instead of adding a second snow pass.");
            neorismCompat = config.getBoolean(
                "Neorism compatibility",
                "Compatibility",
                true,
                "Generate the Neorism Vampire Forest as a cold-band RWG land biome when Neorism is installed.");
            aquaCompat = config.getBoolean(
                "Aqua Acrobatics compatibility",
                "Compatibility",
                true,
                "Use Aqua Acrobatics 26.4 ocean and river biomes (Ocean, Deep Ocean, warm, lukewarm, cold, frozen and deep variants, River, Frozen River) instead of RWG/vanilla water biomes.");
            immersiveCavegenCompat = config.getBoolean(
                "Immersive Cavegen compatibility",
                "Compatibility",
                true,
                "Adapt RWG biome cave styles to Immersive Cavegen when it is installed. Original caves remain when it is absent.");

        } catch (Exception e) {
            for (int c = 0; c < biomeIDs.length; c++) {
                biomeIDs[c] = 200 + c;
            }
        } finally {
            if (config.hasChanged()) {
                config.save();
            }
        }
    }

    public static void save() {
        if (config == null) {
            return;
        }
        config.get("Settings", "Generate Emeralds", true)
            .set(generateEmeralds);
        config.get("Settings", "Enable Cobblestone Boulders", true)
            .set(enableCobblestoneBoulders);
        config.get("Settings", "Generate Mineshafts", true)
            .set(generateMineshafts);
        config.get("Settings", "Generate Villages", true)
            .set(generateVillages);
        config.get("Settings", "Generate Underground Lakes", true)
            .set(generateUndergroundLakes);
        config.get("Settings", "Generate Underground Lava Lakes", true)
            .set(generateUndergroundLavaLakes);
        config.get("Settings", "Generate large Thaumcraft biomes", false)
            .set(generateLargeThaumcraftBiomes);
        config.get("Settings", "Use fixed biome lists for new worlds", true)
            .set(fixedBiomeListsForNewWorlds);
        config.get("Settings", "Debug logging", false)
            .set(debugLogging);
        config.get("Islands", "Enable island world", true)
            .set(enableIslandWorld);
        config.get("Islands", "Continent size", 1200)
            .set(continentSize);
        config.get("Islands", "Island size", 120)
            .set(islandSize);
        config.get("Islands", "Island size scale", 100)
            .set(islandSizeScale);
        config.get("Islands", "Island spacing", 1600)
            .set(islandDistance);
        config.get("Islands", "Island density", 25)
            .set(islandDensity);
        config.get("Islands", "Island size variation", 60)
            .set(islandSizeVariation);
        config.get("Islands", "Island biomes", 3)
            .set(islandBiomeCount);
        config.get("Islands", "Small island biomes", 1)
            .set(smallIslandBiomeCount);
        config.get("Islands", "Small island frequency", 65)
            .set(smallIslandDensity);
        config.get("Islands", "Land coverage", 36)
            .set(landCoverage);
        config.get("Islands", "Coast width", 40)
            .set(coastWidth);
        config.get("Islands", "Ocean depth", 26)
            .set(oceanDepth);
        config.get("Islands", "Ocean climate variation", 25)
            .set(oceanClimateVariation);
        config.get("Islands", "Sea level", 63)
            .set(seaLevel);
        config.get("Compatibility", "Snowfall compatibility", true)
            .set(snowfallCompat);
        config.get("Compatibility", "Neorism compatibility", true)
            .set(neorismCompat);
        config.get("Compatibility", "Aqua Acrobatics compatibility", true)
            .set(aquaCompat);
        config.get("Compatibility", "Immersive Cavegen compatibility", true)
            .set(immersiveCavegenCompat);
        for (int i = 0; i < biomeIDs.length; i++) {
            String key = String.format("%02d %s", i, BIOME_NAMES[i]);
            config.get("biome ids", key, 200 + i)
                .set(biomeIDs[i]);
        }
        if (config.hasChanged()) {
            config.save();
        }
    }

    private static final String[] BIOME_NAMES = { "Ice River", "Cold River", "Temperate River", "Hot River",
        "Wet River", "River Oasis", "Ice Ocean", "Cold Ocean", "Temperate Ocean", "Hot Ocean", "Wet Ocean",
        "Ocean Oasis", "Snow Desert", "Snow Forest", "Cold Plains", "Cold Forest", "Hot Plains", "Hot Forest",
        "Hot Desert", "Plains (RWG)", "Tropical Island", "Redwood", "Jungle (RWG)", "Oasis", "Temperate Forest" };

    private static void renameOldProperties() {
        config.renameProperty("biome ids", "00 rwg_riverIce", "00 Ice River");
        config.renameProperty("biome ids", "01 rwg_riverCold", "01 Cold River");
        config.renameProperty("biome ids", "02 rwg_riverTemperate", "02 Temperate River");
        config.renameProperty("biome ids", "03 rwg_riverHot", "03 Hot River");
        config.renameProperty("biome ids", "04 rwg_riverWet", "04 Wet River");
        config.renameProperty("biome ids", "05 rwg_riverOasis", "05 River Oasis");
        config.renameProperty("biome ids", "06 rwg_oceanIce", "06 Ice Ocean");
        config.renameProperty("biome ids", "07 rwg_oceanCold", "07 Cold Ocean");
        config.renameProperty("biome ids", "08 rwg_oceanTemperate", "08 Temperate Ocean");
        config.renameProperty("biome ids", "09 rwg_oceanHot", "09 Hot Ocean");
        config.renameProperty("biome ids", "10 rwg_oceanWet", "10 Wet Ocean");
        config.renameProperty("biome ids", "11 rwg_oceanOasis", "11 Ocean Oasis");
        config.renameProperty("biome ids", "12 rwg_snowDesert", "12 Snow Desert");
        config.renameProperty("biome ids", "13 rwg_snowForest", "13 Snow Forest");
        config.renameProperty("biome ids", "14 rwg_coldPlains", "14 Cold Plains");
        config.renameProperty("biome ids", "15 rwg_coldForest", "15 Cold Forest");
        config.renameProperty("biome ids", "16 rwg_hotPlains", "16 Hot Plains");
        config.renameProperty("biome ids", "17 rwg_hotForest", "17 Hot Forest");
        config.renameProperty("biome ids", "18 rwg_hotDesert", "18 Hot Desert");
        config.renameProperty("biome ids", "19 rwg_plains", "19 Plains (RWG)");
        config.renameProperty("biome ids", "20 rwg_tropical", "20 Tropical Island");
        config.renameProperty("biome ids", "21 rwg_redwood", "21 Redwood");
        config.renameProperty("biome ids", "22 rwg_jungle", "22 Jungle (RWG)");
        config.renameProperty("biome ids", "23 rwg_oasis", "23 Oasis");
        config.renameProperty("biome ids", "24 rwg_temperateForest", "24 Temperate Forest");
    }
}
