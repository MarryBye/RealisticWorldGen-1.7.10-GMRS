# Realistic World Gen

Fork of Realistic World Gen for Minecraft 1.7.10 on the GT New Horizons stack. It keeps RWG's realistic terrain and
biome shapes and changes the world from land with scattered water into water with continents and islands.

## Features

- Continents separated by real oceans instead of RWG's previous land-only horizon.
- Small jittered islands between continents, with their own beaches and shallow coasts.
- Ocean floor depth, sea level, coastline width, continent size, island size, island distance, island density and land
  coverage are configurable. `Enable island world` off restores the original RWG land world.
- Separate ice, cold, temperate, hot and wet oceans and coasts, selected by RWG's climate noise.
- Warm and cold water colours for RWG oceans and rivers, including the Aqua Acrobatics water-colour lookup.
- Aqua Acrobatics can place coral, kelp, seagrass, fish, monuments and ruins in RWG oceans; warm oceans keep the warm
  colour.
- Neorism's Vampire Forest is added as a rare RWG land biome when Neorism is installed, with its own trees, cursed
  ground, flowers and mobs.
- Snowfall compatibility: when absolute winter is active, Snowfall owns the snow and ice pass and RWG does not add a
  second, differently seeded layer. RWG snow biomes report snowfall to Snowfall and vanilla.
- Full in-game config screen through Config UI, plus the original Forge config file.

The Continents datapack was used as a design reference for the continent/ocean split. No Continents code or data is
included; its license does not permit reuse.

## Requirements

Realistic World Gen runs on Minecraft 1.7.10 with Forge 10.13.4.1614 and the GT New Horizons runtime stack. Every entry
below is mandatory: the mod does not work without it.

| Dependency | Minimum version | Manual download |
| --- | --- | --- |
| Minecraft Forge | 10.13.4.1614 | [Forge 1.7.10 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.7.10.html) |
| lwjgl3ify | 3.1.1 | [Modrinth](https://modrinth.com/mod/lwjgl3ify) |
| UniMixins | 0.3.2-all | [Modrinth](https://modrinth.com/mod/unimixins) |
| GTNHLib | 0.12.17 | [Modrinth](https://modrinth.com/mod/gtnhlib) |
| Hodgepodge | 2.8.23 | [Modrinth](https://modrinth.com/mod/hodgepodge) |
| Angelica | 2.2.52 | [Modrinth](https://modrinth.com/mod/angelica) |
| Config UI | 1.3.0 | [GitHub releases](https://github.com/MarryBye/ConfigUI-1.7.10-GMRS/releases) |

lwjgl3ify provides the Java 25 runtime and UniMixins provides Mixin; neither can be skipped. Config UI is our own
library, so download the release jar rather than adding it as a Gradle dependency.

Optional integrations: Neorism, Aqua Acrobatics, Snowfall, Biomes O' Plenty, ExtrabiomesXL and Thaumcraft. They are
detected at runtime and are not required to play.

## Installation

### From a release

1. Download `RealisticWorldGen-<version>-1.7.10-GMRS.jar` from
   [Releases](https://github.com/MarryBye/RealisticWorldGen-1.7.10-GMRS/releases). The plain jar is the playable one;
   the `-dev` and `-sources` jars are not.
2. Put it in the `mods/` folder of the instance.
3. Add every dependency from the table above to the same `mods/` folder.
4. Start the game with Forge 1.7.10 and create a world with the `RWG` world type.

### From source

1. Install JDK 25. The build pins it in `.java-version` and `gradle/gradle-daemon-jvm.properties`.
2. Build the mod:

   ```bash
   ./gradlew build
   ```

3. The playable jar is written to `build/libs/` as `RealisticWorldGen-<version>-1.7.10-GMRS.jar`. Gradle resolves the
   dependencies from `dependencies.gradle`; assets are part of the repository, so the build downloads nothing else.
   Do not place dependency jars in `libs/`.
4. `./gradlew runClient25` starts a development client with the dependencies already on the classpath.

### Testing with the other MarryBye mods

The development client automatically includes Aqua Acrobatics, Snowfall and Neorism. If their sibling repositories have
been built, the newest local `-dev` jar of each is added to the classpath, so the client tests the current working tree.
Build those three mods first, then start the RWG client:

```bash
cd ../AquaAcrobatics-1.7.10-GMRS && ./gradlew build
cd ../Snowfall-1.7.10-GMRS && ./gradlew build
cd ../Neorism-1.7.10-GMRS && ./gradlew build
cd ../RealisticWorldGen-1.7.10-GMRS && ./gradlew runClient25
```

Without local jars the build falls back to the published JitPack releases.

## Ocean model

The fork follows the 26.4 ocean temperature split: frozen, cold, temperate and warm oceans each occupy roughly a
quarter of the ocean climate range, with deep water where the continentalness mask is lowest. Warm oceans carry coral
and sea pickles, temperate/cold oceans carry kelp and seagrass, and frozen oceans carry only their terrain. RWG 1.7.10
does not generate the modern deep warm ocean because 26.4 does not use one either.

Vanilla 1.7.10 itself only has Ocean, Deep Ocean and Frozen Ocean. Warm, lukewarm and cold oceans are additions from
Aqua Acrobatics; this fork makes RWG's climate selection match those names so Aqua's water colours and features line up.

## Configuration

The world type reads the same `Islands` section in `config/rwg.cfg` and the in-game config screen. The important
options are:

- `Enable island world` - water around land; turn off for the original RWG world.
- `Land coverage` - percentage of the world covered by continents before islands are added.
- `Continent size` - approximate continent width in blocks.
- `Island size`, `Island size variation`, `Island distance`, `Island density` - island diameter, size spread, spacing
  and how many grid cells get an island.
- `Ocean climate variation` - breaks huge frozen or warm ocean bands into smaller patches.
- `Coast width`, `Ocean depth`, `Sea level` - beach width, deep ocean depth and water surface height.

Changing these values affects chunks generated afterwards; existing chunks keep their original terrain.

## License

Realistic World Gen is GPL-3.0. The original RWG licence and attribution are kept in `LICENSE` and in the source
headers. The island/ocean layer, the Config UI integration and the compatibility bridges are part of this fork.
