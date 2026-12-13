package rwg.world;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiCreateWorld;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.WorldChunkManager;
import net.minecraft.world.chunk.IChunkProvider;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import rwg.config.ConfigRWG;

public class WorldTypeRealistic extends WorldType {

    public WorldTypeRealistic(String name) {
        super(name);
    }

    public WorldChunkManager getChunkManager(World world) {
        return new ChunkManagerRealistic(world);
    }

    public IChunkProvider getChunkGenerator(World world, String generatorOptions) {
        return new ChunkGeneratorRealistic(world, world.getSeed());
    }

    @Override
    public boolean isCustomizable() {
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void onCustomizeButton(Minecraft instance, GuiCreateWorld guiCreateWorld) {
        instance.displayGuiScreen(new com.marrybye.rwg.client.GuiRwgPreview(guiCreateWorld));
    }

    @Override
    public int getMinimumSpawnHeight(World world) {
        return ConfigRWG.seaLevel + 1;
    }

    public float getCloudHeight() {
        return 256F;
    }
}
