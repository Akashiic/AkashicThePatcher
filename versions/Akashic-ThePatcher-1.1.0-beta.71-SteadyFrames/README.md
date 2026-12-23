# Akashic-ThePatcher 1.1.0-beta.71 — SteadyFrames

Keeps the picture moving when the game falls behind, takes one-off work out of the frame, and stops work beside the game that is done for nothing. It is beta.70 plus two transformers (`module/steady`, `module/threads`), five mixins and four classes of earlier versions made again.

## What changes in the frame

* **Late ticks** (`TickPacing`). The game runs all the ticks that it owes, up to 10, before it draws again. In a base where a tick takes 45 ms, one freeze is enough: 10 ticks take half a second, so the next frame owes 10 more, for as long as the base is that heavy. A player's recording had long stretches at 2 FPS for this reason. A frame now runs late ticks only while they fit in 20 ms (60 ms for those that became due in the last frame), at least one, and the rest waits. **The price:** while the ticks of the client do not fit, the game runs slower instead of stopping (12.5 ticks per second instead of 19 in the test).
* **Late packets and tasks** (`ChunkPacing`, `TaskPacing`, `FrameBudget`). After a freeze, the packets that piled up and the tasks that other threads leave for the game were all run in one frame. Each frame now spends at most 30 ms on packets, 20 on chunks and 15 on tasks, in order, and more the longer they wait.
* **Crafting recipes** (`RecipeLooks`). The pack has 25,236 recipes, and the game goes through them each time a slot of the grid changes: a shift-click on the result is up to 576 times in one frame. The loop, its order and its result stay. A recipe that needs another number of ingredients is not asked, and a grid that holds the same as a moment ago, only less of it, begins at the last answer. The first of the two also serves the loops of Thermal Expansion (CoFH), Mekanism, Storage Drawers, Forestry, Botania, Immersive Engineering, MineFactory Reloaded and Tinkers' Construct.
* **The camera screen of RotaryCraft** (`ScreenCameras`). It looked for its camera in every block up to 64 away, 2.1 million places, every 8 ticks: the key of its memory is an array, which is never equal to another. Now it looks at the machines of the loaded chunks in reach, once a second, or at once after a click. The camera is the one the mod would pick. The mod used to load all chunks in reach for this; a camera in a chunk that is not loaded no longer counts for the redstone signal.
* **Endermen and Ars Magica 2** (`AstralBarriers`). Each teleport of an enderman asked for 68,921 blocks to find an astral barrier. If the loaded chunks in reach have no such machine, the answer is given at once; otherwise the mod looks for itself.
* **Questions to web sites** (`WebLookups`). Wireless Crafting Terminal and Salis Arcana looked for a new version, and CustomNPC+ for the name of an item's owner, on the thread of the game or of the server, with no time limit or with 10 s. A thread of their own asks now. CustomNPC+ shows "..." until the name arrives.
* **Programs of the graphics card** (`ShaderVariants`, `WorldEntryWarmup`). Angelica writes a program the first time a combination of states is drawn. The combinations that this PC has drawn are kept in `cache/akashic-thepatcher/shader-variants-v1.txt` and made in the menus of the next start. The textures and classes to get ready before a world are now learned during the whole session, not in its first three minutes.
* **A cache of DragonAPI that never worked** (`WorldNoise`). `getOrCreateTemperatureNoise` had a forgotten `| true` and made a new generator each time it was asked.
* **Small repeated work.** Particles of DragonAPI, Forestry, IndustrialCraft 2 and Ars Magica 2 are taken out of their list in one sweep (`Sweep`; it only shows with tens of thousands of them). JourneyMap's pictures go to the graphics card without two copies (`MapPictures`). Five exceptions that were thrown for the same answer each time: ThePatcher's own question about `glColor4f` on each HUD, the number that the game looks for in "true" twice per tick (`MixinGameRulesValue`), the owner of an animal that has none (`MixinEntityTameableOwner`), "no network" in Applied Energistics 2, and the end of each machine in a packet of IndustrialCraft 2 (`PacketEnds`).
* **A player stays in the world** (`PlayersStay`). A player who has just been moved and is still listed in a chunk that is unloaded left the world with it: no terrain arrives until the player joins again (MC-92916). ArchaicFix guards against it; it was seen once in the lab all the same, with a tool that moves the player from outside the server's thread, and did not come back in 400 jumps. The server now never takes a player out with a chunk.

