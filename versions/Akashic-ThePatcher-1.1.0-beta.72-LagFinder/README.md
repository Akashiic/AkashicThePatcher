# Akashic-ThePatcher 1.1.0-beta.72 — LagFinder

Finds what makes the game stand still, tells the player in the game, and takes out what was found in TEOF 7.9. It is beta.71 plus three transformers (`module/trims`, `module/crowds`, `module/meshing`), a `/depurador` that knows more, and one probe of earlier versions that no longer asks the graphics card anything.

## What `/depurador` tells now (`module/profiler`)

* **What the player did, and what it cost.** Entering a world, opening a screen, turning fast, arriving at new land: each is followed for a few seconds, with its worst frame, the time lost and what the game was doing. `/depurador entrada` arms it for the next world, so that the first seconds are in the report.
* **What the player was doing in each fall of the FPS.**
* **Blocks that only the main thread can build**: which mods they come from, how many, and how long the frame waited for them.
* **Who makes the most garbage**, and warnings for a heap below 6 GB, which is what this pack needs, and for a nearly full code cache.

## What changes in the frame

* **Blocks of mods on the worker threads** (`SafeRendererTransformer`). Angelica builds terrain on worker threads, but leaves each block whose renderer does not carry its annotation to the main thread. The renderers in the table were read one by one with the methods of the blocks that they call. They get the annotation, some with a lock, if the class has the very shape that was read.
* **A question to the graphics driver 18 times per frame** (`TerrainSemanticBlendProbe`). It was a probe of our own from an earlier hunt. Angelica's record of the state gives the answer now, without the driver. The guard that keeps solid terrain solid stays.
* **Rays and searches for nothing** (`Aims`). Electroblob's Wizardry followed the player's look through blocks and entities once for each creature on the screen, for a pointer that only a sneaking player with a wand sees. Mekanism did it 40 blocks far for a debug text that is off. OreSpawn and Infernal Mobs look for the creature in the crosshair once per tick, not once per frame.
* **Color of the fog** (`Sweeps`, Dynamic Surroundings). The mod reads the biome of each column around the player again while one of them is not loaded, but it asked the opposite: with everything loaded it read thousands of columns in each frame. The question is the right one now, and it looks once a second in any case.
* **Resources of Minecraft Transit Railway** (`Sweeps`). It went through all its resources in each tick only to let go of old ones. Now once a second.
* **A font of Thaumcraft that nobody uses** was drawn letter by letter in the first frame of the HUD.

## The first recipe

