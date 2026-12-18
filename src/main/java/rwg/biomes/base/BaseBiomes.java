package rwg.biomes.base;

import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeDictionary.Type;
import net.minecraftforge.common.BiomeManager;

import com.marrybye.rwg.compat.AquaCompat;

import rwg.RWG;
import rwg.api.RWGBiomes;
import rwg.config.ConfigRWG;

public class BaseBiomes {

    private static int allocateFreeId(int preferred, String name) {
        if (preferred >= 40 && preferred < 256 && BiomeGenBase.getBiome(preferred) == null) {
            return preferred;
        }
        for (int id = 200; id < 256; id++) {
            if (BiomeGenBase.getBiome(id) == null) {
                RWG.LOG
                    .warn("RWG biome '{}' preferred ID {} is already in use; reassigned to {}.", name, preferred, id);
                return id;
            }
        }
        for (int id = 40; id < 200; id++) {
            if (BiomeGenBase.getBiome(id) == null) {
                RWG.LOG
                    .warn("RWG biome '{}' preferred ID {} is already in use; reassigned to {}.", name, preferred, id);
                return id;
            }
        }
        throw new IllegalStateException("No free biome IDs available for RWG biome: " + name);
    }

    public static void load() {
        RWGBiomes.baseRiverIce = new BaseBiomeRiver(allocateFreeId(ConfigRWG.biomeIDs[0], "Ice River"), 0, "Ice River");
        RWGBiomes.baseRiverCold = new BaseBiomeRiver(
            allocateFreeId(ConfigRWG.biomeIDs[1], "Cold River"),
            1,
            "Cold River");
        RWGBiomes.baseRiverTemperate = new BaseBiomeRiver(
            allocateFreeId(ConfigRWG.biomeIDs[2], "Temperate River"),
            2,
            "Temperate River");
        RWGBiomes.baseRiverHot = new BaseBiomeRiver(allocateFreeId(ConfigRWG.biomeIDs[3], "Hot River"), 3, "Hot River");
        RWGBiomes.baseRiverWet = new BaseBiomeRiver(allocateFreeId(ConfigRWG.biomeIDs[4], "Wet River"), 4, "Wet River");
        RWGBiomes.baseRiverOasis = new BaseBiomeRiver(
            allocateFreeId(ConfigRWG.biomeIDs[5], "River Oasis"),
            5,
            "River Oasis");

        RWGBiomes.baseOceanIce = new BaseBiomeOcean(allocateFreeId(ConfigRWG.biomeIDs[6], "Ice Ocean"), 0, "Ice Ocean");
        RWGBiomes.baseOceanCold = new BaseBiomeOcean(
            allocateFreeId(ConfigRWG.biomeIDs[7], "Cold Ocean"),
            1,
            "Cold Ocean");
        RWGBiomes.baseOceanTemperate = new BaseBiomeOcean(
            allocateFreeId(ConfigRWG.biomeIDs[8], "Temperate Ocean"),
            2,
            "Temperate Ocean");
        RWGBiomes.baseOceanHot = new BaseBiomeOcean(allocateFreeId(ConfigRWG.biomeIDs[9], "Hot Ocean"), 3, "Hot Ocean");
        RWGBiomes.baseOceanWet = new BaseBiomeOcean(
            allocateFreeId(ConfigRWG.biomeIDs[10], "Wet Ocean"),
            4,
            "Wet Ocean");
        RWGBiomes.baseOceanOasis = new BaseBiomeOcean(
            allocateFreeId(ConfigRWG.biomeIDs[11], "Ocean Oasis"),
            5,
            "Ocean Oasis");

        RWGBiomes.baseSnowDesert = new BaseBiomeSnowDesert(
            allocateFreeId(ConfigRWG.biomeIDs[12], "Snow Desert"),
            "Snow Desert");
        RWGBiomes.baseSnowForest = new BaseBiomeSnowForest(
            allocateFreeId(ConfigRWG.biomeIDs[13], "Snow Forest"),
            "Snow Forest");
        RWGBiomes.baseColdPlains = new BaseBiomeColdPlains(
            allocateFreeId(ConfigRWG.biomeIDs[14], "Cold Plains"),
            "Cold Plains");
        RWGBiomes.baseColdForest = new BaseBiomeColdForest(
            allocateFreeId(ConfigRWG.biomeIDs[15], "Cold Forest"),
            "Cold Forest");
        RWGBiomes.baseHotPlains = new BaseBiomeHotPlains(
            allocateFreeId(ConfigRWG.biomeIDs[16], "Hot Plains"),
            "Hot Plains");
        RWGBiomes.baseHotForest = new BaseBiomeHotForest(
            allocateFreeId(ConfigRWG.biomeIDs[17], "Hot Forest"),
            "Hot Forest");
        RWGBiomes.baseHotDesert = new BaseBiomeHotDesert(
            allocateFreeId(ConfigRWG.biomeIDs[18], "Hot Desert"),
            "Hot Desert");
        RWGBiomes.basePlains = new BaseBiomePlains(
            allocateFreeId(ConfigRWG.biomeIDs[19], "Plains (RWG)"),
            "Plains (RWG)");
        RWGBiomes.baseTropicalIsland = new BaseBiomeTropicalIsland(
            allocateFreeId(ConfigRWG.biomeIDs[20], "Tropical Island"),
            "Tropical Island");
        RWGBiomes.baseRedwood = new BaseBiomeRedwood(allocateFreeId(ConfigRWG.biomeIDs[21], "Redwood"), "Redwood");
        RWGBiomes.baseJungle = new BaseBiomeJungle(
            allocateFreeId(ConfigRWG.biomeIDs[22], "Jungle (RWG)"),
            "Jungle (RWG)");
        RWGBiomes.baseOasis = new BaseBiomeRiver(allocateFreeId(ConfigRWG.biomeIDs[23], "Oasis"), 5, "Oasis");
        RWGBiomes.baseTemperateForest = new BaseBiomeTemperateForest(
            allocateFreeId(ConfigRWG.biomeIDs[24], "Temperate Forest"),
            "Temperate Forest");

        // RIVER (strictly aquatic + climate tags so mods like Botania, Thaumcraft, and Aqua never confuse them with
        // land biomes). Do not register Type.WATER explicitly: Forge's BiomeDictionary.listSubTags expands it to
        // OCEAN + RIVER, which would mark every river as an ocean and every ocean as a river. WATER remains true for
        // queries because it derives from OCEAN/RIVER.
        BiomeDictionary.registerBiomeType(RWGBiomes.baseRiverIce, Type.RIVER, Type.COLD, Type.SNOWY);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseRiverCold, Type.RIVER, Type.COLD);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseRiverTemperate, Type.RIVER);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseRiverHot, Type.RIVER, Type.HOT);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseRiverWet, Type.RIVER, Type.HOT, Type.WET);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseRiverOasis, Type.RIVER, Type.HOT, Type.WET);

        // OCEAN (strictly aquatic + climate tags, no BEACH/FOREST/JUNGLE/SANDY pollution).
        BiomeDictionary.registerBiomeType(RWGBiomes.baseOceanIce, Type.OCEAN, Type.COLD, Type.SNOWY);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseOceanCold, Type.OCEAN, Type.COLD);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseOceanTemperate, Type.OCEAN);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseOceanHot, Type.OCEAN, Type.HOT);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseOceanWet, Type.OCEAN, Type.WET);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseOceanOasis, Type.OCEAN, Type.HOT);
        // LAND
        BiomeDictionary
            .registerBiomeType(RWGBiomes.baseSnowDesert, Type.COLD, Type.SNOWY, Type.WASTELAND, Type.MOUNTAIN);
        BiomeDictionary
            .registerBiomeType(RWGBiomes.baseSnowForest, Type.COLD, Type.SNOWY, Type.CONIFEROUS, Type.FOREST);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseColdPlains, Type.COLD, Type.WASTELAND, Type.PLAINS);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseColdForest, Type.COLD, Type.CONIFEROUS, Type.FOREST);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseHotPlains, Type.HOT, Type.SAVANNA, Type.PLAINS, Type.SPARSE);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseHotForest, Type.HOT, Type.SAVANNA, Type.FOREST, Type.SPARSE);
        BiomeDictionary
            .registerBiomeType(RWGBiomes.baseHotDesert, Type.HOT, Type.DRY, Type.SANDY, Type.MESA, Type.SPARSE);
        BiomeDictionary.registerBiomeType(RWGBiomes.basePlains, Type.PLAINS);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseTropicalIsland, Type.HOT, Type.WET, Type.JUNGLE);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseRedwood, Type.COLD, Type.CONIFEROUS, Type.FOREST);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseJungle, Type.HOT, Type.WET, Type.JUNGLE, Type.LUSH);
        BiomeDictionary.registerBiomeType(RWGBiomes.baseOasis, Type.HOT, Type.WET, Type.LUSH);
        BiomeDictionary
            .registerBiomeType(RWGBiomes.baseTemperateForest, Type.FOREST, Type.DENSE, Type.HILLS, Type.MOUNTAIN);
    }

    /**
     * Keeps Forge's ocean biome list aligned with the active water-biome owner. Call after {@link AquaCompat#init()}.
     * When the Aqua Acrobatics bridge is active, Aqua's own 26.4 ocean biomes are generated instead of the RWG ones,
     * so the RWG ocean biomes stay out of {@code BiomeManager.oceanBiomes} and structures/spawns never select them.
     */
    public static void syncAquaOceanBiomes() {
        BiomeGenBase[] oceans = { RWGBiomes.baseOceanIce, RWGBiomes.baseOceanCold, RWGBiomes.baseOceanTemperate,
            RWGBiomes.baseOceanHot, RWGBiomes.baseOceanWet, RWGBiomes.baseOceanOasis };
        for (BiomeGenBase ocean : oceans) {
            if (ocean == null) continue;
            if (AquaCompat.isActive()) {
                BiomeManager.oceanBiomes.remove(ocean);
            } else if (!BiomeManager.oceanBiomes.contains(ocean)) {
                BiomeManager.oceanBiomes.add(ocean);
            }
        }
    }
}
