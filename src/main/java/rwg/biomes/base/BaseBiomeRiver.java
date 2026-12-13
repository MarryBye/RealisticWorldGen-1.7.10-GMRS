package rwg.biomes.base;

import net.minecraft.world.biome.BiomeGenBase;

public class BaseBiomeRiver extends BiomeGenBase {

    public BaseBiomeRiver(int id, int subID, String bn) {
        super(id);

        // Rivers match vanilla BiomeGenRiver: no land animals, wolves, or ocelots.
        spawnableCreatureList.clear();

        if (subID == 0) // ICE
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
        } else if (subID == 3) // HOT
        {
            setTemperatureRainfall(1.0f, 0.2f);
            waterColorMultiplier = 0x43D5EE;
            setDisableRain();
        } else if (subID == 4) // WET
        {
            setTemperatureRainfall(0.8f, 0.9f);
            waterColorMultiplier = 0x45ADF2;
        } else if (subID == 5) // OASIS
        {
            setTemperatureRainfall(0.9f, 0.9f);
            waterColorMultiplier = 0x43D5EE;
        }

        setBiomeName(bn);
    }
}
