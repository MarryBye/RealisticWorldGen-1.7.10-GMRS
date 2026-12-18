package com.marrybye.rwg.compat;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.BiomeManager;

import cpw.mods.fml.common.Loader;
import rwg.RWG;
import rwg.api.RWGBiomes;
import rwg.biomes.realistic.RealisticBiomeBase;
import rwg.config.ConfigRWG;

/**
 * Soft compatibility layer for Immersive Cavegen (mod id {@code immersivecavegen}).
 *
 * <p>
 * Immersive Cavegen is a closed-source 1.7.10 mod whose coremod transforms the vanilla {@code MapGenCaves} /
 * {@code MapGenRavine} classes and keeps a hardcoded biome-ID table and designer ocean names. RWG reaches it only
 * through reflection and presence checks, so the mod compiles and runs without it:
 * <ul>
 * <li>RWG biome IDs are registered in Immersive Cavegen's cave/ravine biome table: oceans and rivers get the
 * vanilla aquatic safety flag (no tidal-zone carving), while hot plains, forests and deserts get the savanna/mesa
 * cave and ravine flags so large arid cave systems and canyons appear where they fit the climate;</li>
 * <li>RWG and Aqua Acrobatics ocean biome names are added to its flooded-cave biome list, so caves below RWG oceans
 * flood with water below the ocean shelf like the mod's "Deep Ocean" caves;</li>
 * <li>Immersive Cavegen's per-world static cache is reset when a new overworld is created, avoiding stale seed /
 * ocean-average state between worlds in one client session.</li>
 * </ul>
 * RWG base biome BiomeDictionary tags (SNOWY -> FROZEN, SPARSE for hot arid land, JUNGLE/DENSE for jungles and
 * forests, WATER for oceans/rivers) already drive the mod's biome-specific cave decorations (ice caves, fire/lava
 * caves, sand/jungle/water/plain cave decorations) through normal Forge checks, including Neorism/BOP/EBXL support
 * biomes.
 */
public final class ImmersiveCavegenCompat {

    private static final String MOD_ID = "immersivecavegen";
    private static final String PATCHES_CLASS = "net.tclproject.mysteriumlib.asm.fixes.MysteriumPatchesFixesCave";
    private static final String CONFIG_CLASS = "net.tclproject.immersivecavegen.WGConfig";

    private static boolean initialized;
    private static boolean active;
    private static Field secondYLevelListField;
    private static Field isInitializedField;
    private static Field oceanAvgField;
    private static String[] expectedOceanNames = new String[0];

    private ImmersiveCavegenCompat() {}

