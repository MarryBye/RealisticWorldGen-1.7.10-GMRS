package com.marrybye.rwg.compat;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.MapGenBase;
import net.minecraft.world.gen.MapGenCaves;
import net.minecraft.world.gen.MapGenRavine;
import net.minecraftforge.event.terraingen.InitMapGenEvent;
import net.minecraftforge.event.terraingen.TerrainGen;

/**
 * Thin bridge between RWG's chunk provider and Minecraft/Forge's standard cave and ravine generators.
 *
 * <p>
 * RWG does not own or replace cave generation. It asks Forge for the current {@code CAVE} and {@code RAVINE} map
 * generators (vanilla {@link MapGenCaves} and {@link MapGenRavine} unless another mod replaced them), so:
 * <ul>
 * <li>without any cave mod, the original vanilla caves and ravines generate unchanged;</li>
 * <li>Forge cave mods that replace the map generators through {@link InitMapGenEvent} are respected;</li>
 * <li>Immersive Cavegen, whose coremod transforms those same vanilla generator classes at class load, runs its
 * own cave system through the standard calls, with RWG-specific biome/ocean integration supplied by
 * {@link ImmersiveCavegenCompat}.</li>
 * </ul>
 * RWG therefore owns no cave carving code and never double-carves a chunk.
 */
public final class CaveGenCompat {

    private final MapGenBase caveGenerator;
    private final MapGenBase ravineGenerator;

    public CaveGenCompat(World world) {
        this.caveGenerator = TerrainGen.getModdedMapGen(new MapGenCaves(), InitMapGenEvent.EventType.CAVE);
        this.ravineGenerator = TerrainGen.getModdedMapGen(new MapGenRavine(), InitMapGenEvent.EventType.RAVINE);
        // InitMapGenEvent listeners reload Immersive Cavegen's config; refresh our integration and reset its
        // per-world static state for the freshly created provider.
        ImmersiveCavegenCompat.ensureApplied();
        ImmersiveCavegenCompat.onWorldInit(world);
    }

    public void generate(IChunkProvider provider, World world, int chunkX, int chunkZ, Block[] blocks) {
        ImmersiveCavegenCompat.ensureApplied();
        if (caveGenerator != null) {
            caveGenerator.func_151539_a(provider, world, chunkX, chunkZ, blocks);
        }
        if (ravineGenerator != null) {
            ravineGenerator.func_151539_a(provider, world, chunkX, chunkZ, blocks);
        }
    }
}
