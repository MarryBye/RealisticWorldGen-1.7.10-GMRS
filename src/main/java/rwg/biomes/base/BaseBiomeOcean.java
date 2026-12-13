package rwg.biomes.base;

import net.minecraft.world.biome.BiomeGenBase;

public class BaseBiomeOcean extends BiomeGenBase {

    public BaseBiomeOcean(int id, int subID, String bn) {
        super(id);

        // Oceans must not spawn land animals (cows, pigs, sheep, chickens, wolves, ocelots).
        spawnableCreatureList.clear();
        setHeight(new Height(-1.0F, 0.1F));

        if (subID == 0) // ICE / FROZEN
        {
            setTemperatureRainfall(0.0f, 0.5f);
            setEnableSnow();
            waterColorMultiplier = 0x3938C9;
        } else if (subID == 1) // COLD
        {
            setTemperatureRainfall(0.3f, 0.5f);
            waterColorMultiplier = 0x3D57D6;
        } else if (subID == 2) // TEMPERATE
        {
            setTemperatureRainfall(0.5f, 0.5f);
            waterColorMultiplier = 0x3F76E4;
        } else if (subID == 3) // HOT / WARM REEF
        {
            setTemperatureRainfall(1.0f, 0.5f);
            waterColorMultiplier = 0x43D5EE;
        } else if (subID == 4) // WET / LUKEWARM
        {
            setTemperatureRainfall(0.75f, 0.5f);
            waterColorMultiplier = 0x45ADF2;
        } else if (subID == 5) // OASIS / WARM REEF
        {
            setTemperatureRainfall(1.0f, 0.5f);
            waterColorMultiplier = 0x43D5EE;
        }

        setBiomeName(bn);
    }
}
