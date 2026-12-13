package rwg.biomes.realistic.ocean;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;

import com.marrybye.rwg.island.IslandLayer;

import rwg.biomes.realistic.RealisticBiomeBase;
import rwg.config.ConfigRWG;
import rwg.util.CellNoise;
import rwg.util.NoiseGenerator;

/**
 * Plain ocean floor. The original RWG only had a test ocean class; this one is actually selected by the island mask
 * and keeps the sea floor below the configured sea level so the surface fills with water.
 */
public class RealisticBiomeOcean extends RealisticBiomeBase {

    public RealisticBiomeOcean(BiomeGenBase baseBiome) {
        super(0, baseBiome);
    }

    @Override
    public void rDecorate(World world, Random rand, int chunkX, int chunkY, NoiseGenerator perlin, CellNoise cell,
        float strength, float river) {
        // Ocean vegetation and structures belong to Aqua Acrobatics when it is installed. Without it the ocean keeps
        // only its terrain, which is still a valid open ocean.
    }

    @Override
    public float rNoise(NoiseGenerator perlin, CellNoise cell, int x, int y, float ocean, float border, float river) {
        return IslandLayer.seaFloor(perlin, x, y, ocean);
    }

    @Override
    public void rReplace(Block[] blocks, byte[] metadata, int i, int j, int x, int y, int depth, World world,
        Random rand, NoiseGenerator perlin, CellNoise cell, float[] noise, float river, BiomeGenBase[] base) {
        // i/j are world coordinates in the RWG callback; x/y are the 0..15 column indices used by the block and
        // height arrays. Never index those arrays with i/j: negative chunks then read negative offsets.
        int surface = (int) noise[y * 16 + x];
        boolean deep = surface < ConfigRWG.seaLevel - ConfigRWG.oceanDepth * 0.6F;
        for (int k = 255; k >= 0; k--) {
            int index = (y * 16 + x) * 256 + k;
            Block block = blocks[index];
            if (block == Blocks.air) {
                depth = -1;
            } else if (block == Blocks.stone) {
                depth++;
                if (depth == 0) {
                    if (deep) {
                        blocks[index] = rand.nextInt(4) == 0 ? Blocks.gravel : Blocks.sand;
                    } else {
                        blocks[index] = rand.nextInt(5) == 0 ? Blocks.clay : Blocks.sand;
                    }
                } else if (depth < 3) {
                    blocks[index] = deep ? Blocks.gravel : Blocks.sand;
                } else if (depth < 6 && rand.nextInt(4) == 0) {
                    blocks[index] = Blocks.clay;
                }
            }
        }
    }
}