    public static void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        active = false;
        if (!ConfigRWG.immersiveCavegenCompat || !Loader.isModLoaded(MOD_ID)) {
            return;
        }
        try {
            Class<?> patches = Class.forName(PATCHES_CLASS);
            Field biomeListField = patches.getDeclaredField("biomeList");
            biomeListField.setAccessible(true);
            byte[] biomeFlags = (byte[]) biomeListField.get(null);
            if (biomeFlags != null) {
                applyBiomeFlags(biomeFlags);
            }

            Class<?> config = Class.forName(CONFIG_CLASS);
            secondYLevelListField = config.getDeclaredField("secondYLevelList");
            secondYLevelListField.setAccessible(true);
            isInitializedField = patches.getDeclaredField("isInitialized");
            isInitializedField.setAccessible(true);
            oceanAvgField = patches.getDeclaredField("oceanAvg");
            oceanAvgField.setAccessible(true);

            expectedOceanNames = collectOceanBiomeNames();
            active = true;
            ensureOceanNames();
            RWG.LOG.info("RWG: Immersive Cavegen compatibility enabled (biome cave/ravine flags and ocean flooding).");
        } catch (Throwable t) {
            active = false;
            RWG.LOG.warn("RWG: Immersive Cavegen compatibility layer unavailable; using standard cave generators.", t);
        }
    }

    public static boolean isActive() {
        return active;
    }

    /** Idempotent refresh used after config reloads performed by Immersive Cavegen's own event handlers. */
    public static void ensureApplied() {
        if (!initialized) {
            init();
        }
        if (active) {
            ensureOceanNames();
        }
    }

    /** Resets Immersive Cavegen's static world-bound cache when a fresh overworld chunk provider is created. */
    public static void onWorldInit(World world) {
        if (!active || world == null || world.provider == null || world.provider.dimensionId != 0) {
            return;
        }
        try {
            if (isInitializedField != null) {
                isInitializedField.setBoolean(null, false);
            }
            if (oceanAvgField != null) {
                oceanAvgField.setInt(null, -1);
            }
        } catch (Throwable ignored) {}
    }

    private static void applyBiomeFlags(byte[] flags) {
        // 0x20: vanilla ocean/river/beach flag that prevents carving the tidal band at Y 60..64.
        setFlag(flags, RWGBiomes.baseRiverIce, 0x20);
        setFlag(flags, RWGBiomes.baseRiverCold, 0x20);
        setFlag(flags, RWGBiomes.baseRiverTemperate, 0x20);
        setFlag(flags, RWGBiomes.baseRiverHot, 0x20);
        setFlag(flags, RWGBiomes.baseRiverWet, 0x20);
        setFlag(flags, RWGBiomes.baseRiverOasis, 0x20);
        setFlag(flags, RWGBiomes.baseOceanIce, 0x20);
        setFlag(flags, RWGBiomes.baseOceanCold, 0x20);
        setFlag(flags, RWGBiomes.baseOceanTemperate, 0x20);
        setFlag(flags, RWGBiomes.baseOceanHot, 0x20);
        setFlag(flags, RWGBiomes.baseOceanWet, 0x20);
        setFlag(flags, RWGBiomes.baseOceanOasis, 0x20);

        // 0x06: same savanna-plateau/mesa cave size + ravine flags used by vanilla hot biome IDs 36..39.
        setFlag(flags, RWGBiomes.baseHotPlains, 0x06);
        setFlag(flags, RWGBiomes.baseHotForest, 0x06);
        setFlag(flags, RWGBiomes.baseHotDesert, 0x06);
    }

    private static void setFlag(byte[] flags, BiomeGenBase biome, int value) {
        if (biome == null) {
            return;
        }
        int id = biome.biomeID;
        if (id >= 0 && id < flags.length) {
            flags[id] = (byte) (flags[id] | value);
        }
    }

    private static String[] collectOceanBiomeNames() {
        List<String> names = new ArrayList<String>();
        for (BiomeGenBase biome : RWGBiomes.getAllBaseBiomes()) {
            if (biome != null && BiomeDictionary.isBiomeOfType(biome, BiomeDictionary.Type.OCEAN)) {
                addName(names, biome.biomeName);
            }
        }
        if (AquaCompat.isActive()) {
            for (int band = 0; band < 5; band++) {
                for (int deep = 0; deep < 2; deep++) {
                    RealisticBiomeBase rb = AquaCompat.getOcean(band, deep == 1);
                    if (rb != null && rb.baseBiome != null) {
                        addName(names, rb.baseBiome.biomeName);
                    }
                }
            }
        }
        if (BiomeManager.oceanBiomes != null) {
            for (BiomeGenBase biome : BiomeManager.oceanBiomes) {
                if (biome != null) {
                    addName(names, biome.biomeName);
                }
            }
        }
        return names.toArray(new String[names.size()]);
    }

    private static void addName(List<String> names, String name) {
        if (name == null || name.isEmpty()) {
            return;
        }
        for (int i = 0; i < names.size(); i++) {
            if (names.get(i)
                .equalsIgnoreCase(name)) {
                return;
            }
        }
        names.add(name);
    }

    private static void ensureOceanNames() {
        if (secondYLevelListField == null || expectedOceanNames.length == 0) {
            return;
        }
        try {
            String[] current = (String[]) secondYLevelListField.get(null);
            if (containsAll(current, expectedOceanNames)) {
                return;
            }
            List<String> names = new ArrayList<String>();
            if (current != null) {
                for (String name : current) {
                    addName(names, name);
                }
            }
            for (String name : expectedOceanNames) {
                addName(names, name);
            }
            secondYLevelListField.set(null, names.toArray(new String[names.size()]));
        } catch (Throwable ignored) {}
    }

    private static boolean containsAll(String[] values, String[] expected) {
        if (values == null) {
            return false;
        }
        for (String wanted : expected) {
            boolean found = false;
            for (String value : values) {
                if (value != null && value.equalsIgnoreCase(wanted)) {
                    found = true;
                    break;
                }
            }
            if (!found) {
                return false;
            }
        }
        return true;
    }
}