(`Repairs`, Not Enough Items) After a world opens, a thread of NEI tries each tool on each material for its table of repairs. It uses all threads of the pool that also finds recipes. A recipe opened meanwhile built the same table again and waited behind the first one: **the game stood still for 5 to 28 seconds** in the tests, longer the busier the processor. It does not happen on each entry: only for who opens a recipe while the table is made, here from about 12 to 22 seconds after the world shows. The table has threads of its own now and counts as empty until it is there: the recipes of the anvil show up later than the others, and nobody waits. (With NEI's `showRepairOnlyForDamageableItems=false`, which this pack does not use, a favorite recipe of the anvil is not found while the table is built, and NEI drops it from its list.)

## A block that cannot be drawn does not close the game

(`BrokenBlocks`) One machine without its data closed the game while the terrain was built, and closed it again each time the player came back. Such a block is left out of the picture, the log names it with its place, and it is drawn anew once for each stay in a world, a second later. The same guard stands behind the worker threads above.

## What changes in the tick and on the network (`module/crowds`)

Single-player and server: **a server needs this JAR to have it.** No packet has another content, so either side can be without it.

| | Before | After |
| --- | --- | --- |
| The Aether: state of each player, sent to every player (`PlayerNews`) | 6 messages per tick, player and listener | on a change, and once a second |
| The Aether: state of the sky, and a search for dropped keys through all entities, twice per tick (`WorldNews`) | 16,000 messages, 2.6 million looks | 478 messages, 166,000 looks |
| IndustrialUpgrade: search for creatures near each cable path with cable damage off (`CableShocks`) | 10,031 searches | 0 |
| Matter Overdrive: looks at all machines twice per tick (`Tickables`) | twice | once |
| Ars Magica 2: an exception thrown and caught each tick with a chest open (`NetworkContainers`) | 1,500 ns | 36 ns |
| Night vision of IC2 and IndustrialUpgrade helmets (`NightVision`) | sent 20 times a second | every 4 seconds |
| Thaumic Exploration: each bound jar sent itself, and had its section of terrain built again, each tick (`JarNews`) | 120,000 | 8,035 |
| Distant Horizons: distant terrain made while its renderer is off (`QuietHorizons`) | always | not in a closed single-player world |

(The counts are from the gate, which plays the same random story with the original and the changed classes and compares every tick.)

What a player can notice: the halo, glow or cape of The Aether of a player who just came into view up to a second late; the timer of night vision moves between 11 and 15 seconds; land visited or changed while the distant terrain was off is not in it, or as it was before, until it is loaded or saved again.

A class with another shape is left as it is, with a line in the log.

## Kill-switches

`-Dakashic.trims.disable=true`, `-Dakashic.crowds.disable=true`, `-Dakashic.safeRenderers.disable=true` turn a part off. By class (simple names): `-Dakashic.trims.skip=WizardryClientEventHandler,RenderTickHandler,GirlfriendOverlayGui,InfernalMobsClient,BiomeFogColorCalculator,CachedResource,RenderEventHandler,RepairRecipeHandler,RecipeHandlerQuery,AngelicaChunkBuilderMeshingTask`, `-Dakashic.crowds.skip=PlayerAether,AetherEventHandler,EnergyNetLocal,TickHandler,TrueSoulboundHandler,IUEventHandler,ItemArmorNanoSuit,ItemArmorQuantumSuit,TileEntityBoundJar,ForgeServerProxy`, `-Dakashic.safeRenderers.skip=thaumcraft,chisel,...` (mod names of the table, or classes). `-Dakashic.forceOpaqueTerrainBlendOff=false` turns the guard of solid terrain off, as before.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.72-LagFinder/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.71-SteadyFrames/!Akashic-ThePatcher-1.1.0-beta.71-SteadyFrames.jar' /path/to/new.jar
```

## Gates (`test/check.sh`)

All pass on Java 8 and Java 21:

* the build gives the same bytes twice, and only the listed entries of the JAR differ from beta.71;
* `TrimsGate`, `CrowdsGate`: the original classes of the pack and the changed ones play the same random story, and the result is compared tick by tick; a class of another shape stays as it is;
* `SafeRenderersGate`: the annotation, the locks and the switches of the block renderers (that they draw the same on many threads was proved in the game, see below);
* `LagFinderGate`: the parts of the report, from a made-up recording.

## Live test (cloud)

TEOF 7.9 on Java 21, 4 cores, a heap of 6 GB and **no graphics card**: the processor draws the picture too, so the frames per second are low and only compare one build with another. Same world, same steps, two runs of each build.

| | beta.71 | beta.72 |
| --- | --- | --- |
| A recipe opened while NEI makes its table of repairs (longest frame, two pairs) | 4,742 and 12,914 ms | 525 and 672 ms |
| Standing still in a base, frames per second | 12.4 / 10.7 | 14.0 / 13.6 |
| Turning around | 10.9 / 11.1 | 12.0 / 13.5 |
| First 10 s after coming back to the world | 10.7 / 10.1 | 12.3 / 11.7 |
| The 15 s after that | 12.2 / 11.6 | 13.3 / 15.2 |
| Player's inventory open | 9.1 / 8.6 | 9.3 / 9.4 |
| First seconds of the first entry | 3.2 / 3.1 | 2.8 / 4.3 |

Two runs are few, and they vary: other runs of beta.72, with another heap, collector or configuration, gave 11.5 to 13.3 standing still. The gain in frames per second is likely, its size is not certain.

The first entry of a session shows no sure gain: dozens of mods load their classes in those seconds, with no single one to blame.

**Block renderers on many threads.** 3,520 blocks (all kinds and metadata of the 176 audited renderers that have a block, up to 40 of each) were drawn in the game by one thread, and then in random order by four threads at once: 94 million times, and every vertex was the same. 69 of the renderers have something to draw in the terrain; the others are of blocks drawn by their machine and only answer that there is nothing. The same test with the locks taken out finds 1,954 wrong drawings, so it does see such errors.

**A base of 11,366 blocks of mods**, its terrain built again six times: the main thread spent 18.5% of its samples on building terrain with the part off and 4.3% with it on. The frames per second did not tell the two apart here, because the worker threads share the four cores with the drawing.

**A broken machine** placed in the world: the log names it, the game goes on. The original closes.

Not tried: a graphics card, Windows, sound, a server with players.
