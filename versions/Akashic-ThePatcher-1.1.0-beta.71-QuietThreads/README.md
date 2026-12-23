# Akashic-ThePatcher 1.1.0-beta.71 — QuietThreads (part of beta.71)

Work beside the game that is done again and again for nothing, and memory that is thrown away at once. On a laptop with four cores both take time from the frame and heat the processor. One transformer, `module/threads/QuietTransformer`, on top of beta.70. The build of beta.71 registers it in the loading plugin, after `StallTransformer.register(list)`.

## What changes

* **FTB Chunks map** (`MapRegion`, `MapRegionTexture`). The picture of a region, 512 x 512 blocks, was drawn again and sent to the graphics card each time a block in it changed, up to once in three seconds, with the map closed and its minimap turned off. A change now marks the picture as old, and it is drawn when the map screen or the minimap asks for it. The map data are saved as before.
* **JourneyMap chunk copies** (`JMChunkCache`, `ChunkNotes`). A chunk that keeps changing was packed and written to the disk every few seconds. The first copy is written at once, the next ones at most once in 30 seconds, and at once when the game drops the chunk. The map itself always uses the newest copy, from memory. If the world closes meanwhile, the disk has that chunk as it was up to 30 seconds before; the game sends it again at the next visit.
* **Distant Horizons** (`LodRequestModule`, `FullDataSourceRequestHandler`, `FullDataUpdatePropagatorV2`, `HorizonTickers`). Three threads for each dimension of the server, about 180 in the pack, woke up some 6,000 times a second to find nothing. With work they keep their pace; after five seconds without, they look 5 times a second, and the one that asks the database waits up to 2 seconds. Single-player and server only: a player on a server has one or two dimensions.
* **Ars Magica 2** (`SkillTreeManager`, `SkillIndex`). To know if a skill is turned off it copied its four lists, for each creature on each tick. The answer comes from a table that follows the lists.
* **Textures of the game** (`TextureUtil`). For each picture sent to the graphics card the game made an array of 16 MB, also for one of 16 x 16. Arriving at a base with 53 new textures made 848 MB of garbage in 20 seconds. The array has the size of the picture now.

A class with another shape is left as it is, with a line in the log.

Kill-switches: `-Dakashic.quietThreads.disable=true` for all, or `-Dakashic.quietThreads.skip=MapRegionTexture,JMChunkCache,LodRequestModule,FullDataSourceRequestHandler,FullDataUpdatePropagatorV2,SkillTreeManager,TextureUtil` for some. `-Dakashic.quietThreads.chunkSeconds=30` is the time between two copies of a chunk.

## Gate (`test/QuietThreadsGate.java`)

`-Xverify:all`, Java 8 and 21, about 40 seconds, nearly all waiting. The real `TextureUtil` of the game with a graphics card that keeps what it gets; the classes of the mods are copied into fixtures, because the CI cannot download the mods.

* pictures: 50 changes that nobody looks at draw nothing; a look draws once; a change during a drawing is drawn after it; the minimap is told of each change.
* notes: the first copy at once, then only the newest; four threads that change four chunks without pause: the newest is in memory and, in the end, on the disk; nothing of a closed world is written in the next one.
* skills: 300 random states of the lists, the same answer as the original for every part, without copies.
* textures: nine sizes from 1 x 1 to 3000 x 3001: every pixel in its place, the same number of stripes, no 16 MB.
* tickers: the old pace with work and in the first five seconds, the slow one without, back again when work comes, and an interruption still ends the thread.
* a class with another shape comes back untouched.