## What changes beside the frame

* **FTB Chunks map** (`MapRegion`, `MapRegionTexture`). The picture of a region, 512 x 512 blocks, was drawn again and sent to the graphics card each time a block in it changed, up to once in three seconds, with the map closed and its minimap turned off. A change now marks the picture as old, and it is drawn when the map screen or the minimap asks for it. The map data are saved as before.
* **JourneyMap chunk copies** (`JMChunkCache`, `ChunkNotes`). A chunk that keeps changing was packed and written to the disk every few seconds. The first copy is written at once, the next ones at most once in 30 seconds, and at once when the game drops the chunk. The map itself always uses the newest copy, from memory. If the world closes meanwhile, the disk has that chunk as it was up to 30 seconds before; the game sends it again at the next visit.
* **Distant Horizons** (`LodRequestModule`, `FullDataSourceRequestHandler`, `FullDataUpdatePropagatorV2`, `HorizonTickers`). Three threads for each dimension of the server, about 180 in the pack, woke up some 6,000 times a second to find nothing. With work they keep their pace; after five seconds without, they look 5 times a second, and the one that asks the database waits up to 2 seconds. Single-player and server only: a player on a server has one or two dimensions.
* **Ars Magica 2** (`SkillTreeManager`, `SkillIndex`). To know if a skill is turned off it copied its four lists, for each creature on each tick. The answer comes from a table that follows the lists.
* **Teleportation Pump of ChromatiCraft** (`TileEntityTeleportationPump`, `PumpSources`). The pump lists every liquid block up to 256 blocks away before it works, and again each time its chunk is loaded. Beside an ocean it kept millions of objects, more than 500 MB for one pump, sorted them in one tick, moved the whole list for each block it pumped, and when loaded looked at 8 million positions per tick. The list keeps one number for each block; the search goes chunk by chunk, asks for each chunk once and stops for the tick after 10 ms for all pumps together (`-Dakashic.quietThreads.pumpMs=10`). The pump takes the same blocks in the same kind of order: at random from the highest layer. The list still works for `TelePumpStaleSourceFix` of AkashicChromaticExpansion. Single-player and server: **a server needs this JAR to have it.**
* **Textures of the game** (`TextureUtil`). For each picture sent to the graphics card the game made an array of 16 MB, also for one of 16 x 16. Arriving at a base with 53 new textures made 848 MB of garbage in 20 seconds. The array has the size of the picture now.

What the game throws away for each frame and tick, from a profile of every allocation in a heavy base:

* **Events of DragonAPI for sky, light and changed blocks** (`CanSeeSkyEvent`, `BlockFakeSky$SkyCache`, `LightVisualBrightnessEvent`, `WorldAccessHooks`, `EventQuestions`). Each question "does this block see the sky?" and "how bright is it here?", and each block that changes or gets another light, made an event and called everybody who listens. A flight over new land in the Nether made more than 1 GB of the last kind in 66 seconds, on the server's thread. It is only made now when somebody listens who can change the answer. Two are known not to: the fake sky of ChromatiCraft, which is asked directly, and CustomNPC+, which hears every event of Forge and does nothing with it while its scripts are off (they always are for a player on a server). With an unknown listener the event is posted as before, with one line in the log.
* **Cubes of ChromatiCraft** (`TruncatedCube`, `CubePoints`). The altars and runes made 60 to 160 objects for the corners of each cube on each frame. The corners are calculated without them, to the same numbers.
* **Abilities of ChromatiCraft** (`Chromabilities`). To know that a player has no ability it made an empty tag each time.
* **Machines slowed by Ars Magica 2** (`MysteriumPatchesFixesMagicka`). A text "x_y_z" was made for each machine on each tick to look for it in a list that is nearly always empty. With an empty list it is not made.
* **Colors of JourneyMap** (`ColorManager`, `BlockMD$BlockMDCacheKey`, `MapColors`). A block without a picture to take its color from was searched again for each column of the map. The failed search is remembered for a minute, or until the packs are loaded again.
* **Names of blocks in FTB Chunks** (`BlockKeys`, `BlockNames`). The name was put together from text for each column of the map; now once for each block.

