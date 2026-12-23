# Akashic-ThePatcher 1.1.0-beta.67 — DimensionSwitch

Shorter freezes when the player goes from one dimension to another, and a faster return to the normal frame rate. It is beta.66 plus one Mixin config, one transformer and nine independent changes. The server needs nothing.

## What changes

| Change | What happened before | Now | Off with `-Dakashic.<name>.disable=true` |
| --- | --- | --- | --- |
| `chunkSweep` | Each arriving chunk was read block by block, through several calls per block, to count its blocks, find its tile entities (Angelica, Akashic Bellow) and find the highest block of each column. | The same passes over EndlessIDs' id arrays. Same results. | `chunkSweep` |
| `chunkPacing` | All the chunks that piled up while the world was changing were applied in one frame. | At most 20 ms of chunks per frame, at least one, and no limit once 400 packets wait. | `chunkPacing` |
| `loadingScreenCache` | The cinematic loading screen dropped its images one second after its last frame and decoded them again on every switch. | It keeps them. The screen looks the same. | `loadingScreenCache` |
| `distantTerrainLimit` | Mirai (Distant Horizons) built distant terrain with up to 6 threads right after a switch, even with its renderer set to `DISABLED`, as TEOF ships it. | One thread while the renderer is disabled; a quarter of the cores in the first 6 s of a world when it is enabled. | `distantTerrainLimit` |
| `mapWrites` | FTB Chunks lets two map files be written at a time, and the game thread waited for its turn. | 16 can be pending. On exit the game waits up to 5 s for them. | `mapWrites` |
| `mapSettings` | JourneyMap read all its settings files again on every switch. | It keeps the ones in memory for the same server and world, and saves on another thread. | `mapSettings` |
| `fastImageRead` | The big textures of Reika's mods, loaded the first time they are drawn, were read pixel by pixel (by Akashic Leveza to reduce them, then by DragonAPI) through Java's color conversion: over 1 s for the 4096x4096 clouds of ChromatiCraft's dimension. | DragonAPI hands over a picture that reads the same pixels straight from its bytes. | `fastImageRead` |
| `oldWorlds` | Mirai keeps one old client world per dimension visited and Matter Overdrive one more, each with about 20 MB of chunks, until the game closes. | Half a minute after leaving a world, it lets go of its chunks. | `oldWorlds` |
| `timeCommandCheck` | Galacticraft walked the whole call stack every time the time of a space dimension was set, to see whether `/time` did it. | `CommandTime` leaves a mark, and Galacticraft reads it. | `timeCommandCheck` |

`-Dakashic.dimensionSwitch.disable=true` turns all of them off. Every switch is read while the game runs, so it also works on a start served by the class vault.

The height of a column follows the pack: the game's loop skips the top layer of the highest section, CoreTweaks makes it start there, and `ChunkSweep` checks whether CoreTweaks did.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.67-DimensionSwitch/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.66-FrameRate/!Akashic-ThePatcher-1.1.0-beta.66-FrameRate.jar' /path/to/new.jar
```

## Gates (`test/check.sh`)

* Deterministic double build. Exact delta against beta.66: the manifest, `mcmod.info`, the mod class (version) and `StartupWaitTransformer` (registers the new transformer) change; the Mixin config and its classes are added.
* `DimensionSwitchGate`, `-Xverify:all`, Java 8 and 21, client and server: Mixin applies every mixin to the real 1.7.10 classes. The transformer edits classes with the names and shapes of the seven it targets (`test/fixtures`), they load and run, and a class of another shape comes back untouched. The fast image read equals `BufferedImage.getRGB` for 21 kinds of picture (and, outside the gate, for the 94 big textures of ChromatiCraft, in 0.34 s instead of 2.4 s).
