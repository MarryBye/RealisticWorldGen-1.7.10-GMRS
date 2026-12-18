package rwg.deco.trees;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.gen.feature.WorldGenerator;

public class DecoSavannah extends WorldGenerator {

    private int type;
    private boolean sand;

    public DecoSavannah(int t) {
        this(t, true);
    }

    public DecoSavannah(int t, boolean s) {
        type = t;
        sand = s;
    }

    public boolean generate(World world, Random rand, int x, int y, int z) {
        Block b = world.getBlock(x, y - 1, z);
        if (b != Blocks.grass && b != Blocks.dirt && ((sand && b != Blocks.sand) || !sand)) {
            return false;
        }

        if (type == 0) {
            int h = 10 + rand.nextInt(5);
            int bh = h - 6;

            for (int i = 0; i < h; i++) {
                world.setBlock(x, y + i, z, Blocks.log2, 0, 0);
            }
            genLeaves(world, rand, x, y + h, z);
            growBranches(world, rand, x, y, z, bh, h, 7 - 1 + rand.nextInt(3), 4);
        } else if (type == 1) {
            int h = 6 + rand.nextInt(3);
            int bh = h - 3;

            for (int i = 0; i < h; i++) {
                world.setBlock(x, y + i, z, Blocks.log2, 0, 0);
            }
            genLeaves(world, rand, x, y + h, z);
            growBranches(world, rand, x, y, z, bh, h, 1 + rand.nextInt(2), 2);
        } else if (type == 2) {
            int h = 12 + rand.nextInt(5);
            int bh = h - 3;

            for (int i = 0; i < h; i++) {
                world.setBlock(x, y + i, z, Blocks.log2, 0, 0);
            }
            genLeaves(world, rand, x, y + h, z);
            growBranches(world, rand, x, y, z, bh, h, 1 + rand.nextInt(2), 2);
        }

        return true;
    }

    /**
     * Grows branches as connected log lines from the trunk and places each canopy at the actual branch tip. The
     * upstream generator sampled discrete points with growing horizontal steps and placed the canopy one step beyond
     * the last log, which left detached branch/canopy blocks floating in the air.
     */
    private void growBranches(World world, Random rand, int x, int y, int z, int bh, int treeHeight, int count,
        int startRange) {
        for (int a = count; a > -1; a--) {
            int start = bh + rand.nextInt(startRange);
            int dir = rand.nextInt(360);
            float xd = (float) Math.cos(dir * Math.PI / 180f) * 2f;
            float yd = (float) Math.sin(dir * Math.PI / 180f) * 2f;
            float c = 1f;
            int sh = start;
            int px = x;
            int py = y + sh;
            int pz = z;

            while (sh < treeHeight) {
                int nx = x + (int) (xd * c);
                int ny = y + sh;
                int nz = z + (int) (yd * c);
                placeLogLine(world, px, py, pz, nx, ny, nz);
                px = nx;
                py = ny;
                pz = nz;
                sh++;
                c += 0.5f;
            }
            genLeaves(world, rand, px, py, pz);
        }
    }

    private void placeLogLine(World world, int x0, int y0, int z0, int x1, int y1, int z1) {
        int dx = x1 - x0;
        int dy = y1 - y0;
        int dz = z1 - z0;
        int steps = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        if (steps <= 0) {
            world.setBlock(x1, y1, z1, Blocks.log2, 0, 0);
            return;
        }
        for (int i = 1; i <= steps; i++) {
            int sx = x0 + Math.round(dx * (i / (float) steps));
            int sy = y0 + Math.round(dy * (i / (float) steps));
            int sz = z0 + Math.round(dz * (i / (float) steps));
            world.setBlock(sx, sy, sz, Blocks.log2, 0, 0);
        }
    }

    public void genLeaves(World world, Random rand, int x, int y, int z) {
        if (type == 0) {
            int i;
            int j;
            for (i = -2; i <= 2; i++) {
                for (j = -2; j <= 2; j++) {
                    if (world.isAirBlock(x + i, y + 1, z + j) && Math.abs(i) + Math.abs(j) < 4) {
                        world.setBlock(x + i, y + 1, z + j, Blocks.leaves2, 0, 0);
                    }
                }
            }

            for (i = -3; i <= 3; i++) {
                for (j = -3; j <= 3; j++) {
                    if (world.isAirBlock(x + i, y, z + j) && Math.abs(i) + Math.abs(j) < 5) {
                        world.setBlock(x + i, y, z + j, Blocks.leaves2, 0, 0);
                    }
                }
            }

            world.setBlock(x, y, z, Blocks.log2, 0, 0);
        } else {
            int i;
            int j;
            for (i = -1; i <= 1; i++) {
                for (j = -1; j <= 1; j++) {
                    if (world.isAirBlock(x + i, y + 1, z + j)) {
                        world.setBlock(x + i, y + 1, z + j, Blocks.leaves2, 0, 0);
                    }
                }
            }

            for (i = -2; i <= 2; i++) {
                for (j = -2; j <= 2; j++) {
                    if (world.isAirBlock(x + i, y, z + j) && Math.abs(i) + Math.abs(j) < 4) {
                        world.setBlock(x + i, y, z + j, Blocks.leaves2, 0, 0);
                    }
                }
            }

            world.setBlock(x, y, z, Blocks.log2, 0, 0);
        }
    }
}
