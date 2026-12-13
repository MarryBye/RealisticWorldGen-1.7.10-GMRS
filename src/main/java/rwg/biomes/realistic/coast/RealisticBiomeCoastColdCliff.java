package rwg.biomes.realistic.coast;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import rwg.api.RWGBiomes;
import rwg.biomes.realistic.RealisticBiomeBase;
import rwg.config.ConfigRWG;
import rwg.util.CellNoise;
import rwg.util.NoiseGenerator;

public class RealisticBiomeCoastColdCliff extends RealisticBiomeBase {

    public RealisticBiomeCoastColdCliff() {
        super(0, BiomeGenBase.stoneBeach, null, RWGBiomes.baseRiverCold);
    }

    @Override
    public void rDecorate(World world, Random rand, int chunkX, int chunkY, NoiseGenerator perlin, CellNoise cell,
        float strength, float river) {}

    @Override
    public float rNoise(NoiseGenerator perlin, CellNoise cell, int x, int y, float ocean, float border, float river) {
        float h = ocean < 0.5f ? ocean * 14f : 7f;

        if (ocean < 1.9f) {
            h += perlin.noise2(x / 12f, y / 12f) * 1.5f;
            h += perlin.noise2(x / 20f, y / 20f) * 3f;
        }

        return (ConfigRWG.seaLevel - 8f) + h;
    }

    @Override
    public void rReplace(Block[] blocks, byte[] metadata, int i, int j, int x, int y, int depth, World world,
        Random rand, NoiseGenerator perlin, CellNoise cell, float[] noise, float river, BiomeGenBase[] base) {}
}
