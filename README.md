# Realistic World Gen (GMRS Fork)

Enhanced fork of [GTNewHorizons/Realistic-World-Gen](https://github.com/GTNewHorizons/Realistic-World-Gen) (originally created by **ted80**) for Minecraft 1.7.10 on the GT New Horizons stack.

It preserves RWG's signature realistic mountain, valley, and biome terrain while turning the overworld from an endless land mass into coherent continents, archipelagos, and deep oceans driven by Minecraft 26.4's climate system, with an interactive world previewer and first-class compatibility across both MarryBye and popular 1.7.10 mods.

## Comparison vs. Original RWG

| Area | Original RWG (ted80 / GTNH) | Realistic World Gen (GMRS Fork) |
| --- | --- | --- |
| World layout | Endless land with narrow inland seas | True continents, sparse natural non-circular main islands with wide ocean spacing, a separate dense layer of tiny open-ocean islets between continents, beaches, and deep oceans (toggleable back to classic land mode) |
| Island biomes | Tiny biome patches scattered across land | Main islands use at most 3 total biomes (configurable, coast included); tiny islands default to 1 biome (configurable 1-3), with coherent continent regions and no biome dithering |
| Climate & temperatures | Separate temperature noise; snow bleeds 9×9 onto warm biomes | Shared 26.4 5-band climate & humidity model and snow/freezing decisions from [WorldClimateController](https://github.com/MarryBye/WorldClimateController-1.7.10-GMRS) (`Frozen ↔ Cold ↔ Temperate ↔ Warm ↔ Hot`) — zero abrupt hot/frozen seams |
| Ocean floors | Unused test ocean biome | Smooth gradual descent from shoreline to deep ocean floor plus multi-scale seabed topography (basins, underwater ridges/seamounts, hills, sandbars, rocky trenches) |
| Modern water biomes | Generic vanilla oceans and rivers | Water roles are delegated to WorldClimateController; when [Aqua Acrobatics](https://github.com/MarryBye/AquaAcrobatics-1.7.10-GMRS) is present its 26.4 water biomes own every ocean/river band (Ocean, Deep Ocean, Warm, Lukewarm, Cold, Frozen + deep variants, River, Frozen River) with reefs, shipwrecks, ruins, monuments, and temperature-based water colours |
| World preview & debugging | None | Shared [WorldClimateController](https://github.com/MarryBye/WorldClimateController-1.7.10-GMRS) `/wcc_preview` screen (also opened by **Preview** on Create World) with RWG relief/temperature/height/biome modes, a world map with region selection and a region map with chunk selection, structures and toggles; MBUI `/rwg_effectiveness` profiler with text reports in `logs/` |
| Worldgen features | Disabled jungles, missing ravines/temples, broken spawn search | Revived RWG jungles (warm+humid band), standard Forge cave/ravine hooks (vanilla original caves without cave mods), scattered temples/witch huts, dry-land spawn & Stronghold search, ocean-aware `areBiomesViable` |
| Mod compatibility | Double/triple ore & event passes on modded biomes, BOP/TC/EBXL crashes, wrong `BiomeDictionary` tags | Single-pass `decoratePrimary` for modded biomes, null-safe BOP/EBXL/TC/CC support, accurate `BiomeDictionary` tags, dynamic free biome IDs, native [Neorism](https://github.com/MarryBye/Neorism-1.7.10-GMRS) Vampire Forest and [Snowfall](https://github.com/MarryBye/Snowfall-1.7.10-GMRS) integration |
| Performance | Full 256-biome `mix4` sweeps per chunk, uncached Voronoi/Perlin | Active-biome tracking + single-biome fast path, zero-GC 4×4 quart climate & bilinear island caches, bounded 3×3 island Voronoi, deterministic dominant-biome column selection, open-ocean decoration skip |
| Configuration | File-only `rwg.cfg` | Full in-game configuration screen via [MBUI](https://github.com/MarryBye/MBUI-1.7.10-GMRS) plus Forge config file |

## Features

- **Continents, islands, and sculpted oceans**: Configurable continent width, land coverage, island size and size scale, wide island spacing, density/variation, biomes per island (1-3), coast width, ocean depth, and sea level. Main islands are sparse, have elongated warped lobed shapes with coves and a guaranteed ocean gap from each other and from continents. A separate tiny-island layer produces many small open-ocean islets between continents, with its own biome limit (default 1). Turning off `Enable island world` restores classic land-only RWG.
- **Coherent island biomes**: Each main island uses a fixed coast biome plus 1-2 large contiguous interior regions drawn from its center's climate band, never exceeding its configured total biome limit. Tiny islands use their own `Small island biomes` limit (default 1) and a separate `Small island frequency` setting. WorldClimateController descriptors keep Aqua Acrobatics oceans/rivers, Snowfall winters and Neorism's Vampire Forest working normally.
- **Shared climate & temperature system**: WorldClimateController owns the continuous shifted double-Perlin temperature and humidity fields, 5 bands, coherent placement variation, snow/freezing decisions and 26.4 frozen-ocean open-water channels. RWG asks WCC for the biome/profile in each ocean, coast, river and land column (with unanchored coherent continental regions and anchored island cells/sites) and keeps its own terrain relief, surfaces, decoration and structures; the per-column snow/ice pass reads WCC decisions and yields block placement to Snowfall while its absolute winter is active.
- **Shared world preview**: RWG registers its terrain, biome, height, ocean-mask and structure data with WorldClimateController's public preview API, so the **Preview** button under the `RWG` world type and `/wcc_preview` in-game open the shared MBUI preview screen. It highlights RWG terrain in Relief, 26.4 Temperatures, Heights and Biomes modes with fixed-quality world-anchored rasters: the world map shows normal terrain without structure markers, single click selects a region and lists concise info (biome shares, averaged temperature/height ranges, ocean depth, structures present), double-click opens that region's 8x8-chunk region map with the chunk grid and structure markers, and chunk clicks show chunk info. Structure scanning/markers can be disabled with the Structures switch, and per-type check rows choose which structures appear. Right-click provides **Copy coordinates** and **Teleport** actions without double-click teleport.
- **Generation effectiveness profiler**: `/rwg_effectiveness` opens a per-dimension MBUI performance screen with Start/Stop recording, sampled tick profile categories (including world/block tick), chunk generation phases and client metrics. Stopping automatically writes a readable `rwg-effectiveness-*.txt` report to `logs/`, and **Save report** writes the last snapshot again.
- **Cross-mod compatibility**:
  - [Aqua Acrobatics](https://github.com/MarryBye/AquaAcrobatics-1.7.10-GMRS): Aqua registers its 12 modern 26.4 water biomes with WCC at priority 100 for all ocean/deep-ocean/river bands. Whenever Aqua ocean generation is enabled, WCC selects only Aqua water biomes for RWG and vanilla worlds, so RWG's own/vanilla water biomes never appear and reefs, kelp, seagrass, fish, drowned, shipwrecks, ocean ruins, monuments, and water colours work natively.
  - [Neorism](https://github.com/MarryBye/Neorism-1.7.10-GMRS): Registers the Vampire Forest as a cold-band WCC land descriptor every overworld type; RWG generates it as a full-size cold forest with its own trees, cursed grass, mobs, and structures.
  - [Snowfall](https://github.com/MarryBye/Snowfall-1.7.10-GMRS): Registers Absolute Winter as a WCC temperature modifier. RWG's snow/freeze pass queries WCC's decisions and yields block placement cleanly when Snowfall's absolute winter is active (no doubled layers).
  - [Immersive Cavegen](https://modrinth.com/mod/icg): Optional soft compatibility layer adapts RWG's biome cave/ravine flags to Immersive Cavegen so its ice caves, lava/fire caves and jungle/water/plain cave decorations appear in matching RWG land biomes. RWG owns no cave carving: it delegates to Forge's standard `CAVE`/`RAVINE` map generators, so vanilla original caves remain without Immersive Cavegen and other cave mods are never double-carved. Submerged columns keep their pre-cave water and seabed, so ocean floors never open into phantom underwater caves, floating water sheets or air pockets.
  - Third-party mods: Clean `BiomeDictionary` tags, dynamic free biome ID fallback, and single-pass decoration for Biomes O' Plenty, ExtrabiomesXL, Thaumcraft 4, Botania, Applied Energistics 2, Et Futurum Requiem, and ChromatiCraft. RWG support profiles register as WCC descriptors; other Forge `BiomeManager` biomes get best-effort WCC auto-descriptors (explicit descriptors replace auto entries).

The Continents datapack was used as a design reference only for continent/ocean proportions. No Continents code or data is included; its license does not permit reuse.

## Requirements

Realistic World Gen runs on Minecraft 1.7.10 with Forge 10.13.4.1614 and the GT New Horizons runtime stack. Every entry below is mandatory: the mod does not work without it.

| Dependency | Minimum version | Manual download |
| --- | --- | --- |
| Minecraft Forge | 10.13.4.1614 | [Forge 1.7.10 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html) |
| lwjgl3ify | 3.1.1 | [Modrinth](https://modrinth.com/mod/lwjgl3ify) |
| UniMixins | 0.3.2-all | [Modrinth](https://modrinth.com/mod/unimixins) |
| GTNHLib | 0.12.17 | [Modrinth](https://modrinth.com/mod/gtnhlib) |
| Hodgepodge | 2.8.23 | [Modrinth](https://modrinth.com/mod/hodgepodge) |
| MBUI | 2.0.0 | [GitHub releases](https://github.com/MarryBye/MBUI-1.7.10-GMRS/releases) |
| WorldClimateController | 0.1.0 | [GitHub releases](https://github.com/MarryBye/WorldClimateController-1.7.10-GMRS/releases) |

Angelica is an optional client-side rendering mod: RWG does not require it and runs on servers without it. Optional integrations: [Angelica](https://modrinth.com/mod/angelica) 2.2.52+, [Aqua Acrobatics](https://github.com/MarryBye/AquaAcrobatics-1.7.10-GMRS/releases), [Snowfall](https://github.com/MarryBye/Snowfall-1.7.10-GMRS/releases), [Neorism](https://github.com/MarryBye/Neorism-1.7.10-GMRS/releases), [Immersive Cavegen](https://modrinth.com/mod/icg), Biomes O' Plenty, ExtrabiomesXL, Thaumcraft 4, Botania, Applied Energistics 2, and Et Futurum Requiem.

## Installation

### From a release

1. Download `RealisticWorldGen-<version>-1.7.10-GMRS.jar` from
   [Releases](https://github.com/MarryBye/RealisticWorldGen-1.7.10-GMRS/releases). The plain jar is the playable one;
   the `-dev` and `-sources` jars are not.
2. Put it in the `mods/` folder of your instance.
3. Add every dependency from the Requirements table above to the same `mods/` folder.
4. Start the game with Forge 10.13.4.1614 and choose the `RWG` world type when creating a world (or click **Preview** to inspect the seed first).

### From source

1. Install JDK 25 (pinned in `.java-version` and `gradle/gradle-daemon-jvm.properties`).
2. Build the mod:

   ```bash
   ./gradlew build
   ```

3. The playable jar is written to `build/libs/` as `RealisticWorldGen-<version>-1.7.10-GMRS.jar`. Gradle resolves all dependencies from `dependencies.gradle`; do not place jars in `libs/`.
4. `./gradlew runClient25` starts a development client with all required dependencies on the classpath, plus the optional dev-test mods (Aqua Acrobatics, Snowfall, Neorism and Immersive Cavegen).

## Configuration

All options are available in both `config/rwg.cfg` and the in-game MBUI screen:

- **Islands and oceans**: `Enable island world`, `Continent size`, `Land coverage`, `Island size`, `Island size scale`, `Island size variation`, `Island spacing`, `Island density`, `Island biomes` (1-3, total including coast), `Small island biomes` (1-3, default 1), `Small island frequency` (0-100), `Coast width`, `Ocean depth`, `Sea level`. Climate frequency (`Climate variation`) lives in WCC's config and MBUI screen.
- **Generation**: Mineshafts, villages, underground water/lava lakes, emeralds, cobblestone boulders, large Thaumcraft biomes, fixed biome lists. Cave and ravine generation is delegated to Forge's standard map-generator hooks.
- **Compatibility**: Snowfall double-pass guard and Immersive Cavegen biome-flag compatibility; Aqua Acrobatics and Neorism are detected automatically through WCC descriptors.
- **Biome IDs**: Custom biome IDs with automatic conflict-free fallback when another mod occupies a slot.

## Credits and License

- **Original mod**: Realistic World Gen by **ted80**.
- **Upstream fork**: [GTNewHorizons/Realistic-World-Gen](https://github.com/GTNewHorizons/Realistic-World-Gen) by the GT New Horizons team.
- **GMRS Fork**: Continents/islands system, WorldClimateController integration, Minecraft 26.4 climate placement, smooth coast shelves and seabed relief, shared WCC world preview data, effectiveness profiler, performance optimizations, MBUI screen, and cross-mod compatibility bridges by **MarryBye**.

Licensed under **GPL-3.0**. See [LICENSE](LICENSE) and source headers for full attribution and license terms.
