# Akashic-ThePatcher 1.1.0-beta.71 — QuietThreads (part of beta.71)

Work beside the game that is done again and again for nothing, and memory that is thrown away at once. On a laptop with four cores both take time from the frame and heat the processor. One transformer, `module/threads/QuietTransformer`, on top of beta.70. The build of beta.71 registers it in the loading plugin, after `StallTransformer.register(list)`.

## What changes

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

Kill-switches: `-Dakashic.quietThreads.disable=true` for all, or `-Dakashic.quietThreads.skip=MapRegionTexture,JMChunkCache,LodRequestModule,FullDataSourceRequestHandler,FullDataUpdatePropagatorV2,SkillTreeManager,TileEntityTeleportationPump,TextureUtil,CanSeeSkyEvent,BlockFakeSky$SkyCache,LightVisualBrightnessEvent,WorldAccessHooks,TruncatedCube,Chromabilities,MysteriumPatchesFixesMagicka,ColorManager,BlockMD$BlockMDCacheKey,BlockKeys` for some. `-Dakashic.quietThreads.chunkSeconds=30` is the time between two copies of a chunk.

## Gate (`test/QuietThreadsGate.java`)

`-Xverify:all`, Java 8 and 21, about 45 seconds, nearly all waiting. The real `TextureUtil` of the game with a graphics card that keeps what it gets; the classes of the mods are copied into fixtures, because the CI cannot download the mods.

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

## Live test (cloud: 4 cores, no graphics card, Java 21, 6 GB)

The same heavy base, 240 kinds of machines twice, fed, with creatures. Frames per second are low because the processor draws them; one game differs from the next by up to 15%.

| | all off | on |
|---|---|---|
| memory thrown away by the main thread, per frame | 2.15 MB (first group only) | 1.28 MB |
| FTB Chunks map, of a core | 22 to 25% | 4 to 5% |
| pauses of Java while the base arrives, total | 1.5 to 3.7 s | 0.3 to 1.3 s (first group only) |
| fullest heap, of 6,143 MB | 6,143 MB with a full collection of 2.2 s, 5,850 MB | 5,747 MB, 3,797 MB |

A pump over a pool in a flat world of water: 8,047,116 sources found, tank full, in less than 25 seconds. TruncatedCube with the real class of DragonAPI: 2,000 random cubes, 495,848 steps of drawing, none different.

## Java options for the package

Six more games with everything on, two of each kind, alternating; pauses in the last 210 seconds.

| | options of beta.70 | and `-XX:MaxGCPauseMillis=40` | and the four `Tier4` below |
|---|---|---|---|
| pauses over 50 ms, per minute | 3.1, 2.9 | 0.6, 0.3 | 1.4, 0.3 |
| longest | 124, 115 ms | 116, 56 ms | 78, 69 ms |
| pauses, per minute | 7.4, 6.6 | 11.4, 10.0 | 8.9, 11.4 |
| all pauses together, per minute | 336, 275 ms | 322, 238 ms | 259, 311 ms |
| full compilation by Java | 306, 296 s | 327, 330 s | 230, 267 s |
| processor time of the game, start included | 864, 836 s | 856, 912 s | 778, 861 s |

* `-XX:MaxGCPauseMillis=40`: more pauses, each of about half the length, the same time in all. The ones that are seen as a stutter are a fifth to a half. The start of the game has about 1 s more of them.
* `-XX:Tier4InvocationThreshold=15000 -XX:Tier4MinInvocationThreshold=1800 -XX:Tier4CompileThreshold=45000 -XX:Tier4BackEdgeThreshold=120000`: about a fifth less work for the compiler threads. No change of the frames per second was seen here.
* `-XX:CompilerThreadPriority=0` is not in: it only acts on Windows and was not measured.