A class with another shape is left as it is, with a line in the log.

## Kill-switches

`-Dakashic.steady.disable=true` and `-Dakashic.quietThreads.disable=true` turn the two halves off. One by one: `-Dakashic.<part>.disable=true` with `tickPacing`, `packetPacing`, `taskPacing`, `recipeLooks`, `webLookups`, `shaderVariants`, `worldNoise`, `particleSweep`, `packetEnds`, `noOwner`, `sameRules`, `screenCameras`, `astralBarriers` or `playersStay`. By class: `-Dakashic.steady.skip=ParticleRenderer,...` and `-Dakashic.quietThreads.skip=MapRegionTexture,JMChunkCache,LodRequestModule,FullDataSourceRequestHandler,FullDataUpdatePropagatorV2,SkillTreeManager,TileEntityTeleportationPump,TextureUtil,CanSeeSkyEvent,BlockFakeSky$SkyCache,LightVisualBrightnessEvent,WorldAccessHooks,TruncatedCube,Chromabilities,MysteriumPatchesFixesMagicka,ColorManager,BlockMD$BlockMDCacheKey,BlockKeys` (simple class names). `-Dakashic.quietThreads.chunkSeconds=30` is the time between two copies of a chunk for JourneyMap.

## Java options

They go with the package, not with the JAR, and only for Java 21. New: `-XX:MaxGCPauseMillis=40`. In six games, two of each kind, the pauses for memory over 50 ms went from 3.0 to about 0.5 per minute; there are more pauses in all (about 11 per minute instead of 7) and their sum is about the same.

