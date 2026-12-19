package rwg.support;

import java.util.ArrayList;

import com.marrybye.rwg.compat.ImmersiveCavegenCompat;

import cpw.mods.fml.common.Loader;
import rwg.biomes.realistic.RealisticBiomeBase;

public class Support {

    private static ArrayList<RealisticBiomeSupport> biomes;
    private static ArrayList<BiomeCategory> categories;
    private static ArrayList<BiomeTier> tiers;

    /**
     * Legacy support categories. Their ordinal order and the legacy fall-through in
     * {@link #getBiomes(BiomeCategory, boolean)} are preserved for existing worlds.
     */
    public enum BiomeCategory {
        SNOW,
        COLD,
        HOT,
        WET,
        SMALL,
        TEST
    }

    /** Explicit climate pool used by fixed biome lists and WCC profile registration. */
    public enum BiomeTier {
        SNOW,
        COLD,
        TEMPERATE,
        WARM_DRY,
        WET,
        HOT,
        HOT_HUMID,
        SMALL
    }

    public static void init() {
        biomes = new ArrayList<RealisticBiomeSupport>();
        categories = new ArrayList<BiomeCategory>();
        tiers = new ArrayList<BiomeTier>();

        if (Loader.isModLoaded("BiomesOPlenty")) {
            SupportBOP.init();
        }

        if (Loader.isModLoaded("ExtrabiomesXL")) {
            SupportEBXL.init();
        }

        if (Loader.isModLoaded("Thaumcraft")) {
            SupportTC.init();
        }
        if (Loader.isModLoaded("ChromatiCraft")) {
            SupportCC.init();
        }
        /** ChromatiCraft is non-supported content. if this ever errors out in some way feel free to remove this. */
        ImmersiveCavegenCompat.init();
    }

    public static void addBiome(RealisticBiomeSupport b, BiomeCategory cat) {
        addBiome(b, cat, tierFor(cat), 1.0F, 1.0F);
    }

    public static void addBiome(RealisticBiomeSupport b, BiomeCategory legacyCat, BiomeTier tier, float weight,
        float scale) {
        if (b == null || b.customBiome == null) {
            return;
        }
        b.configurePlacement(weight, scale);
        biomes.add(b);
        categories.add(legacyCat);
        tiers.add(tier);
    }

    private static BiomeTier tierFor(BiomeCategory cat) {
        switch (cat) {
            case SNOW:
                return BiomeTier.SNOW;
            case COLD:
                return BiomeTier.COLD;
            case HOT:
                return BiomeTier.HOT;
            case WET:
                return BiomeTier.WET;
            case SMALL:
            default:
                return BiomeTier.SMALL;
        }
    }

    /**
     * Legacy lists reproduce the old switch fall-through, where a biome was added to its own category and every
     * category after it. Existing worlds depend on that list order and size.
     */
    public static ArrayList<RealisticBiomeBase> getBiomes(BiomeCategory cat, boolean legacy) {
        ArrayList<RealisticBiomeBase> result = new ArrayList<RealisticBiomeBase>();
        for (int i = 0; i < biomes.size(); i++) {
            BiomeCategory c = categories.get(i);
            if (legacy ? c.ordinal() <= cat.ordinal() : c == cat) {
                result.add(biomes.get(i));
            }
        }
        return result;
    }

    /** Exact climate pool for fixed biome lists (new worlds). */
    public static ArrayList<RealisticBiomeBase> getBiomes(BiomeTier tier) {
        ArrayList<RealisticBiomeBase> result = new ArrayList<RealisticBiomeBase>();
        for (int i = 0; i < biomes.size(); i++) {
            if (tiers.get(i) == tier) {
                result.add(biomes.get(i));
            }
        }
        return result;
    }
}
