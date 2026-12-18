package com.marrybye.rwg.compat;

import java.lang.reflect.Field;

import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.marrybye.worldclimatecontroller.api.BiomeDescriptor;
import com.marrybye.worldclimatecontroller.api.BiomeRegistry;
import com.marrybye.worldclimatecontroller.api.BiomeRole;

import cpw.mods.fml.common.Loader;
import rwg.RWG;
import rwg.api.RWGBiomes;
import rwg.config.ConfigRWG;

/**
 * Soft compatibility layer for Immersive Cavegen (mod id {@code immersivecavegen}).
 *
 * <p>
 * Immersive Cavegen is a closed-source 1.7.10 mod whose coremod transforms the vanilla {@code MapGenCaves} /
 * {@code MapGenRavine} classes and keeps a hardcoded biome-ID table plus static per-world cache state. RWG reaches it
 * only through reflection and presence checks, so the mod compiles and runs without it:
 * <ul>
 * <li>RWG and Aqua water biome IDs receive the vanilla ocean/river aquatic safety flag in its cave carving table;</li>
 * <li>hot arid RWG biomes receive its savanna/mesa cave and ravine flags so larger arid cave systems and canyons
 * appear where they fit the climate;</li>
 * <li>Immersive Cavegen's per-world static cache is reset when a new overworld is created, avoiding stale seed /
 * ocean-average state between worlds in one client session.</li>
 * </ul>
 * RWG base biome BiomeDictionary tags (SNOWY -> FROZEN, SPARSE for hot arid land, JUNGLE/DENSE for jungles and
 * forests, WATER for oceans/rivers) drive the mod's biome-specific cave decorations (ice caves, fire/lava caves,
 * sand/jungle/water/plain cave decorations) through normal Forge checks, including Neorism/BOP/EBXL support biomes.
 * Submerged columns are protected by {@link rwg.world.ChunkGeneratorRealistic} from cave carving, so ocean floors
 * never open into phantom underwater caves or air pockets.
 */
public final class ImmersiveCavegenCompat {

    private static final String MOD_ID = "immersivecavegen";
    private static final String PATCHES_CLASS = "net.tclproject.mysteriumlib.asm.fixes.MysteriumPatchesFixesCave";

    private static boolean initialized;
    private static boolean active;
    private static Field isInitializedField;
    private static Field oceanAvgField;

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

            isInitializedField = patches.getDeclaredField("isInitialized");
            isInitializedField.setAccessible(true);
            oceanAvgField = patches.getDeclaredField("oceanAvg");
            oceanAvgField.setAccessible(true);

            active = true;
            RWG.LOG.info("RWG: Immersive Cavegen compatibility enabled (biome cave/ravine flags).");
        } catch (Throwable t) {
            active = false;
            RWG.LOG.warn("RWG: Immersive Cavegen compatibility layer unavailable; using standard cave generators.", t);
        }
    }

    public static boolean isActive() {
        return active;
    }

    /** Idempotent refresh used after Forge map-generator events. */
    public static void ensureApplied() {
        if (!initialized) {
            init();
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
        for (BiomeDescriptor descriptor : BiomeRegistry.descriptors()) {
            if (descriptor.getBiome() != null && (descriptor.getRoles()
                .contains(BiomeRole.OCEAN)
                || descriptor.getRoles()
                    .contains(BiomeRole.DEEP_OCEAN)
                || descriptor.getRoles()
                    .contains(BiomeRole.RIVER))) {
                setFlag(flags, descriptor.getBiome(), 0x20);
            }
        }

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
}