Tried and left out: the four `Tier4` thresholds of the compiler times three. They save about a fifth of its work, but the base ran at 26 to 33 FPS in four games with them and at 27 to 35 in five without: no gain, and maybe a loss.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.71-SteadyFrames/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.70-ShorterStalls/!Akashic-ThePatcher-1.1.0-beta.70-ShorterStalls.jar' /path/to/new.jar
```

`tools/PatchBeta71.java` edits the loading plugin of this JAR.

## Gates (`test/check.sh`)

* Deterministic double build and exact delta against beta.70.
* `SteadyFramesGate`, `-Xverify:all`, Java 8 and 21. The ticks of a simulated game with every mix of slow ticks, slow drawing and freezes: no tick is lost while the frames keep up, and the longest gap between two pictures stays short. The budget always empties its queue. 36,000 crafting grids against 400 random recipes, and against the loops of two mods: the same recipe as the original loop each time. Particles, map pictures and noise generators: the same result as the original. The web questions never wait on the thread that asks. The camera of a screen among many: the one that the mod's own search finds. The real classes of the game and of Angelica have the shape that the mixins need.
* `QuietThreadsGate`, `-Xverify:all`, Java 8 and 21, about 45 seconds, nearly all waiting:

The real `TextureUtil` of the game with a graphics card that keeps what it gets; the classes of the mods are copied into fixtures, because the CI cannot download the mods.

* pictures: 50 changes that nobody looks at draw nothing; a look draws once; a change during a drawing is drawn after it; the minimap is told of each change.
* notes: the first copy at once, then only the newest; four threads that change four chunks without pause: the newest is in memory and, in the end, on the disk; nothing of a closed world is written in the next one.
* skills: 300 random states of the lists, the same answer as the original for every part, without copies.
* textures: nine sizes from 1 x 1 to 3000 x 3001: every pixel in its place, the same number of stripes, no 16 MB.
* sky and light: the same answers as with the event in random places, with nobody who listens, with the fake sky, with CustomNPC+ and its scripts off and on, and with a stranger; events are only made in the last two cases. The same for changed blocks, and a listener is told each one with its place.
* cubes: 400 random cubes, number for number what beta.68 draws, and no object for the corners.
* names: abilities, slowed machines, colors and names of blocks: the same answers, and each search done once.
* pumps: three small worlds with water and two other liquids of mixed amounts: every block once, with its amount, from the top down, the same as a look at every position; a change of range in the middle; each chunk asked for once; what the addon does with the lists, during the search too; three pumps loaded beside an ocean where each chunk takes 4 ms: at most three chunks in a tick for all of them, and at most 8 bytes for each block.
* tickers: the old pace with work and in the first five seconds, the slow one without, back again when work comes, and an interruption still ends the thread.
* a class with another shape comes back untouched.

The code of the mods is copied into fixtures, because the mods cannot be downloaded by the CI.

## Live test (cloud)

Whole pack (TEOF 7.6), OpenJDK 21, 6 GB, single-player, 4 cores, no graphics card (drawing is done by the processor, so the FPS are lower than on a real PC).

The same session in one game with beta.70 and one with beta.71, each with the Java options of its package:

| | beta.70 | beta.71 |
| --- | --- | --- |
| base of 4,200 machines, each tick 30 ms longer | 9.3 FPS, worst frame 146 ms | 14.7 FPS, worst frame 89 ms |
| the same base, each tick 45 ms longer | 2.0 FPS, 19 ticks per second | 12.2 FPS, 12 ticks per second |
| the frames after a freeze of 600 ms (30 ms ticks) | 385, 311, 242, 209, 176 ms | 74, 78, 74, 72, 76 ms |

The base when the ticks fit, in nine games: 27 to 35 FPS with beta.70, 26 to 34 with beta.71. That is the difference between any two games of this machine: this version is about the falls, not about the normal FPS.

On and off inside one game:

| | Before | After |
| --- | --- | --- |
| shift-click that makes a stack of 64 blocks, one thread | 92 to 127 ms | 10 to 18 ms |
| one look at the recipes by Mekanism, Thermal Expansion, Forestry or Immersive Engineering | 1.9 to 2.1 ms | 1.2 ms |
| an ingot in an empty compacting drawer | 9.5 to 10 ms | 6 ms |
| tick of the client with 21,000 machines (`WorldNoise`) | 20.4 ms | 18.9 ms |
| seven camera screens of RotaryCraft with no camera near, tick of the server | 35.5 ms, worst 280 ms | 5.6 ms |
| 5,500 particles (`Sweep`) | 18.5 ms | 18.4 ms, no difference |

The first use of 466 machines, of 200 pages of NEI, of the inventory, of every particle, potion and explosion was gone through one by one with beta.71. The worst was 174 ms, a LiquiCrafter that looked for its recipe with the loop of its own; that loop is one of the eight that changed afterwards.

For `module/threads`, measured by itself in a base with an ocean beside it: the map of FTB Chunks went from 23 to 25 % of a core to 4 %, the garbage per frame from 4.5 to 2.0 MB, all threads together from 239 to 188 % of a core. With the Java options on top, the pauses on arriving at the base went from 3.7 s in total to 0.18 s.

The endermen (`AstralBarriers`) and the player that leaves the world (`PlayersStay`) were tested in the gates only.

Not tried: Windows, a real graphics card, a dedicated server, the base where the falls were recorded.
