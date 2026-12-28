# Changelog

All 78 recorded builds of AkashicThePatcher, **newest first**. For the same list oldest-first as a story, read [HISTORY.md](HISTORY.md). For parents, hashes and the graph, read [LINEAGE.md](LINEAGE.md).

## How to read an entry

* **Date** - modification time of the JAR on the original machine (UTC-3). It is the best timestamp available; it is *not* a release timestamp from a VCS.
* **Base** - the build this one was made from, as stated by its own build audit / checkpoint / build script.
* **Delta** - what changed in the JAR compared with the base. Where the base JAR is known this is proven by comparing every ZIP entry's CRC-32 (see `data/lineage.json`).
* **Evidence** - where the description comes from, so you can judge how much to trust it:
  * `checkpoint` - a human/agent-written checkpoint document stored in `versions/<folder>/`.
  * `build-audit` - machine-written `reports/final-build-audit.json` stored in `versions/<folder>/`.
  * `binary diff` - only the ZIP-entry comparison and the version name exist. Anything beyond the class/resource list is **not claimed**.
* **Live status** - what the documents record about real-client testing. "Pending" means the checkpoint was written before the test and nothing later in the repository says how it ended.
* Every version after beta.10 states "Java 8 bytecode (class major <= 52)" and "deterministic rebuild: PASS" in its audits; this is not repeated below.
* "Inherited regression 16/16" is the 16-gate offline suite created for beta.8 (RGB / Hodgepodge text-format work); it is re-run for every build until beta.28.

---

## 1.1.0-beta.75 - SoundGuard - 2026-12-28
*Replaces beta.74 in the client.* SHA-256 `8009074c881a9e6434c740178a8f0a3b7b0b058931a01804e27ca9a2ed87c054` - 937716 B - 490 entries.
* **Base:** beta.74. 5 entries change, 8 are added, the other 477 are byte-identical.
* **Problem:** the game froze without a crash report, 28 seconds after `Error in class 'CodecJOrbis'`. When a streamed sound cannot be opened or its file ends early, the codec never says that the sound has ended: the thread of the streamed sounds turns in place with their lock, the thread of the sound commands waits for it with the lock of all sounds, and the game waits for that one.
* **Change:** `CodecJOrbis` says that such a sound has ended, works again after a failure (before: a `NullPointerException`, and no music until the sounds were loaded again), and tries a missing file after 0.1 s, then ever more slowly, up to 25.6 s. The sound of a healthy file is the same, byte for byte.
* **Also from that log:** a tooltip of SuperTiC for a material without an effect no longer throws an exception (84 times), and the Backhand module writes the line about the channels of a server only when something changed (6519 times).
* **Elsewhere:** the file did exist. Two threads shared a field in AssetDirector, which Et Futurum brings; corrected in Et Futurum Chrono.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, `SoundGate` (Minecraft's own sound library with a made-up sound card: the original freezes in it, twice), the same decoded sound, and `ClassesGate`.
* **Live status:** The pack TEOF 7.9 on Linux with Java 21, single player, for almost three minutes in a world: the sound engine started with the changed codec, both classes were changed, and the game ran without a crash. That computer has no sound card, and the freeze itself was only brought about in the gate. Not tried: Windows, a real sound card, a server with players.

## 1.1.0-beta.74 - NoAngelica - 2026-12-28
*Superseded by beta.75.* SHA-256 `865b217353d9909087f7f827a379a73478d74c9fae745b106a7292f9e05e2079` - 928598 B - 482 entries.
* **Base:** beta.73. 5 entries change, 4 are added, one is removed (`PipeContents$Shape`, now in `PipeMeshes`), the other 473 are byte-identical.
* **Problem:** without Angelica the game stopped before the menu (`NoClassDefFoundError: com/gtnewhorizons/angelica/glsm/states/PolygonState`), since beta.69. `DrawStates` has a `catch` for that case, but Java checks a whole class before its first line runs, and needed a class of Angelica to do so. `PipeContents` had the same defect since beta.68, at the first Mekanism pipe in sight.
* **Change:** what needs Angelica is in two new classes, `FaceStates` and `PipeMeshes`. Without Angelica the callers notice it, write one line in the log, and the game draws as it always did. With Angelica the same code runs as before.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, `NoAngelicaGate` (beta.73 fails in it), and the gates of beta.68 and beta.69 on the new classes.
* **Live status:** The pack TEOF 7.9 on Linux with Java 21, single player. With Angelica taken out of `mods/`: beta.73 stopped before the menu with the error of the player, twice; with `-Dakashic.drawStates.disable=true` it reached the world and crashed at the first Mekanism pipes (`TesrMeshBuilder`). beta.74 opened the menu and a world, ran for almost three minutes, and drew 36 cables, pipes, tubes and conductors of Mekanism without a crash. With Angelica back, beta.74 ran in the same scene without a crash. Not tried: Windows, an old Intel card, a server with players.

## 1.1.0-beta.73 - QuietMic - 2026-12-27
*Superseded by beta.74.* SHA-256 `449a8083089d8b75bcd69bf5ad92c47525d9d6b2d9a06daf5f2109f3740f12ae` - 926312 B - 479 entries.
* **Base:** beta.72. 4 entries change, 5 are added, the other 470 are byte-identical: the manifest, `mcmod.info`, the mod class (version) and the loading plugin; the classes of `module/voice` are new.
* **Problem:** when the chosen microphone was not there, AkashicVoiceChat asked for one every 3 seconds, for ever. The pack ships the name of a microphone that most players do not have. The mod never tried the computer's other microphones and went to OpenAL, which holds the lock of the game's sound while it answers. The log of a player shows more than 960 such tries in 50 minutes.
* **Change:** after the chosen microphone come the system's one, by JavaSound and then by OpenAL, and then the computer's others. Failed tries are repeated after 3, 6, 15 and 30 seconds, then once a minute; OpenAL, when it made the game wait, after 2, 5 and 10 minutes. A choice in the menu is tried at once. Stereo Mix and audio cables are not taken by name, nor as the system's microphone when there is nothing else.
* **Note:** the new version of AkashicVoiceChat has a search of its own, is recognized, and stays as it is.
* **Kill-switch:** `-Dakashic.voice.disable=true`.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, `VoiceGate`.
* **Live status:** Tried in the pack's game (Linux, Java 21, single player, no microphone at all): in the first two and a half minutes after the voice session started, beta.72 made 52 tries and beta.73 made 6 (after 3, 6, 15, 30 and 60 seconds). OpenAL answers at once on that computer, so the stutter itself was not seen there. With the real classes of the pack's AkashicVoiceChat and a made-up OpenAL that takes 300 ms to fail, the game's side waits 300 ms in the first try and 0 ms in the next, where the original waits 300 ms in each. The classes of the mod's new version come out unchanged. Not tried: Windows, a real microphone, a server with players.

## 1.1.0-beta.72 - LagFinder - 2026-12-27
*Superseded by beta.73.* SHA-256 `ebe4703d3aa37e44049922675bb2a58cdbca56b85768c68307075959631b0160` - 918066 B - 474 entries.
* **Base:** beta.71. 16 entries change, 42 are added, the other 416 are byte-identical: the manifest, `mcmod.info`, the mod class (version), the loading plugin, the classes of `module/profiler`, and `TerrainSemanticBlendProbe` with its line in the mixin file; the classes of `module/trims`, `module/crowds` and `module/meshing` are new.
* **Problem:** TEOF 7.9 was opened in the cloud and gone through mod by mod. A recipe opened soon after entering a world could stop the game for 5 to 28 seconds, because NEI builds its table of repairs on the same threads that find recipes. One machine without its data closed the game, again at each return. Most blocks of mods were built on the main thread, mods looked for creatures and biomes in each frame for nothing, and The Aether sent the state of each player to every player six times per tick.
* **Change:** the table of repairs has threads of its own and nobody waits for it. A block that cannot be drawn is left out and named in the log. 184 block renderers of 30 mods, read one by one, may run on Angelica's worker threads. Repeated searches and messages come when something changed. An old probe of our own no longer asks the graphics driver 18 questions per frame. `/depurador` follows what the player does, also from the first second in a world, and names the blocks that only the main thread can build and what makes the most garbage.
* **Note:** `module/crowds` also helps a server, which needs this JAR for it. The study of the pack, with the settings that the owner can change, is in `docs/DESENHO-TEOF-7.9.md` (Portuguese).
* **Kill-switch:** `-Dakashic.trims.disable=true`, `-Dakashic.crowds.disable=true`, `-Dakashic.safeRenderers.disable=true`, or `...skip=` with class names.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, `TrimsGate`, `CrowdsGate`, `SafeRenderersGate` and `LagFinderGate`.
* **Live status:** TEOF 7.9, Java 21, 4 cores, 6 GB, no graphics card, two runs of each build: a recipe opened while NEI makes its table of repairs 4,742 and 12,914 ms -> 525 and 672 ms; standing in a base 12.4 / 10.7 -> 14.0 / 13.6 fps; turning 10.9 / 11.1 -> 12.0 / 13.5 fps; after coming back 10.7 / 10.1 -> 12.3 / 11.7 fps; no sure gain in the first entry of a session; other runs of beta.72 with another heap, collector or configuration gave 11.5 to 13.3 fps standing, so the size of the gain is not certain. 94 million drawings of 3,520 blocks on four threads, every vertex as on one. The main thread's share of terrain building in a base of 11,366 mod blocks 18.5% -> 4.3%. Not tried: graphics card, Windows, sound, a server with players.

## 1.1.0-beta.71 - SteadyFrames - 2026-12-23
*Superseded by beta.72.* SHA-256 `34688537858ebc4bd28a060ad608c6030955eddfeab801bae36f516c165dddcf` - 854125 B - 432 entries.
* **Base:** beta.70. 8 entries change, 70 are added, the other 354 are byte-identical: the manifest, `mcmod.info`, the mod class (version), the loading plugin, and `ChunkPacing`, `WorldEntryWarmup`, `LwjglColorCapabilityProbe` and `MixinNetworkManagerPacing`, which are compiled again; the classes of `module/steady`, `module/threads` and `dev/akashic/steady/mixins` and their mixin file are new.
* **Problem:** in a heavy base one freeze was enough for minutes at 2 FPS. The game runs up to 10 late ticks before it draws again; when those take half a second, the next frame owes 10 more. Besides that, one-off work stopped the frame (25,236 crafting recipes asked up to 576 times for one shift-click, web sites asked on the game's thread, and seven camera screens of RotaryCraft took the server from 6 to 35 ms per tick), and work beside the game filled the memory and the processor (a teleportation pump beside an ocean kept more than 500 MB, 180 idle threads of Distant Horizons, map pictures that nobody looked at, 16 MB for each new texture).
* **Change:** a frame runs late ticks, packets and tasks only for a few milliseconds and leaves the rest, in order, for the next one. Recipes that cannot fit are not asked. The web is asked by a thread of its own. A camera screen looks at the machines of the loaded chunks, and an enderman no longer goes through 68,921 blocks to find an astral barrier. The server never takes a player out of the world with a chunk. Maps, pumps, idle threads, textures and events do and keep only what is used.
* **Note:** while the ticks of the client do not fit, the game runs slower instead of standing still.
* **Kill-switch:** `-Dakashic.steady.disable=true` and `-Dakashic.quietThreads.disable=true`, or one for each change.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, `SteadyFramesGate` and `QuietThreadsGate`: the same results as the original for ticks, recipes, particles, pictures, noise, cameras, barriers, pumps, skills, events, cubes and names.
* **Live status:** Cloud, whole pack, no graphics card. Base of 4,200 machines with each tick 45 ms longer: 2.0 to 12.2 FPS (19 to 12 ticks per second); frames after a freeze of 600 ms: 385, 311, 242 to 74, 78, 74 ms. A shift-click that makes 64 blocks: 92 to 127 ms to 10 to 18 ms. Seven camera screens of RotaryCraft with no camera near: server tick 35.5 to 5.6 ms. Not tried: Windows, a real graphics card, a dedicated server, the base where the falls were recorded. The normal FPS of a base that keeps up is the same.

## 1.1.0-beta.70 - ShorterStalls - 2026-12-23
*Superseded by beta.71.* SHA-256 `66bb8227d3a8085ebe670e6ad548db4ef9b2ccb38fb4c0523f94a9b88e469652` - 759944 B - 362 entries.
* **Base:** beta.69. 4 entries change, 15 are added, the other 343 are byte-identical: the manifest, `mcmod.info`, the mod class (version) and the loading plugin; the classes of `module/stalls` are new.
* **Problem:** a player's recording in a heavy base had one freeze of 2.7 s, when ChromatiCraft worked out the elements of an item by going through every recipe of the pack for each ingredient, and many small ones, when a sound played for the first time and the game itself decoded its file. Beta.68 says that the sound thread reads those files; the queue run that Dynamic Surroundings does after each sound brought it back to the game's thread.
* **Change:** a new sound is decoded by the thread of the sound library without its lock, and only its own commands wait. Recipes are sorted by what they make, for a second at a time. The field lookups of IndustrialCraft 2 and the nearest pylons of ChromatiCraft's HUD are kept, and idle ender pillars of Extra Utilities do not search on the client.
* **Kill-switch:** `-Dakashic.stalls.disable=true` (all), or one for each change.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, and `ShorterStallsGate`: the real sound library with a slow codec, and the same answers as the original for recipes, fields, pylons and pillars.
* **Live status:** in the cloud (TEOF 7.6, OpenJDK 21, single-player, no graphics card), on and off inside one game: 200 new sounds made the game wait 2.0 to 2.2 s before and 0.04 to 0.05 s after, with as many of them playing; the elements of 1,000 items took 3.5 to 3.8 s before and 0.2 to 0.5 s after. Not tried on Windows, with a real sound card or in the base where it was recorded.

## 1.1.0-beta.69 - RestoredFaces - 2026-12-23
*Superseded by beta.70.* SHA-256 `ddd6b7ab4abbc6a030e8d53b412a2f802cf143bba52ad811b186dab5282d1c6e` - 736603 B - 347 entries.
* **Base:** beta.68. 11 entries change, 5 are added, the other 331 are byte-identical: the manifest, `mcmod.info`, the mod class (version), the loading plugin, `RendererBatches`, `PipeContents` and three classes of the debugger; `DrawStates` and `DrawStateTransformer` are new.
* **Problem:** with beta.68, looking away from Mekanism cables in a full base left the game inside out: solid blocks vanished, the hand was seen from the inside, and the hotbar, the texts and the map were gone. Angelica saves the OpenGL state once for its queued model parts and once for its queued meshes, and closed the two in the wrong order, so the side of the faces that a cable hides stayed hidden for everything. It takes both changes of beta.68, `RendererBatches` and `PipeContents`, to show.
* **Change:** each group closes its save when its opaque part is done. Below that, the side is put back after each creature or block that changes it and at the start of each frame, and the log names who left it. The debugger asks the graphics card for the time every 20 s, not on every frame, shows its own cost, gives the time in shared events to the mod they call, and says when Java was still compiling.
* **Kill-switch:** `-Dakashic.drawStates.disable=true`.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, `FrameCostGate` of beta.68 on the new classes, and `RestoredFacesGate`, which edits the real classes of Angelica 2.2.57 (for Java 8 and 17) and of the game, and checks that a renderer that changes the side, or fails, leaves it as it was.
* **Live status:** the defect was reproduced in the cloud (TEOF 7.6, OpenJDK 21, single-player, no graphics card) with 50 kinds of machine, cables and pipes: 247 wrong readings of the OpenGL state in each of 4 passes with beta.68, none in 4 passes with beta.69, two of them without the net, and none with another 300 kinds of machine. Not tried on Windows, on a real graphics card, with a shader pack or in the base where it was seen.

## 1.1.0-beta.68 - FrameCost - 2026-12-23
*Superseded by beta.69, which fixes a defect of this one.* SHA-256 `b373f3ec1d43a9c13410eeb5f491a1d352c65226bf93d2dfb2e1b9affcf56615` - 729264 B - 342 entries.
* **Base:** beta.67. 7 entries change, 56 are added, the other 279 are byte-identical: the manifest, `mcmod.info`, the mod class (version, and the line that installs the debugger), the loading plugin and three `Reflect` classes; the classes of two packages are new.
* **Problem:** after beta.66 the client thread still set the frame rate, with the time spread over many mods that repeat the same work.
* **Change:** Angelica draws creatures and machines in groups again (DragonAPI replaced the line it hooks, and bound its textures without a name), with the scale the game keeps for each model part; hot Forge events run through generated code; JourneyMap, OBJ model parts and the Witching Gadgets mirror take fewer draws; vertices are copied in one loop; new light asks for each section once; magnets, dinosaurs, spell checks and other lookups stop repeating; the sound thread, not the game, reads the files of Dynamic Surroundings; Fossils fish get the crowd limit the game meant them to have; the contents of the cables and pipes of Mekanism are meshes drawn together, and the small cubes of ChromatiCraft one draw each. Apart from that, a chunk listed twice no longer stops the server in the chunk outline of JourneyMap.
* **New:** `/depurador` records a session and writes a report in Portuguese: each frame drop with its cause, what limits the frame rate, memory, threads, and the share of each mod.
* **Kill-switches:** `-Dakashic.frameCost.disable=true` for all the edits, `-Dakashic.frameCost.skip=<classes>` for some, and one per change in the README.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, and `FrameCostGate`, which compares each change with the original: event calls and exceptions, vertex bytes, minimap squares, model vertices and colors, light, magnets, dinosaurs, sounds, lookups, pipes, cubes, the outline of the loaded chunks.
* **Live status:** played in the cloud (TEOF 7.6, OpenJDK 21, single-player, no graphics card): each change turned on and off inside one game (table in the version's README), 1,289 kinds of machine and about 850 creatures compared in pictures with the groups on and off, the contents of Mekanism's pipes and the altars of ChromatiCraft too, 56 dimensions visited with the debugger on, and two whole games with every change together. Not tried on Windows, on a real graphics card, with a shader pack or on the real server.

## 1.1.0-beta.67 - DimensionSwitch - 2026-12-23
*Superseded by beta.68.* SHA-256 `7c7669441abbb4267e1dd2a028f165efeb9d8698aa58591437c0a952f31f92ad` - 621270 B - 286 entries.
* **Base:** beta.66. 4 entries change, 33 are added, the other 249 are byte-identical: the manifest, `mcmod.info`, the mod class (version) and `StartupWaitTransformer`, which registers the new transformer; the Mixin config `mixins.akashicdimensionswitch.json`, its mixins and their classes are new.
* **Problem:** going to another dimension froze the game for up to seconds, and the frame rate took long to recover.
* **Causes:** chunks swept block by block and piled into one frame; loading screen images decoded on every switch; the game thread waiting to write map files; distant terrain built with its renderer off; settings read again; big textures read pixel by pixel; worlds left behind kept in memory. Apart from that, leaving a world could freeze the game for good: FTB Chunks saves its regions while the game holds the lock of its scheduled tasks, and the thread that writes them stopped at that same lock.
* **Change:** each of them on its own, with the same results; see the README. A map write no longer waits for its turn for more than 0.1 s, so the two threads cannot wait for each other.
* **Kill-switches:** `-Dakashic.dimensionSwitch.disable=true` for all, one per change in the README.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, and `DimensionSwitchGate`: the mixins apply to the real classes, the transformer edits only the shapes it knows, and the fast image read equals `BufferedImage.getRGB`.
* **Live status:** played in the cloud (TEOF 7.6, OpenJDK 21, single-player, no graphics card): two games on and two off with 14 dimension switches each, average longest frame 793 to 340 ms and time in frames over 100 ms 2.9 to 1.8 s per switch. Not tried on Windows, on a real graphics card or on the real server.

## 1.1.0-beta.66 - FrameRate - 2026-12-22
*Superseded by beta.67.* SHA-256 `fd35f2b56c0a818c6c6410a433b7fe893bf2ec6d3d71d468ff95ff7bdc1d5a51` - 584145 B - 253 entries.
* **Base:** beta.65. 3 entries change, 15 are added, the other 235 are byte-identical: the manifest, `mcmod.info` and the mod class (version); the Mixin config `mixins.akashicframerate.json`, its mixins and their classes are new.
* **Problem:** in TEOF the client thread limits the frame rate (about 20 FPS on a laptop, with the GPU mostly idle).
* **Change:** entities and block entities that solid blocks cover are not drawn; animated textures nobody draws sleep and catch up when drawn; particles in free air skip the collision search. The sea, the largest single cost, is fixed in OceanWaves itself.
* **Kill-switches:** `-Dakashic.occlusionCulling.disable=true`, `-Dakashic.occlusionCulling.blockEntities.disable=true`, `-Dakashic.lazyTextureAnimation.disable=true`, `-Dakashic.particleMove.disable=true`.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, and `FrameRateGate`: the mixins apply to the real classes with and without Angelica, nothing applies on a server, and a texture that slept ends on the same frame as one that did not.
* **Live status:** PASS in the cloud: TEOF 7.6, OpenJDK 21, lwjgl3ify 3.1.2, Angelica 2.2.57, Xvfb + llvmpipe, 4 cores, single-player, render distance 4, CPU time of the client thread. Alternating each change on and off in one session: occlusion culling 17.0 ms per frame against 19.6 ms (18.4 against 21.3 in a second session; no difference inside a small house), lazy animations 3.7 ms per tick against 4.3 ms, particle movement 4.1 against 4.3 ms and 3.9 against 4.1 ms. Culling checked with depth queries while the camera circled a house with a door and windows: of 9,288 checks of hidden objects, 5 still showed a part, a few pixels through a narrow gap. 80,000 particle moves equal to the original. The mixins also apply on the start that reads the class vault. Not tested there: Windows, a real GPU, a server, shaders. These measurements were made with the same classes on top of beta.64. In beta.66 the 15 added entries are byte-identical to the ones measured, and the rest is beta.65. The pack's owner then played with beta.66 on Windows and reported that it works well (no measurements from that session).

## 1.1.0-beta.65 - VaultEventHandlers - 2026-12-22

*Superseded by beta.66.* SHA-256 `c8a7d3f3dd481b52d506f72b652c9adc684c0b1193306eb483314f2c9e2cdaad` - 561730 B - 238 entries.
* **Base:** beta.64. 12 entries change, the other 226 are byte-identical: the manifest, `mcmod.info`, the mod class (version) and the `ClassVault` classes.
* **Problem (beta.59 to beta.64):** from the second start on, holding Shift over a relic did nothing, and the other event handlers of Relics, Backhand, Hodgepodge and GTNHLib that use `@EventBusSubscriber` were dead too.
* **Cause:** GTNHLib's transformer lists those handlers as the classes go by. Classes from the vault skip the transformers, so the list was empty.
* **Fix:** classes with that annotation stay out of the vault.
* **Gates (offline, PASS on Java 21):** deterministic build, exact JAR delta, and `NotedGate`, which shows the bug in beta.64 and its absence here.
* **Live status:** PASS in the cloud, OpenJDK 21, lwjgl3ify 3.1.2, Angelica 2.2.57, Xvfb + llvmpipe. TEOF 7.6 MANUAL, single-player: with its own JARs (beta.58 + beta.59, relics-878ad99), holding Shift over a relic opens nothing on a start that reads the vault; with beta.65 it opens the relic screen on such a start (55,274 classes in the vault, 454 transformed). 34-mod client on a local Crucible: with beta.64 it worked on the start that recorded and failed on the next one, twice; with beta.65 it worked on both. Classes left to the transformers there: 51 with beta.64, 113 with beta.65, the 62 @EventBusSubscriber classes. Not tested: Windows, a real GPU, the real server.

## 1.1.0-beta.64 - MiraiFogLeak - 2026-12-22
*Superseded by beta.65.* SHA-256 `4715b3a1adefb40e1fdec6d66ad744f9460e17c08aea024b5e87054ab05a431a` - 561608 B - 238 entries.
* **Base:** beta.63. 4 entries change, 1 is added, the other 233 are byte-identical: the manifest, `mcmod.info`, the mod class (version) and the loading plugin (one register call); `MiraiFogLeakTransformer` is new.
* **Problem (TEOF 7.6):** above the clouds the HUD was washed out in the fog colour and the screen got darker; in the End the HUD was black. Angelica was suspected and is not at fault.
* **Cause:** Mirai's mixin calls `RenderHelper.enableFog()` at the start of every `EntityRenderer.setupFog`, even with its rendering disabled. Above the clouds, `renderCloudsCheck` is the last thing drawn before the HUD: it turns the fog off and then calls `setupFog(1)`, which turned it on again. The End's clouds are at y = 8, so nearly the whole dimension is above them.
* **Fix:** `enableFog()` does nothing unless Mirai is hiding the vanilla fog (`cancelFog()`), the only case its own `disableFogDuringSetup()` acts on. Any other shape of the class is left alone.
* **Kill-switch:** `-Dakashic.miraiFogLeak.disable=true`.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, `javap` comparison of the plugin, and `FogLeakGate`, which reproduces the leak with Mirai's methods and passes with the fix.
* **Live status:** PASS in the cloud: TEOF 7.6 MANUAL, OpenJDK 21, lwjgl3ify 3.1.2, Angelica 2.2.57, Xvfb + llvmpipe, single-player, the same JAR in three runs. With the kill-switch, `GL_FOG` was on when the HUD started at y = 160 and in the End, and the HUD was painted in the fog colour (grey-blue; black in the End). With the fix it was off and the HUD was drawn normally in both places, on the start that records the class vault and on the next one, which reads it. At y = 80 the fog was off in all runs. Not tested: Windows, a real GPU, a server, Distant Horizons rendering enabled, shaders.

## 1.1.0-beta.63 - WorldEntryAhead - 2026-12-22
*Superseded by beta.64.* SHA-256 `ca64d43e327b82809495ff6bb5ff9795f0d63da4f3360b0c0d316374d3a20fdc` - 558538 B - 237 entries.
* **Base:** beta.62. 16 entries change, none are added, the other 221 are byte-identical: the manifest, `mcmod.info`, the mod class (version), `ClassPrefetch`, `ClassVault` and its inner classes, `GameAccess`, `WorldEntryWarmup`, and the list of classes (reordered).
* **Problem:** beta.62 prepared the first world only while the menu was idle, for about 7 s. A player who clicked sooner met part of the old freeze, and the world entry's classes went through every transformer again on each start.
* **Fix:** the class vault goes on recording until the warm-up has loaded its classes and adds about 4,900 to the finished file. Later starts load them before the menu, without a transformer. The list follows the order of first use. Java's TLS and cipher classes load at the menu. One log line gives the time of each step of the entry.
* **Kill-switches:** the ones of beta.62, and `-Dakashic.classVault.disable=true` for the vault.
* **Limit:** the first start after the JAR or a mod changes records the vault, so it prepares less. Connecting and the chunk sending rate depend on the server.
* **Gates (offline, PASS on Java 21):** deterministic build, exact JAR delta, and beta.62's `EntryGate`.
* **Live status:** Cloud, TEOF on OpenJDK 21, lwjgl3ify 3.1.2, Xvfb + llvmpipe, Velocity with a lobby, first world entry of the session, click 2 to 4 s after the menu opens. Client held to 2 cores: longest freeze 5.9 s with beta.61, 1.7 s with beta.62, 1.4 and 1.9 s with beta.63; the last freeze over 0.7 s ends 13.8, 3.7, and 3.6 and 2.8 s after the click. On the start that records the vault: 1.7 s with beta.62, 1.8 s with beta.63. With 4 cores: 5.0 s with beta.61, 1.9 s with beta.62, 1.4 and 1.7 s with beta.63. So the gain over beta.61 is large and the one over beta.62 is within the variation between runs. Thaumcraft's table, NEI's item information and handlers match beta.61, and 858 of 52,874 kept classes differ from fresh ones, only in names made up at each start (and EntityPigZombie's hook order, random before the vault too). Rejoining, the modded server and a new local world worked. Not tested: Windows, a real GPU, the real server.

## 1.1.0-beta.62 - WorldEntryWarmup - 2026-12-22
*Superseded by beta.63.* SHA-256 `dd2ac67731acad356a788340380d46ea0b0bd9b9b1e36b2fac588d6e5496e926` - 551582 B - 237 entries.
* **Base:** beta.61. 5 entries change, 10 are added, the other 222 are byte-identical: the manifest, `mcmod.info`, the mod class (version), `ClassPrefetch` (starts the warm-up) and `StartupWaitTransformer` (registers the new transformer).
* **Problem:** after the click on the play button, terrain and a steady frame rate took long. The first world entry of a session loaded about 3,500 classes and 50 textures on the client thread, NEI built its item list on every core, and TC4Tweaks hashed Thaumcraft's item table for over a minute.
* **Fix:** those classes and textures load at the menu, on one low priority thread that pauses when a connection opens. NEI's work uses half the cores or fewer at the lowest priority, and its first list waits up to 8 s or until a screen with slots opens. TC4Tweaks' hash only walks the ranged keys (68 s to 0.9 s). omniconfig's file watcher polls every 50 ms, and a repeated SuperTic tooltip exception is printed once.
* **Kill-switches:** `-Dakashic.worldEntryWarmup.disable=true` (or `.classes=false`, `.textures=false`) and `-Dakashic.worldEntryLoad.disable=true`.
* **Limit:** connecting, the hop through the lobby and the chunk sending rate depend on the server.
* **Gates (offline, PASS on Java 21):** deterministic build, exact JAR delta, and `EntryGate` (ranged keys, NEI's low priority loop).
* **Live status:** Cloud, TEOF on OpenJDK 21, lwjgl3ify 3.1.2, Xvfb + llvmpipe, 4 cores, Velocity with a lobby and a modded server, two runs each, alternated. Lobby: longest freeze 5.2 and 5.1 s with beta.61, 1.7 and 1.2 s with beta.62; the last freeze over 0.7 s ends 13.6 and 11.2 s after the click, now 2.5 and 1.9 s. Modded server: longest freeze 3.3 and 1.8 s, now 1.2 and 2.1 s. FPS still dips between about 10 and 20 s in the lobby, while NEI builds its list. Thaumcraft's table, NEI's item information and the kinds of log errors match beta.61. Rejoining, a new local world and a click as soon as the menu opens worked. Not tested: Windows, a real GPU, the real server.

## 1.1.0-beta.61 - HologramWatcherGuard - 2026-12-22
*Superseded by beta.62.* SHA-256 `2d0c75c6ad2987f91a5fc2737baf430f25e244b9982e32d40095a9a18293261a` - 498852 B - 227 entries.
* **Base:** beta.60. 4 entries change, 0 are added, the other 223 are byte-identical: the manifest, `mcmod.info`, the mod class (version) and `HologramFastPath`.
* **Problem:** crash on a server on 2026-12-21, `ClassCastException: Short cannot be cast to Byte` in `DataWatcher.getWatchableObjectByte` <- `Entity.isInvisible` <- DragonAPI's `EntityInvisibilityDeRenderEvent` <- `HologramFastPath.renderLines`. The horse of one hologram line had a `Short` in slot 0 of its data watcher (the entity flags). The client keeps whatever type a metadata packet carries. No class in the mods of TEOF 7.6 writes a `Short` there by a constant slot number, so the server is the likely source; that is not confirmed.
* **Fix:** the line's flags are checked every tick and before it is drawn; a wrong type is reset to 0, so other mods can read them too. A wrong type in the line's other data (name, name shown, age) skips that line until the right value arrives. The first five cases are logged with every value received (`Hologram fast path: wrong data type on hologram line ...`).
* **Limit:** covers hologram text lines, not other entities.
* **Gates (offline, PASS on Java 8 and 21):** deterministic build, exact JAR delta, and `WatcherGate`, which reproduces the crash with the class shipped until beta.60 and passes with the new one.
* **Live status:** PASS in the cloud: TEOF 7.6 MANUAL, OpenJDK 21, lwjgl3ify 3.1.2, Xvfb + llvmpipe, a single-player world with 300 HolographicDisplays-style lines and one of them given a `Short` in slot 0 every 40 ticks. beta.59 crashed on the first bad packet with the reported stack; beta.61 took 8, logged 5, kept drawing the lines, and finished the run without a crash. Not tested: Windows, the real server.

## 1.1.0-beta.60 - AngelicaRgb257 - 2026-12-22
*Superseded by beta.61.* SHA-256 `272e415eda42562a13be4a889a2240fbaaf7dac678d5021b8d23b37dc0a041d0` - 497848 B - 227 entries.
* **Base:** the beta.59-ClassVault JAR shipped by TEOF 7.6, stored in the version folder. Seven entries change: the manifest, `mcmod.info`, the mod class and the four classes of `RgbFontBridge` and `AngelicaDecorationPostProcessor`. The other 220 are byte-identical.
* **Problem 1 (TEOF 7.6, Angelica 2.2.57):** every RGB colour was drawn with the nearest legacy colour. Angelica moved `getListMode()` out of `GLStateManager`, so the RGB bridge used its 16-colour fallback for all text.
* **Fix 1:** the bridge also looks in `GLSMDraws` and `DisplayListManager`.
* **Problem 2:** struck-through spaces were invisible (`unsupported drawString fingerprint 6c03...`).
* **Fix 2:** decoration profile of Angelica 2.2.57.
* **Gates (offline, PASS):** deterministic build, exact JAR delta, the RGB bridge and both decoration gates with `-Xverify:all` on Java 8 and 21, on the real Angelica 2.2.57 and 2.2.40.
* **Live status:** TEOF 7.6 MANUAL on Java 21 (Xvfb + llvmpipe): RGB and separator lines drawn in a test screen and in a local copy of the lobby. A test on a player's PC is pending.

## 1.1.0-beta.59 - ClassVault - 2026-12-21
*Superseded by beta.60.* SHA-256 `112aad257857134164403c7ff073987d3c5a6e7e12a2d9ec771916393ee20826` - 496899 B - 227 entries.
* **Base:** beta.58. 5 entries change, 11 are added, the other 211 are byte-identical. Java 21 only: `ClassVault` keeps the finished classes of a start and reuses them while the pack stays the same. Kill-switch: `-Dakashic.classVault.disable=true`. Timings and checks: the build's README.

## 1.1.0-beta.58 - FasterStartup2 - 2026-12-21
*Superseded by beta.59.* SHA-256 `11a35d94ad28a175cd42c7183aff1fe095a419d7fc267425862d7d78c9f81eab` - 470032 B - 216 entries.
* **Base:** beta.57. 5 entries change, 5 are added, the other 206 are byte-identical. `ClassPathIndex`, `ClassPrefetch` and `StartupSampler`; interface checks only on edited classes. Switches, timings and checks: the build's README.

## 1.1.0-beta.57 - FasterStartup - 2026-12-21
*Superseded by beta.58.* SHA-256 `00c5d355af3fbba465afe25b26e2ea8f908ed182ebca207984b845108518cb3e` - 455859 B - 211 entries.
* **Base:** beta.56. 4 entries change, 9 are added, the other 198 are byte-identical. `StartupScanGate` (kill-switch `-Dakashic.startupScanGate.disable=true`) and `StartupWaitTransformer` (`-Dakashic.startupWait.disable=true`). Timings and checks: the build's README.

## 1.1.0-beta.56 - Java21StitchCacheJourneyMap - 2026-12-21
*Replaces beta.55 in the client and the server.* SHA-256 `cbf6cf47e3885c3ffb496b9d51a8f33656d5eebce5e9efd4903d1dae145ad1f2` - 439581 B - 202 entries.
* **Base:** the released beta.55 JAR. Five entries change: the manifest, `mcmod.info`, the mod class, the loading plugin (one register call) and `StitchLayoutCache` (one guard call). Three classes are added. The other 194 are byte-identical.
* **Problem 1 (TEOF 7.4 on Java 21, Angelica 2.2.47):** every block was flat teal. The stitch layout cache file written by a Java 8 run HIT under Java 21, so the block atlas used the wrong rectangles (`BlocksAtlasBatch fail-open ... rect=-1,-1`).
* **Fix 1:** `StitchLayoutCache.isEnabled()` returns false on Java 9+ (`StitchCacheJavaGuard`). No JVM argument is needed. Java 8 is unchanged and cache files are kept. Kill-switch: `-Dakashic.stitchCacheJavaGuard.disable=true`.
* **Problem 2:** joining a saved world ended in "Connection Lost" with `AbstractMethodError: ...Jm12NbtOps.getBooleanValue`. GTNHLib's DataFixerUpper-J8 10.0.21 overrides JourneyMap 6.0.2's embedded DFU, and in it `DynamicOps.getBooleanValue` is abstract.
* **Fix 2:** `JourneyMapBooleanOpsTransformer` runs on the client and the server. It adds the missing method to `Jm12NbtOps` with the old default's behaviour. Kill-switch: `-Dakashic.journeyMapBooleanOps.disable=true`.
* **Gates (offline, PASS):** deterministic build, exact JAR delta, `javap` comparison of both edited methods, and runtime gates with `-Xverify:all` on Java 8 and Java 21 (cache on/off by Java version and flags; JourneyMap stub reproduces the `AbstractMethodError`, then answers correctly once patched, on both DataResult shapes).
* **Live status:** TEOF 7.4 MANUAL on Java 21 (lwjgl3ify 3.1.2, Xvfb + llvmpipe) with no `-Dakashic.*` argument, the original JourneyMap JAR and the Java 8 cache file present. Result: `StitchLayoutCache MISS sprites=21465 fingerprint=13621781e244`, textured blocks, saved world joined, `JourneyMap getBooleanValue fix applied`. A test on a player's PC is pending.

## 1.1.0-beta.55 - CreativeTabIconGuard - 2026-12-05
*Replaces beta.54 in the client.* SHA-256 `93c302c3e12c9210b9b8679f98f4529de665cb7a5480907ed0d98e1a906d6837` - 433811 B - 199 entries.
* **Base:** the original beta.54-ChromaShadowGuard Actions artifact. The Chroma transformer, loading plugin and all other inherited patch code remain byte-identical. The three changed entries register the new mixin and update version metadata.
* **Fix:** skips drawing a creative inventory tab icon and its overlay when its stack or item is null. The tab background and render cleanup keep running. The log records the tab label and class once per affected tab.
* **Gates (offline, PASS):** exact JAR delta, Java 8 with UniMixins 0.3.1 on the client (SRG and MCP) and server side (mixin inactive).
* **Live status:** full modpack test pending.

## 1.1.0-beta.54 - ChromaShadowGuard - 2026-11-30
*Replaces beta.53 in the client.* SHA-256 `d25e414fd3f439027059cf86e20a31be24f70e53a053e7efdebda227b1d3958a` - 431646 B - 197 entries.
* **Base:** beta.53 (4 entries changed, 1 added, the other 192 byte-identical).
* **Problem (TEOF client, crash report 2026-11-29):** pre-init stopped with `NoClassDefFoundError:
  electroblob/wizardry/entity/construct/EntityForcefield` in `WizardryRegistry.registerEntities`, caused by
  `InvalidMixinException: @Shadow field ownerName was not located in the target class ...EntityForcefield` in
  `mixins.akashicchroma.late.json:compat.emp.WizardryForcefieldMixin`.
  * Akashic Chromatic Expansion 1.33.2 adds that mixin whenever Wizardry is loaded, in a `"required": true` config.
  * It shadows `ownerName` / `ownerCache`, fields of the server's Wizardry build; the client's Electroblob's Wizardry
    1.1.6 does not have them (upstream 1.7.10 keeps the owner in `EntityMagicConstruct`).
* **Fix (`ChromaShadowGuardTransformer`, client only, `@MixinSafeTransformer`, registered last):** armed when
  `mixins.akashicchroma.late.json` is on the class path.
  * In every mixin class of `br.com.redeakashic.chromaabilities.mixin`, a `@Shadow` field that none of its targets has
    (installed classes, read unchanged) becomes the mixin's own private non-final field `akashicpatcher$<name>`, with
    every access in the mixin; it stays empty, so `WizardryForcefieldMixin` finds no owner and does nothing on the
    client (its logic is server-only). Nothing else changes; with the server's Wizardry nothing is touched.
  * Fails closed per field (no readable target, present in some targets only, other type, static); ASM verifier.
  * Kill-switch `-Dakashic.chromaShadowGuard.disable=true`.
* **Gates (offline, PASS):** deterministic build; plugin: only `getASMTransformerClass` differs; registration: client =
  beta.53's + the transformer last, server = beta.53's; Mixingasm trusts it (real UniMixins 0.3.1).
  `ChromaShadowGuardGate` under `-Xverify:all` on the real Akashic Chromatic Expansion 1.33.2 mixin sources: patched
  with the upstream 1.7.10 `EntityForcefield` shape (and a `@Shadow @Final` field missing from
  `ContainerPlayerInventory`); untouched with the server's shape, a field of another type, the kill-switch, no addon
  config, beta.53.
* **Live status:** pending (gate in its checkpoint). Proper fix: in the addon, register `WizardryForcefieldMixin` on the
  dedicated server only.
* **Evidence:** checkpoint, build-audit.

## 1.1.0-beta.53 - NeoStatesDragonApiWaterPass - 2026-11-16
*Replaces beta.52 in the client.* SHA-256 `17ab2facd1e35ef1871987731e6ca4bbf9a0b68237d3d29dd0a23e18084905e3` - 426176 B - 196 entries.
* **Base:** beta.52 (4 entries changed, 2 added, the other 190 byte-identical).
* **Problem (TEOF 5.6, Intel HD Graphics 2000):** the launcher's compatibility mode leaves Angelica out for GPUs without
  OpenGL 3.3; the client then stopped in pre-init with `Critical injection failure ... MixinWorldRenderer_WaterPass ...
  Scanned 0 target(s)`.
  * Neo States adds `MixinWorldRenderer_WaterPass` only without Angelica: a required `@WrapOperation` on
    `Block.getRenderBlockPass()` in `WorldRenderer.updateRenderer` (holder blocks ask for the translucent pass).
  * DragonAPI's coremod rewrites that call into `RenderBlockAtPosEvent.getMaxRenderPass(block, x, y, z)`, which calls
    `getRenderBlockPass()` itself: the wrap finds no target.
* **Fix (`NeoStatesWaterPassTransformer` + `NeoStatesWaterPassHooks`, client only, `@MixinSafeTransformer`, registered
  last):** armed only with Neo States and DragonAPI and no Angelica, for the Neo States shape it knows.
  * Neo States' mixin: that `@WrapOperation` gets `require = 0` (nothing else changes).
  * DragonAPI's `getMaxRenderPass`: its `block.getRenderBlockPass()` value goes through `waterPass(pass, block)`
    (`pass < 1` and `NeoStates.canHoldWater(block)` -> 1), the same rule at the same place.
  * Fails closed on exact names, descriptors, annotation values and one site; ASM verifier.
  * Kill-switch `-Dakashic.neoStatesWaterPass.disable=true`.
* **Gates (offline, PASS):** deterministic build; plugin: only `getASMTransformerClass` differs; registration: client =
  beta.52's + the transformer last, server = beta.52's; Mixingasm trusts it (real UniMixins 0.3.1).
  `NeoStatesWaterPassGate` under `-Xverify:all` on the real Neo States 0.1.0-alpha.10 mixin source and DragonAPI V33b's
  hook shape: patched with both mods and no Angelica; untouched with the kill-switch, Angelica 2.2.40, no DragonAPI, an
  upstream-fixed Neo States, and beta.52.
* **Real client (launcher end-to-end, TEOF 5.6, Mesa capped at OpenGL 3.1, compatibility mode, pack's Neo States
  0.1.0-alpha.10):** `armed`, both `applied` lines, then `Forge Mod Loader has successfully loaded ... mods`; with
  beta.52 the same run stops at the injection failure.
* **Evidence:** checkpoint + build audit + tools + tests in
  `versions/Akashic-ThePatcher-1.1.0-beta.53-NeoStatesDragonApiWaterPass/`.

## 1.1.0-beta.52 - HeldItemCullBox - 2026-11-05
*Replaces beta.51 in the client.* SHA-256 `9fb5ae22c89be71919d31b584f138668448271af78d0b383b72e8ed9cf5059af` - 419456 B - 194 entries.
* **Base:** beta.51 (4 entries changed, 3 added, the other 187 byte-identical).
* **Problem (AkashicFishing 3D rods, TEOF 4.8):** another player's 3D fishing rod vanished at the side of the screen,
  leaving vanilla's black line.
  * An entity is drawn only when its own box is in view: vanilla `RenderGlobal.renderEntities` tests
    `isBoundingBoxInFrustum(entity.boundingBox)`, and Angelica's `CeleritasWorldRenderer.isEntityVisible` tests the same
    box against the visible chunk sections.
  * A player's 0.6-block box leaves the view while the 2-3 block rod in its hand is still in it.
  * The line is drawn by the hook, a separate entity; with no rod drawn, Kunftig's captured tip expires and the line
    falls back to the hand.
* **Fix (`HeldItemCullTransformer` + `HeldItemCullHooks`, client only, registered last):**
  * Both frustum tests of `renderEntities` (the entity and its leash holder) and Angelica's `isEntityVisible` read the
    box through `cullBox(entity, box)`.
  * `cullBox` returns the same box, or a copy grown by 3 blocks (`-Dakashic.heldItemCull.margin`) when the entity is
    living and holds an item whose `IItemRenderer` handles `EQUIPPED`. The entity's own box is never changed.
  * No branch is added. Fails closed on the exact sites (2 / 1) and runs the ASM verifier.
  * Kill-switch `-Dakashic.heldItemCull.disable=true`.
* **Gates (offline, PASS):**
  * Deterministic build; plugin: only `getASMTransformerClass` differs; registration: client = beta.51's +
    the transformer last, server = beta.51's.
  * `HeldItemCullGate` under `-Xverify:all`, on shapes of both methods. Drawn: a player just outside the view with a
    3D item, and a mob on its leash. Not drawn: empty hand, an item without an `EQUIPPED` renderer, a plain item, a
    player far out, a non-living entity. The boxes are untouched. beta.51, the kill-switch and another
    `renderEntities` shape stay as before.
  * The real `CeleritasWorldRenderer` of Angelica 2.2.37 and 2.2.40 is patched once and verifies.
* **Real client (headless TEOF 4.8, Angelica 2.2.43, harness "edge" mode):**
  * Both classes are patched, and the first grown box is for `EntityOtherPlayerMP` holding `ItemFishingRod`.
  * beta.51: the rod vanishes once the body leaves the view. beta.52: the rod and the line from its tip stay until the
    rod itself leaves the view.
* **Evidence:** checkpoint + build audit + tools + tests in `versions/Akashic-ThePatcher-1.1.0-beta.52-HeldItemCullBox/`.
* **Live status:** real headless client as above; pending in the players' pack (gate in the checkpoint).

## 1.1.0-beta.51 - GeckoAnimationCopy - 2026-11-04
*Superseded by beta.52 (held item cull box).* SHA-256 `5e2fce966fa780f54a5405980636cb35027ea9c7b1f536482e65441d85e871f1` - 412200 B - 191 entries.
* **Base:** beta.50 (4 entries changed, 1 added, the other 186 byte-identical).
* **Problem (frame spikes, AkashicFishing 3D rods drawn by Kunftig through GeckoLib Unofficial 1.7.10 1.0.4):** the most animated rod stutters every few seconds. `AnimationController.setAnimation` copies every `Animation` it starts with `Animation.copy`, a deep copy by serialization (`ObjectOutputStream` -> Base64 -> `ObjectInputStream`), and the port restarts each looping animation through `setAnimation` at every loop. Measured in a TEOF 4.8 client: 74-118 ms and 17-25 MB per copy for the 2,952-keyframe aura (every 4 s), 36 ms for the 239-keyframe fight loop (every 2 s).
* **Fix (`GeckoAnimationCopyTransformer`, both sides, registered last):** `copy`'s body becomes a field copy (null stays null; a new `Animation` with every instance field assigned). The copy keeps its own loop type; the keyframe lists are shared, which GeckoLib only reads, and `AnimationController.process` already swaps the copy for the model's shared cached animation on the next frame. Fails closed on the exact shape (static `copy` with the exact descriptor calling `writeObject` and `readObject`, public no-argument constructor) and runs the ASM verifier. Kill-switch `-Dakashic.geckoAnimationCopy.disable=true`.
* **Gates (offline, PASS):** deterministic build; plugin: only `getASMTransformerClass` differs; registration client/server = beta.50's + the transformer last; `GeckoAnimationCopyGate` under `-Xverify:all` on a GeckoLib 1.0.4 shape with 3,000 keyframes: same values, own loop type, `copy(null)` null, lists shared, 48,973 µs -> 18 µs; beta.50, the kill-switch and a different `copy` shape stay untouched.
* **Real client (headless TEOF 4.8):** `GeckoLib animation copy fix applied: ... (field copy of 7 field(s))`; the aura copy went from 81 ms / 18 MB to 0.00 ms / 0.00 MB; the rods' render harness (36 screenshots, every state) runs as with beta.50, no GeckoLib or Kunftig exception.
* **Not fixed:** the one-time hitch when a rod with the animated aura is first shown (8 texture frames uploaded once, 16 MB allocation each in 1.7.10's `TextureUtil`).
* **Evidence:** checkpoint + build audit + tools + tests in `versions/Akashic-ThePatcher-1.1.0-beta.51-GeckoAnimationCopy/`.
* **Live status:** real headless client as above; pending in the players' pack (gate in the checkpoint).

## 1.1.0-beta.50 - RecipeIndex - 2026-11-02
*Superseded by beta.51 (GeckoLib animation copy).* SHA-256 `2b746b0f70cc009b11192c3624ad7eaf05d177c6341dc9af99d03e256603f948` - 408516 B - 190 entries.
* **Base:** beta.49 (4 entries changed, 6 added, the other 180 byte-identical).
* **Problem (boot time, TEOF 5.5):** a JFR profile of the client boot put 9.7% of the main thread's Java samples in Thaumcraft's `ThaumcraftCraftingManager.generateTags` (RotaryCraft, Thermal, MFR, ChromatiCraft, Extra Utilities and others call it while registering aspects) and 5.4% in Eln's `CraftingRecipes.recipeExists` (`checkRecipe`, which only logs items without a recipe). Both walk the whole crafting recipe list (~16,500 recipes) once per item.
* **Fix (`RecipeIndexTransformer` + `RecipeIndexHooks`, both sides, registered last):**
  * **Thaumcraft:** `generateTagsFromCraftingRecipes` gets the recipe list filtered by output item. Trusted recipes are the four plain classes and subclasses that keep their `getRecipeOutput`; untrusted recipes stay in every list. Same recipes, same order; the method reads the list only with `get(i)`/`size()`.
  * **Eln:** `checkRecipe`'s `recipeExists` calls are answered from an index of outputs and ore ids built per `checkRecipe` call; any exception-dependent case runs the original loop.
  * Indexes rebuild when the list changes and switch off on any error.
  * Kill-switches `-Dakashic.thaumcraftRecipeIndex.disable=true`, `-Dakashic.elnRecipeCheckIndex.disable=true`; `-Dakashic.recipeIndex.verify=true` checks every answer against a full scan.
* **Gates (offline, PASS):** deterministic build; plugin: only `getASMTransformerClass` differs; registration client/server = beta.49's + the transformer last; `RecipeIndexGate` under `-Xverify:all`: shapes of both methods give identical answers as compiled and through the shipped transformer (3,840 Thaumcraft queries on mutated random lists with trusted/overriding/untrusted recipe classes; 6 Eln lists with ore ids, null items and a throwing `getDamage`); verify mode 0 failures; beta.49 and the kill-switches untouched.
* **Real client (headless TEOF 5.5):**
  * Verification boot: 775+ Thaumcraft calls and 373 Eln checks compared with full scans, 0 failures.
  * Each Thaumcraft call now gets 18% of the list.
  * A/B (3+3 alternating boots): Eln's PostInit callback 4.4 s -> below 1 s; RotaryCraft, Extra Utilities, Thaumcraft and Thermal Foundation together 2-3 s less. About 6-7 s per boot, inside the whole-boot noise (±25 s).
* **Evidence:** checkpoint + build audit + tools + tests in `versions/Akashic-ThePatcher-1.1.0-beta.50-RecipeIndex/`.
* **Live status:** real headless boots as above; pending in the players' pack (gate in the checkpoint).

## 1.1.0-beta.49 - BlockIconCrossDeps - 2026-11-01
*Superseded by beta.50 (recipe indexes).* SHA-256 `c0b533a9756eb7b26b3ba050226dbc2a4c953d7ad9d222a7016ce14963fd2fef` - 394231 B - 184 entries.
* **Base:** beta.48 (4 entries changed, none added or removed, the other 180 byte-identical).
* **Incident (TEOF 5.5 headless test client, 2026-11-01, beta.48):** one boot aborted the texture reload with `Parallel block icon registration failed`: `NullPointerException` in `BlockSandStone.getIcon`, called from Et Futurum's `BlockRedSandstoneSlab.registerBlockIcons` on a worker of the hybrid async icon loader.
* **Root cause (`CompatHooks`, the same class from beta.34 to beta.48):** the slab reads vanilla sandstone's icon while registering its own; only blocks under five compatibility roots (Chisel, Mekanism, MFR, CoFH) run on the client thread, so the slab ran on a worker, possibly before sandstone's job had set its icon. A timing race that can hit any player. A bytecode scan of the pack's 215 jars found 28 block classes with the same pattern (Et Futurum, ChromatiCraft, ReactorCraft, RotaryCraft, Twilight Forest, Magic Bees, Botania, Thaumic Horizons, Extra Utilities).
* **Fix (`src/.../CompatHooks.java` = the beta.34 source + this, compiled in the build):** blocks of those 28 classes, or of a subclass, run on the client thread; the hybrid loop then first waits for every job submitted before them, and the blocks they read come earlier in the registry. Log `Main-thread icon fallback activated for cross-dependent block <class> ...` once per class; telemetry gains `crossDependentSyncBlocks`. Kill-switch `-Dakashic.iconCrossDeps.disable=true` (exactly beta.48's decisions).
* **Gates (offline, PASS):** deterministic build; `HooksDiff`: the methods beta.48 had are unchanged except `<clinit>`, `beginReload`, `shouldRunBlockSynchronously`, `telemetry`; `CrossDepsGate` under `-Xverify:all` through the shipped class: beta.48 sends the slab to a worker and a replay of the mixin's block loop reads null; beta.49 keeps it (and a subclass) on the client thread, leaves unlisted and vanilla blocks parallel, the replay reads the icon; the kill-switch gives beta.48's results.
* **Evidence:** checkpoint + build audit + tools (build, scanner) + tests in `versions/Akashic-ThePatcher-1.1.0-beta.49-BlockIconCrossDeps/`.
* **Live status:** two real boots of TEOF 5.5 in the headless client (same instance as beta.48): menu reached, no `Parallel block icon registration failed`, the 25 listed classes present in the pack logged their fallback (`crossDependentSyncBlocks=36`), block icon registration time within the run-to-run noise of beta.48. Pending in the players' pack (gate in the checkpoint).

## 1.1.0-beta.48 - BackhandProxyReturn - 2026-10-31
*Superseded by beta.49 (block icon race).* SHA-256 `b750f8109dff722e2f91195573d5c80668555553645ee621fed0e95c6f4253e5` - 392702 B - 184 entries.
* **Base:** beta.47 (4 entries changed, none added or removed, the other 180 byte-identical).
* **Incident (player log 2026-10-31, client on beta.43; the Backhand class is the same from beta.35 to beta.47):** behind the Velocity proxy, Forge backend -> vanilla lobby (Paper 1.21.1 + ViaVersion) -> back to the backend on the same connection: after the return Backhand logged `remote FML mod list captured: type=MODDED ... proof=6/6` and then `join game/backend switch: type=TRANSITION ... offhandAllowed=false`, so the offhand stayed blocked for the rest of the session (fresh connections end with `join game consumed fresh FML capability proof: type=MODDED` and were fine). The player's actual complaint in that session was a black screen after the return; that is **not** explained by this defect (see the checkpoint and OPEN-ISSUES).
* **Root cause (`BackhandGuardHooks`):** after the lobby JoinGame the state is `TRANSITION` with `awaitingJoinGame=false`; the backend's mod list then takes `captureRemoteModMap`'s promotion branch, which sets MODDED **and marks the new proof consumed**; the backend's JoinGame, forwarded by the proxy right after, finds no fresh proof and `onJoinGamePacket` goes back to `TRANSITION`, clearing the capability. The HandshakeReset hook that would set `awaitingJoinGame` did not fire in that log.
* **Fix (`tools/PatchBeta48Backhand.java`, ASM, fail-closed on the exact class bytes):** new field `akashic$proofJoinSerial` (the JoinGame count when the last mod list was captured); `onJoinGamePacket`'s freshness test becomes `akashic$freshProofLocked()`: the old test, or a MODDED state whose mod list was captured after the previous JoinGame. A JoinGame without a new mod list still never reuses a proof. Kill-switch `-Dakashic.backhandProxyReturn.disable=true` (exactly the beta.47 test).
* **Gates (offline, PASS):** deterministic build; `HooksDiff`: one field and one method added, only `captureRemoteModMap` and `onJoinGamePacket` changed; `BackhandGate` under `-Xverify:all` replays the log's event order through the shipped classes: beta.47 reproduces the defect, beta.48 keeps MODDED/offhand on the return and drops to TRANSITION on later JoinGames without a mod list, the kill-switch gives beta.47's results.
* **Evidence:** checkpoint + build audit + tools + tests in `versions/Akashic-ThePatcher-1.1.0-beta.48-BackhandProxyReturn/`.
* **Live status:** pending in the pack (gate in the checkpoint).

## 1.1.0-beta.47 - BaublesApiAngelicaLookup - 2026-10-30
*Superseded by beta.48 (Backhand proxy return).* SHA-256 `e137855579a9950377ac24a538f744c6df9879a7a042e61e7f97860b60563c0f` - 392607 B - 184 entries.
* **Base:** beta.46 (4 entries changed, 3 added, the other 177 byte-identical).
* **Incident 1:** a PC player's game crashes (CoreTweaks catches it) when Et Futurum Requiem's elytra goes into a bauble slot: `java.lang.NoSuchMethodError: baubles.api.expanded.IBaubleExpanded.onSlotContentsChanged(ItemStack, EntityLivingBase)V at baubles.common.container.SlotBauble.func_75218_e(SlotBauble.java:85)`.
* **Root cause 1:** Baubles Expanded 2.2.26 added that default method and calls it from `SlotBauble`; the `IBaubleExpanded` loaded is an older copy embedded in another jar earlier on the class path (several jars embed `baubles.api`; the log does not name the source, `akashicbaubleslayout-1.0.0.jar` is the first suspect). EFR's elytra and lanterns implement `IBaubleExpanded`, so they reach the call.
* **Fix 1:** `BaublesExpandedApiTransformer` (both sides): a loaded `IBaubleExpanded` without the method gets 2.2.26's empty `public default void onSlotContentsChanged(ItemStack, EntityLivingBase)`; the WARN names every jar carrying the class, the first being the copy in use. The real 2.2.26 copy is untouched. Kill-switch `-Dakashic.baublesExpandedApi.disable=true`.
* **Incident 2:** a phone player (and the PC player's log too) crashes when the inventory draws the player wearing an Adventure Backpack: `ExceptionInInitializerError` at `br.com.akashic.backpackcompat.client.RenderHooks.renderPart`, `Missing GL API glPushMatrix in class com.gtnewhorizons.angelica.glsm.GLStateManager`; on the phone it was followed by `OutOfMemoryError` and an Android ANR.
* **Root cause 2:** Angelica 2.2.40 moved most GL entry points out of `GLStateManager` (918 -> 86 public static methods; owners listed in `GLSMOwners.METHODS`); AkashicBackpackCompat 1.0.0-rc1 resolves them reflectively with `Lookup.findStatic(GLStateManager, ...)`, which Angelica's call redirection cannot rewrite.
* **Fix 2:** `AngelicaGlLookupTransformer` (client): `GlApi`'s `Lookup.findStatic` calls go through `AngelicaGlLookupHooks.findStatic`, which resolves a method missing from `GLStateManager` in the class `GLSMOwners` names. Kill-switch `-Dakashic.angelicaGlLookup.disable=true`.
* **Gates (offline, PASS):** deterministic build; plugin: only `getASMTransformerClass` differs; registration: client = beta.46's + both, server = beta.46's + the Baubles guard; on the real 2.2.22 `IBaubleExpanded` exactly the empty default method is added (idempotent), 2.2.26 / beta.46 / kill-switch untouched; with `-Xverify:all` the elytra in a bauble slot reproduces the `NoSuchMethodError` on beta.46 and passes on beta.47 (overriding baubles still called); with real Angelica 2.2.40 a GlApi shape reproduces `Missing GL API glPushMatrix` on beta.46 and resolves in `GLSMMatrices`/`GLSMEnable` on beta.47; on 2.2.37 nothing changes.
* **Evidence:** checkpoint + build audit + tools + tests in `versions/Akashic-ThePatcher-1.1.0-beta.47-BaublesApiAngelicaLookup/`.
* **Live status:** pending in the pack (gate in the checkpoint).

## 1.1.0-beta.46 - ProjectorOffhandGuard - 2026-10-29
*Superseded by beta.47 (Baubles API guard, Angelica GL lookup bridge).* SHA-256 `e813946b3b4ead550dc38ae147ae60a7454ddaa338e81fee332e6a74ad7306d5` - 384631 B - 181 entries.
* **Base:** beta.45 (4 entries changed, 2 added, the other 175 byte-identical).
* **Incident:** the beta.45 player's client crashes in the Thermos server: `java.lang.ArrayIndexOutOfBoundsException: 36` at `flaxbeard.immersivepetroleum.client.projector.ProjectorClient.selectedView(ProjectorClient.java:50)`, called by its `RenderGameOverlayEvent.Text` handler `overlay` (crash report 2026-10-29 21:09, beta.43).
* **Root cause:** the pack's Immersive Petroleum backport (0.1.0-alpha.10 catalyst WIP) returns `VIEWS[mc.thePlayer.inventory.currentItem]` with `VIEWS = new ProjectorView[9]`. Backhand 1.8.13 appends the offhand as slot 36 of `mainInventory` and points `currentItem` at it while it runs an offhand action, so the HUD text drawn in that window indexed `VIEWS[36]`.
* **Fix:** new client transformer `ProjectorSlotTransformer` (registered last): the single `AALOAD` of `selectedView` becomes `ProjectorSlotHooks.view(VIEWS, slot)` + `CHECKCAST ProjectorView`, which answers `null` ("no projection held", already handled by `overlay`) for a slot outside the array and logs one warning. Kill-switch `-Dakashic.projectorSlotGuard.disable=true`.
* **Also diagnosed (not a ThePatcher fix):** the player's other install (beta.42, Hodgepodge 2.7.189) is dropped by the lobby every time with `DecoderException: java.io.EOFException` in `S35PacketUpdateTileEntity` and then `Bad packet id 91`: Hodgepodge 2.7.194 added a leading byte to the S35 NBT field (`directTileEntityArraySerialization`, default on), the sender has it and 2.7.189 does not; `91` is the low byte of the real NBT length, read as a packet id. Fix: the pack's Hodgepodge (2.7.219) on the client.
* **Gates (offline, PASS):** deterministic build; plugin: only `getASMTransformerClass` differs; client registration = beta.45's + the new transformer last, server unchanged; on the real `ProjectorClient` of the pack's Immersive Petroleum only `selectedView` changes (`AALOAD` -> hook + `CHECKCAST`, fed by `GETFIELD currentItem`, followed by `ARETURN`), all methods verify, a second pass is a no-op, and beta.45 / kill-switch / server leave it unchanged; on a shape run with `-Xverify:all` slots 0..8 keep their projection and slots 36 / -1 / 9 give `null` instead of the original `ArrayIndexOutOfBoundsException`.
* **Evidence:** checkpoint + build audit + tools + tests in `versions/Akashic-ThePatcher-1.1.0-beta.46-ProjectorOffhandGuard/`.
* **Live status:** pending in the pack (gate in the checkpoint).

## 1.1.0-beta.45 - AgriCraftIrrigationGuard - 2026-10-29
*Superseded by beta.46 (Immersive Petroleum projector guard).* SHA-256 `d2b5e3076881cba1c8f5d1179c75b126574a16c269dce17768bc5104a93fe035` - 380277 B - 179 entries.
* **Base:** beta.44 (4 entries changed, 2 added, the other 173 byte-identical).
* **Incident:** a player cannot join the server: after the lobby, the switch to the Forge backend ends with "Connection Lost - Fatally missing blocks and items"; the log lists `Found a missing id from the world AgriCraft:waterChannelFull` (and `waterChannel`, `channelValve`, `waterTank`, `sprinkler`) and `Failed to connect to server: there are 10 missing blocks and items`.
* **Root cause:** AgriCraft 1.7.10 only registers its five irrigation blocks when `config/agricraft/Configuration.cfg` has `"Disable Irrigation"=false`; that player's file says `true`, the server has the blocks, and FML refuses a client that lacks ids the server has.
* **Fix:** new client transformer `AgriCraftIrrigationTransformer` (registered last): the single write of `ConfigurationHandler.disableIrrigation` goes through `AgriCraftIrrigationHooks.clientIrrigationDisabled`, which stores `false` (warning logged once when the file said `true`). Extra client blocks never fail FML's handshake, so this matches a server with or without irrigation. Kill-switch `-Dakashic.agricraftIrrigation.disable=true`.
* **Gates (offline, PASS):** deterministic build; plugin: only `getASMTransformerClass` differs; client registration = beta.44's + the new transformer last, server unchanged; on the real AgriCraft 1.5.0 `ConfigurationHandler` exactly one instruction is added between `Configuration.getBoolean` and `PUTSTATIC disableIrrigation`, all methods verify, a second pass is a no-op, and beta.44 / kill-switch / server leave it unchanged; on a shape run with `-Xverify:all` `"Disable Irrigation"=true` stores `false` (also after a config reload) and the neighbouring fields keep their values.
* **Evidence:** checkpoint + build audit + tools + tests in `versions/Akashic-ThePatcher-1.1.0-beta.45-AgriCraftIrrigationGuard/`.
* **Live status:** pending in the pack (gate in the checkpoint).

## 1.1.0-beta.44 - Angelica240Decoration - 2026-10-29
*Superseded by beta.45 (AgriCraft irrigation guard).* SHA-256 `de1822940a65eef3a83297822a0fca143562dcda1afedae84cc2ce13d1064027` - 376644 B - 177 entries.
* **Base:** beta.43 (4 entries changed, the other 173 byte-identical).
* **Incident:** after updating Angelica to 2.2.40, the struck-through separators of the NecroTempus tab list header are cut short on the right; the log says `Angelica whitespace decoration fix skipped: unsupported drawString fingerprint dba827d8...`.
* **Root cause:** Angelica 2.2.40 still has the whitespace decoration bug (spaces advance `curX` without moving `underlineEndX`/`strikethroughEndX`), but its `drawString` was rewritten, so the fail-closed post-processor has no profile for it (fingerprint `dba827d8...`, locals `curX=12`, `underlineEndX=46`, `strikethroughEndX=49`).
* **Fix:** `AngelicaDecorationPostProcessor` gains the 2.2.40 profile and recognises that layout in `hasEndpointFix(MethodNode)` (bytecode-level edit, `tools/PatchBeta44Classes.java`, as beta.38 did for 2.2.37).
* **Gates (offline, PASS):** deterministic build; only `<clinit>` and `hasEndpointFix(MethodNode)` differ; on Angelica 2.2.40 beta.43 reproduces the pack's warning and beta.44 installs the fix (all methods verify, exactly one site in the whitespace branch, idempotent); on 2.2.37 / 2.2.23 / 2.2.18 the output is byte-identical to beta.43's.
* **Evidence:** checkpoint + build audit + tools + tests in `versions/Akashic-ThePatcher-1.1.0-beta.44-Angelica240Decoration/`.
* **Live status:** pending in the pack (gate in the checkpoint).

## 1.1.0-beta.43 - HologramFastPath - 2026-10-26
*Superseded by beta.44 (Angelica 2.2.40 decoration profile).* SHA-256 `38f97b919e59011c9ee4fdf0829e958c3b5a3828e68aa25177dbad5b685da59a` - 376566 B - 177 entries.
* **Base:** beta.42 (4 entries changed, 4 added, the other 169 byte-identical); `lineage_composition` checks that everything beta.38..43 added or changed is in it.
* **Incident:** with HolographicDisplays 2.2.6 on the server, FPS collapses where there are many holograms (hub/spawn).
* **Root cause:** a 1.7 server has no armor stands, so HD (and every 1.7 hologram plugin built like it) makes each text line an `EntityHorse` with growing age -1700000 (model, width and height scaled by about -34) riding an `EntityWitherSkull` 54.56 blocks above the line, and each item line an `EntityItem` riding a skull. Every tick each skull ray-traces, queries entities and spawns smoke (300 lines keep the particle engine at its 4000 cap); every frame each horse draws a giant inverted model and its own name tag (and again in the shader shadow pass). Angelica/EntityCulling cull the inverted horse box, so the bundled hologram module (beta.3) forces every carrier visible - which is why they are all drawn. Measured in a headless real client (Angelica 2.2.37, EntityCulling, HD's exact packets replayed through the client net handler, `tools/holobench/`): beta.42 102 FPS with no hologram, 42.8 FPS with 300 lines, 24.0 FPS with 900; with `module.hologram=false` the FPS stays high only because nothing is drawn.
* **Fix, new `HologramFastPathTransformer` + `com.akashic.hologramfastpath.HologramFastPath` (the 1.21 model: non-ticking markers, text as billboards drawn together):** detection by the horse age (<= -1000000, a vanilla foal is at most -24000) and by riding a wither skull; carriers keep their position and skip their update (item lines still spin); horses, skulls and touch slimes leave the entity pipeline (range check, `RenderManager`, the shadow pass and EntityCulling's name tag); every visible text line is drawn in one pass at the end of the entity loop (GL state once, backgrounds in one draw, see-through then normal text, far to near), culled by the frustum and by the vanilla 1.7 name tag rule (same lines visible as before). Hooks fail closed per class; the render hooks only act once `RenderGlobal` carries the line renderer. Kill-switch `-Dakashic.hologramFastPath.disable=true`; `-Dakashic.hologramFastPath.range=<n>` measures the range from the line instead (1.8+ style). The hook class lives outside `com.akashic.thepatcher.*` so Angelica redirects its GL calls (in Angelica's core profile a raw `glAlphaFunc` throws - caught in the first real-client run).
* Registration: `HologramFastPathTransformer.register(list)` right before the plugin's "Registering" log (client only, last, after the hologram module's transformer); server list unchanged.
* **Gates (offline, PASS):** deterministic build; only `getASMTransformerClass` differs in the plugin; the shipped hook class is the SRG rename (`tools/ReobfHooks.java`, 59 references from `tools/srg-members.txt`) of the MCP-compiled one; registration under `-Xverify:all`; `TransformGate` runs the transformer on shapes of the eight vanilla classes and executes them with the hooks (carriers frozen and out of the pipeline, normal entities and server-side carriers untouched, tag offset equals vanilla's maths, idempotent; untouched with the kill-switch and on the server). The first run of the gate caught a missing stack map frame at the hook's branch target (now `F_SAME`).
* **Real client (headless, Linux, Mesa llvmpipe, Java 8u504; Forge 1614 + UniMixins + GTNHLib 0.11.51 + Angelica 2.2.37 + EntityCulling 1.6.4 from the pack):** beta.43 95 FPS / 63.8 FPS (300 lines) / 47.7 FPS (900 lines) against beta.42's 102 / 42.8 / 24.0: 900 lines cost +10.4 ms per frame instead of +31.9 ms; no smoke particles (beta.42: 3812 / 4000); the same 204 / 408 lines visible; pictures identical. With BSL 8.2.09: 300 lines cost 5 % of the FPS instead of 25 %. Full pack (210 mod JARs, FpsReducer off): beta.42 9.1 / 7.2 / 3.5 FPS, beta.43 11.0 / 14.4 / 11.4 FPS at 0 / 300 / 900 lines (900 lines: 3.3x, p99 831 -> 224 ms). All eight hooks applied in both instances.
* **Evidence:** checkpoint + build audit + real-client report + source + tests + tools in `versions/Akashic-ThePatcher-1.1.0-beta.43-HologramFastPath/`.
* **Live status:** pending in the pack (gate in the checkpoint).

## 1.1.0-beta.42 - MiraiShaderBridge - 2026-10-26
*Superseded by beta.43 (hologram fast path).* SHA-256 `245e67cbf8f82e4395a9706c21bbee2ebd94911774600aa1e06f188adc0415df` - 364197 B - 173 entries.
* **Base:** beta.41 (4 entries changed, 8 added, the other 161 byte-identical). One JAR: the build audit checks that every entry beta.38, 39, 40, 41 and 42 added or changed is in it as its newest version (`lineage_composition`).
* **Incident:** with Angelica 2.2.37 shaders on, Akashic: Horizons of The Mirai 0.1.19 (the pack's Distant Horizons fork, `Akashic-Horizons-of-The-Mirai-forge17-0.1.19-dev-1.7.10.jar`) drew no distant terrain through the shader pack.
* **Root cause 1 (detection):** Angelica's Iris has Distant Horizons support (`net.coderbot.iris.compat.dh`, since 2.2.18), switched on only when `Class.forName("com.seibel.distanthorizons.DistantHorizonsTweaker")` succeeds (`Iris.onRenderSystemInit`, `DHCompat.run`). Upstream DH 1.7.10 renamed its coremod to that name on 2026-09-10 ("Rename tweaker for Angelica compat", `dfca6541`); Mirai is pinned before it (`b4abe2f`) and ships `com.seibel.distanthorizons.forge17.DistantHorizonsLoadingPlugin`, so Angelica believed DH absent. All 82 DH API references of Angelica 2.2.18/2.2.23/2.2.37 resolve in Mirai 0.1.19, and Mirai fires every event they bind.
* **Root cause 2 (translucent LODs):** Mirai still has upstream's `MixinRenderGlobal.renderDeferredLodsDuringTranslucentSetup` commented out ("TODO Fix"; re-enabled upstream on 2026-09-10, `ef720c8e`). With shaders Angelica defers DH's translucent pass, so distant water would never be drawn.
* **Root cause 3 (Angelica, Java 8):** `ShaderPack` finds the `world0/ world-1/ world1/` folders of packs without `dimension.properties` with `Files.list(root)...map(Path::getFileName).map(Path::toString).filter(matches "world-?\\d+")`; Java 8's zip file system names directories `world0/`, so nothing matches and the pack loads with an empty program set. The pack runs on Java 8 (`jre-legacy`); BSL 8.2.09 (`.zip`, no `dimension.properties`) ran none of its programs and Iris said "No DH shader found in this pack" / "This pack doesn't have DH support". Complementary Unbound r5.9.3 has a `dimension.properties` and is not affected. Unfixed in Angelica master as of 2026-10-26.
* **Fix 1+2, new `MiraiShaderBridgeTransformer` (+ hooks), `@MixinSafeTransformer`:** only when Mirai is installed and `DistantHorizonsTweaker` is not, and both Angelica probes have the exact shape (checked on both classes before either changes): the probe's LDC in `Iris` and `DHCompat` becomes Mirai's coremod name; Mirai's `MixinRenderGlobal` (read by Mixin through the transformer chain) gains upstream's `@Inject(sortAndRender, INVOKE EntityRenderer.enableLightmap, AFTER, require 0)`, which calls Mirai's `RenderHelper.renderDeferredLods()` in pass 1 **only while DH's renderProxy defers transparent rendering** (i.e. while Angelica's DH support is active), so frames without shaders run as before. Kill-switch `-Dakashic.miraiShaderBridge.disable=true`.
* **Fix 3, new `AngelicaShaderPackFolderTransformer` (+ hooks):** the single `Path::toString` method reference of that stream becomes `AngelicaShaderPackFolderHooks.folderName`, which drops the trailing `/` (identity on Java 9+). Fail-closed (exactly one such reference, in a constructor, next to the `world-?\\d+` scan). Kill-switch `-Dakashic.angelicaShaderPackFolders.disable=true`.
* **Folded in:** Akashic-ChromaPlayerApiPreloadFix 1.0.0 (Et Futurum elytra take-off with ChromatiCraft + PlayerAPI; until now a separate coremod JAR in `projects/`) as `ChromaPlayerApiPreloadFix`, armed from `injectData` on the client (ThePatcher sorts at 100300, after ChromatiCraft's 1001); same logic, nested Hide/Restore transformers, same kill-switch `-Dakashic.chromaPlayerApiPreload.disable=true`. If the standalone JAR is also installed and armed, ThePatcher's copy stays off and says so.
* Registration: the two transformers on the client right after CoreTweaks' (beta.41); `injectData` calls the elytra fix before its return; server list unchanged.
* **Gates (offline, PASS):** deterministic build; only `getASMTransformerClass` and `injectData` differ in the plugin; registration under `-Xverify:all`; on the **real** Angelica 2.2.18/2.2.23/2.2.37 `Iris` and `DHCompat` exactly the probe LDC changes, and on Mirai's **real** `MixinRenderGlobal` (0.1.19 JAR) the handler is added and the other methods are unchanged; untouched for beta.41, kill-switch, server, no Mirai, upstream tweaker present, no Angelica; hooks: Mirai's deferred pass only in pass 1 while DH defers; the hooks and Angelica's DH support link against the real Mirai 0.1.19 JAR; folder fix: the real `ShaderPack` of the three Angelica versions changes in that one method reference, and a shape of the same stream run on a `.zip` pack finds `world0/world-1/world1` on Java 8 where beta.41 / kill-switch / server find none (Java 21 unaffected); elytra gate on a real `LaunchClassLoader` transformer list with a ChromatiCraft shape (pre-read passes, real load applies `ENTITYPUSHOUT`; beta.41 / kill-switch / server reproduce the throw; standalone JAR wins).
* **Real client (headless, Linux, Mesa llvmpipe, Java 8u504; Forge 1614 + UniMixins 0.3.1 + GTNHLib 0.11.51 + Angelica 2.2.37 + Mirai 0.1.19, all from the TEOF-4.0 pack, + BSL 8.2.09 `.zip`):** beta.41: Iris never sees DH and DH only draws its own shader-less pass, with BSL (which on Java 8 also runs none of its own programs) and Complementary; from y=120 the Complementary picture shows only sky beyond the vanilla distance, the reported symptom. beta.42: Angelica binds its DH handlers, `shouldOverride=true`, DH renders `OPAQUE` + `TRANSPARENT` passes through the pack (BSL 938/938, Complementary 605/605 passes, tens of thousands of LOD buffers in the deferred translucent pass) and the distant land and ocean appear; with shaders off DH draws the same single pass as beta.41. No crash report in seven runs. Pictures, hashes and log lines in `reports/real-client/`.
* **Evidence:** checkpoint + build audit + real-client report + source + tests + tools in `versions/Akashic-ThePatcher-1.1.0-beta.42-MiraiShaderBridge/`.
* **Live status:** pending in the pack (gate in the checkpoint).

## 1.1.0-beta.41 - RenderCrashRecovery - 2026-10-26
*Superseded by beta.42 (Mirai x Angelica shaders; elytra fix folded in).* SHA-256 `8d7fddf3f2b00d3d97e5480dc3538e53a9b969fda745b99ec17edce7f52a4f6e` - 348552 B - 165 entries.
* **Base:** beta.40 (4 entries changed, 4 added, the other 157 byte-identical).
* **Incident:** five crash reports of 2026-10-25 (Angelica 2.2.37, DragonAPI V33b, ChromatiCraft V33a, Waystones-X 1.0.15 with its "Waystones Modernity Textures" pack selected, CoreTweaks 0.3.4.7-GTNH crash handler): `ClassCastException: WaystonesAlternateResourcePack cannot be cast to AbstractResourcePack` in `ReikaImageLoader.getImageFromResourcePack` from ChromatiCraft TESRs (10:19 in the world, 18:27 in the creative tab); right after the recovered 10:19 crash, `IllegalStateException: GbufferPrograms in weird state, tried to call begin function when entities = false, blockEntities = true, outline = false` at every block outline (10:21, 10:22); and one `NullPointerException` in `RenderGlobal.renderSky` (10:07, not explained, see OPEN-ISSUES).
* **Root cause 1:** DragonAPI casts every selected resource pack to `AbstractResourcePack` without a check (it reads files by raw path); Waystones' alternate pack only implements `IResourcePack`.
* **Root cause 2:** Angelica's `celeritas$renderTileEntities` has no `finally` between `GbufferPrograms.beginBlockEntities()` and `endBlockEntities()`; a TESR exception leaves `blockEntities = true`. Angelica resets its render state after a recovered crash only for BetterCrashes (`RenderRecovery.resetAfterCrash`, which does not touch `GbufferPrograms` either); CoreTweaks' `CrashHandler.resetState()` resets GL and the Tessellator only.
* **Fix 1, new `DragonApiResourcePackTransformer` (+ hooks):** `getImageFromResourcePack` returns `null` ("not in this pack") for a pack that is not an `AbstractResourcePack`, so DragonAPI uses the next pack or the mod's texture; `initializeColorOverrides` reads only `AbstractResourcePack` packs. One warning per pack class. Fail-closed (only methods that still have the unchecked cast; ASM verifier). Kill-switch `-Dakashic.dragonApiResourcePack.disable=true`.
* **Fix 2, new `CoreTweaksCrashRecoveryTransformer` (+ hooks):** CoreTweaks' `CrashHandler.resetState()` also runs Angelica's `RenderRecovery.resetAfterCrash()` (skip with `-Dakashic.crashRecoveryBridge.angelicaReset=false`) and resets `GbufferPrograms`' phase flags and stacks, logging what the crash left set. Every step catches its own failure. Kill-switch `-Dakashic.crashRecoveryBridge.disable=true`.
* Both registered on the client right after NecroTempus' transformer (bytecode edit of `AkashicThePatcherLoadingPlugin`); server list unchanged.
* **Gates (offline, PASS):** deterministic build; only `getASMTransformerClass` differs in the plugin; registration under `-Xverify:all`; DragonAPI shape gate: beta.40 / kill-switch / server reproduce the `ClassCastException`, beta.41 keeps the real pack's texture and dye colours and falls back to the mod texture; crash-recovery gate on the **real** Angelica 2.2.37 `GbufferPrograms`: the 10:21 message is reproduced, beta.41 clears it after CoreTweaks' reset (also when `RenderRecovery` throws or is disabled), beta.40 / kill-switch / server keep it; the transformer on the **real** CoreTweaks 0.3.4.7 `CrashHandler` adds only the hook call. Not covered: the real DragonAPI V33b bytecode (not redistributable; the shape follows its published source, whose line numbers match the crash report), a real client.
* **Workarounds without beta.41:** deselect "Waystones Modernity Textures"; restart the game after any CoreTweaks error screen.
* **Evidence:** checkpoint + build audit + source + tests + tools in `versions/Akashic-ThePatcher-1.1.0-beta.41-RenderCrashRecovery/`.
* **Live status:** pending in the pack (gate in the checkpoint).

## 1.1.0-beta.40 - ItemsAtlasAngelicaGuard - 2026-10-25
*Superseded by beta.41 (ChromatiCraft TESR crash with Waystones' resource pack; repeated `GbufferPrograms in weird state` after a crash CoreTweaks recovered).* SHA-256 `242f07422c1a8013ca72755b8cc3765636a2cc1a3f04b98075475707b78676f2` - 337237 B - 161 entries.
* **Base:** beta.39 (4 entries changed, 1 added, the other 156 byte-identical).
* **Incident:** with beta.39 and Angelica 2.2.37 part of the items were invisible in NEI, the inventory and the hand (blocks fine). Log: `ItemsAtlasBatch FLUSH path=textures/items ... atlas=4096x4096 stagedCalls=1 cancelled=0 ... uploadedBytes=67108864` while the atlas profile counted 16518 uploads.
* **Root cause:** `ItemsAtlasUploadBatcher` (beta.18) stages sprites from `TextureUtil.uploadTextureMipmap` in a CPU copy of the whole atlas and uploads that copy over the full atlas. Angelica 2.2.24+ (`AtlasAssembler`, PR #2167 "Parallelize atlas loading") uploads the sprites itself and skips that call, so the copy held one 16x16 sprite and the flush overwrote Angelica's finished atlas with transparent texels. The blocks batcher (exact regions) was not affected.
* **Fix:** new `ItemsAtlasAngelicaGuard`, called from two points inserted into `ItemsAtlasUploadBatcher` bytecode: `begin` does not arm when `AtlasAssembler` is on the class path (`ItemsAtlasBatch bypass ... reason=angelica-atlas-assembler`); `flush` uploads nothing when no staged upload was cancelled (`ItemsAtlasBatch skip-flush`). Kill-switch `-Dakashic.itemsAtlasBatch.guard=false`. Workaround for beta.39: `-Dakashic.itemsAtlasBatch=false`.
* **Gates (offline, PASS):** deterministic build; only `begin`/`flush` differ (MethodDiff); simulated-atlas gate with the real batcher: beta.39 wipes a filled atlas (bug reproduced), beta.40 keeps it and still flushes a vanilla batch; the real Angelica 2.2.37 jar disables the batch, 2.2.23/2.2.18 do not; the kill-switch restores beta.39.
* **Real client (headless, PASS):** Angelica 2.2.37 + NecroTempus 2.0.0 + CinematicMenu: `bypass reason=angelica-atlas-assembler`, font fix applied, splash, menu, no crash; Angelica 2.2.18: unchanged behaviour. The test instance's items atlas is too small to arm the batcher, so the NEI scenario itself is covered by the gate, not by the run.
* **Evidence:** checkpoint + build audit + real-client report + source + tests + tools in `versions/Akashic-ThePatcher-1.1.0-beta.40-ItemsAtlasAngelicaGuard/`.
* **Live status:** pending in the pack (gate in the checkpoint).

## 1.1.0-beta.39 - AngelicaFontMixinTrust - 2026-10-25
*Superseded by beta.40 (with Angelica 2.2.24+ items drawn from the items atlas are invisible; workaround `-Dakashic.itemsAtlasBatch=false`).* SHA-256 `8054509c0dc5067e2e043b34f6b93480e29aca285eabb1fcb3d7d8ac9ca73cbd` - 335978 B - 160 entries.
* **Base:** beta.38 (4 entries changed, the other 156 byte-identical).
* **Incident:** the first real-client run of beta.38 (headless Forge 1614 client, Angelica 2.2.37, official NecroTempus 2.0.0) still crashed with `NoClassDefFoundError: BatchingFontRenderer`. The log said `[mixingasm/]: Not trusting transformer com.akashic.thepatcher.module.necrotempus.NecroTempusAngelicaFontTransformer`: UniMixins' Mixingasm excludes untrusted transformers from the chain Mixin runs on mixin classes, so beta.38's rewrite never reached the mixin.
* **Fix:** `@makamys.mixingasm.api.MixinSafeTransformer` on `NecroTempusAngelicaFontTransformer` (runtime annotation, ignored when UniMixins is absent). Code unchanged (18 methods instruction-identical to beta.38).
* **Gates (offline, PASS):** deterministic build; Mixingasm's own trust rule with the real UniMixins 0.3.1 jar (beta.38 false, beta.39 true); loads without UniMixins; beta.38's NecroTempus x Angelica gates re-run on the new jar.
* **Real client (headless, PASS):** Angelica 2.2.37 + NecroTempus 2.0.0 and 2.1.0 + CinematicMenu 0.7.0-alpha.4: `Trusting transformer`, `font fix armed/applied`, Mixin applied the rewritten mixin, whitespace fix installed, Forge splash with CinematicMenu's overlay, cinematic menu, no crash. Controls: without ThePatcher and with beta.38 the pack's crash reproduces. Angelica 2.2.18 vs 2.2.37 with CinematicMenu alone: same splash and menu (28 differing pixels). Harness in `tools/headless-client/`, evidence in `reports/real-client/`.
* **Evidence:** checkpoint + build audit + real-client report + source + tests + tools in `versions/Akashic-ThePatcher-1.1.0-beta.39-AngelicaFontMixinTrust/`.
* **Live status:** pending in the pack (gate in the checkpoint).

## 1.1.0-beta.38 - AngelicaFontCompat - 2026-10-25
*Do not install: its NecroTempus fix is inert in a real client (Mixingasm); superseded by beta.39.* SHA-256 `bef913778167a2fb540b638bf8276981073eb39b014b30ca07df1d94bf2ff701` - 335934 B - 160 entries.
* **Base:** beta.37 (5 entries changed, 2 added, the other 153 byte-identical).
* **Incident:** with **Angelica 2.2.37** the client crashed during start-up with `NoClassDefFoundError: com/gtnewhorizons/angelica/client/font/BatchingFontRenderer` in the `FontRenderer` constructor. The real error was earlier: `Mixin apply for mod necrotempus failed ... @Shadow method pushDrawCmd ... was not located`.
* **Root cause:** Angelica 2.2.24 (PR #2165) changed `BatchingFontRenderer.pushDrawCmd` and `FontProvider.getTexture` from `ResourceLocation` to the GL texture id (`int`). NecroTempus 2.0.0 and 2.1.0 still shadow/redirect the old method (required mixin config, so `BatchingFontRenderer` failed to load) and implement the old `getTexture` (would be `AbstractMethodError`). A reference scan of both NecroTempus jars against Angelica 2.2.37 found exactly these three breaks.
* **Fix 1, new `NecroTempusAngelicaFontTransformer` (+ `NecroTempusAngelicaFontHooks`):** Mixin reads mixin classes through the LaunchWrapper transformers, so ThePatcher rewrites NecroTempus' `BatchingFontRendererMixin` (shadow, redirect target and handler take an `int` texture; null checks become zero checks) and adds `int getTexture(char)` to `AngelicaGlyphProvider` / `AngelicaModernFontProvider` (GL id if `TextureManager` has the texture, else `-1`; the value only reaches NecroTempus' own redirect). Fail-closed: only when the installed Angelica has the int API (class files read, nothing loaded), only for the exact old NecroTempus shape, only if the result passes ASM's verifier; already-fixed NecroTempus is left alone; client only. Kill-switch: `-Dakashic.necroTempusAngelicaFont.disable=true`. Registered first in the client block of `AkashicThePatcherLoadingPlugin.getASMTransformerClass` (bytecode-level edit, no source exists).
* **Fix 2, RGB whitespace decoration on Angelica 2.2.37:** `AngelicaDecorationPostProcessor` skipped Angelica 2.2.37 (`unsupported drawString fingerprint e79b0611...` in the pack's log). The bug it fixes is still in 2.2.37. Added profile `e79b0611...` -> locals `{11, 42, 45}` and the matching `hasEndpointFix` layout (bytecode-level edit).
* **Found, not changed:** the RGB bridge never installs on `FontRenderer` (transformer registered before FML's deobfuscation transformer; pre-existing, not Angelica), and beta.27's `MixinAngelicaProxyVanillaChunkTracking` is skipped because Angelica 2.2.22 removed `AngelicaChunkTracker`. Both in OPEN-ISSUES.
* **NecroTempus upstream:** a source patch with the same fix (plus an API probe so older Angelica no longer crashes) is in `necrotempus-source-fix/`; `./gradlew build` passes and the built jar resolves against Angelica 2.2.37.
* **Gates (offline, PASS):** deterministic double build; class major <= 52; new sources `-Xlint:all -Werror` against the real ASM 5.0.3; instruction-level diff shows only the intended methods changed; registration under `-Xverify:all` (client +1, server unchanged); the bundled transformer on the **real** NecroTempus 2.0.0/2.1.0 and **real** Angelica 2.2.37 under the real `LaunchClassLoader`: patched, verified, idempotent, every `@Shadow`/`@Redirect`/`@Inject` resolves against the real `BatchingFontRenderer` with the descriptors Mixin requires, providers implement `FontProvider`, kill-switch works; Angelica 2.2.23/2.2.18 and the server: untouched; decoration installs on 2.2.37 (verified, idempotent) and gives byte-identical output to beta.37 on 2.2.18. Not covered: Mixin applying it inside a running client; Java 8u51 itself (gates on 8u512).
* **Evidence:** checkpoint + build audit + source + tests + tools in `versions/Akashic-ThePatcher-1.1.0-beta.38-AngelicaFontCompat/`.
* **Live status:** pending (gate in the checkpoint).

## 1.1.0-beta.37 - ForestryGenomeBarrier - 2026-10-24
*Superseded by beta.38.* SHA-256 `2209938684e5ae9f0f86946a2ae3612fcf2bb9528d590fd29e268eb47a3e483c` - 329030 B - 158 entries.
* **Base:** beta.36 (5 entries changed, `ForestryGenomeCompat.class` removed, the other 153 byte-identical).
* **Goal:** fix the Forestry `Genome` / Java 8u51 C2 crash for good, without side effects. Every earlier fix depended on either the launcher (CompileCommand) or a reimplementation of Forestry's method that was tied to one fingerprint (beta.17-36).
* **Fix:** `ForestryGenomeC2Transformer` now keeps **Forestry's original `Genome.getChromosomes` unchanged**. It only puts `GOTO body` + an unreachable `NOP` x 8192 + `ATHROW` in front of it, so the method grows from 288 to 8484 bytes, above `HugeMethodLimit`. With the default `DontCompileHugeMethods=true`, HotSpot never compiles it (C1/C2/OSR) or inlines it, so the crashing C2 compilation never starts. The head is 8196 bytes (a multiple of 4), so switch padding cannot shift. Matching is by name and descriptor only (no fingerprint refusal), and the transform is idempotent. Kill-switch: `-Dakashic.forestryGenomeBarrier.disable=true`. `ForestryGenomeCompat` was removed. The guard now logs `Genome compile barrier armed`, and the transformer logs `... applied ... 288 -> 8484 bytes`.
* **Side effect (measured):** the method itself always runs in the interpreter, about +3 us per genome read from NBT (8u51: 1.2 -> 4.1 us). Its callees stay JIT-compiled.
* **Gates (offline, PASS):** the real Forestry 4.11.36 `Genome.class` was transformed by the bundled transformer under the real launchwrapper 1.12 + ASM 5.0.3 on 8u51. `BodyCompare` shows the original body and the 16 other methods are identical. `GenomeChaos` (600k calls, `-Xverify:all`) on 8u51, 8u462 and 21: the barrier build is never compiled (also with `-Xcomp`), while the control is compiled, and the result digests (including 21,564 exceptions and 36,822 repairs) match the original exactly. All three guard verdicts check out.
* **Root cause:** not reproduced outside the game; see `investigations/forestry-c2-8u51-linux-repro/`. The fix does not depend on it.
* **Evidence:** checkpoint + build audit + source + tests in `versions/Akashic-ThePatcher-1.1.0-beta.37-ForestryGenomeBarrier/`.
* **Live status:** pending (gate in the checkpoint).

## 1.1.0-beta.36 - ForestryC2CompileBarrier - 2026-10-24
*Superseded by beta.37.* SHA-256 `45a00f1ea27778d9d01d392180c1a3980e440370beeb84ec0af9213e836e2bf4` - 332666 B - 159 entries.
* **Base:** beta.35 (verified: 5 of 159 entries differ, the other 154 are byte-identical).
* **Incident:** with **SKLauncher** the client closes about 20 s after joining the server. The log just stops: no Java exception, no crash report. The JVM is `1.8.0_51` (`jre-legacy`), and the guard logs `[Forestry-C2] INCOMPLETE JVM protection (0/6)`, because SKLauncher does not apply the Technic `version.json` `arguments.jvm` that carried the six CompileCommands. This matches the beta.11 native C2 crash (`Genome::getChromosomes`). No `hs_err` was attached, so the diagnosis is inferred, not proven.
* **Fix:** the five `ForestryGenomeCompat` helpers now start with `GOTO body` + an unreachable block (`NOP` x 8192 + `ATHROW`), which puts each one above HotSpot's `HugeMethodLimit` (8000). With the default `DontCompileHugeMethods=true`, HotSpot never compiles (C1/C2/OSR) or inlines them. This does the same job as the six CompileCommand exclusions, but from inside the JAR, so it works with any launcher. The runtime cost is one `GOTO` per call; the original code is unchanged.
* **Guard:** `ForestryC2RuntimeGuard` was rewritten with the same API. It reads the helpers' `Code` lengths from the bundled class and reads `DontCompileHugeMethods` from `HotSpotDiagnosticMXBean`. It logs `[Forestry-C2] In-JAR compile barrier active (5/5 ...)` and sets `akashic.forestryC2Guard.compileBarrier`. It warns `UNPROTECTED` only when neither the barrier nor the 6/6 exclusions hold.
* **Also:** `AkashicThePatcherMod.VERSION` / `@Mod.version` is now `1.1.0-beta.36` (beta.35 had left it at `1.1.0-beta.34`).
* **Gates (offline, PASS):** deterministic rebuild; class major 52. `GenomeCompatHarness` on Java 8 and 21 (`-XX:+PrintCompilation`, 2M hot calls): padded helpers are never compiled and results are correct, while the beta.35 class (control) gets all 5 compiled. `GuardHarness` covers all three guard verdicts.
* **Evidence:** checkpoint + build audit + source + tools in `versions/Akashic-ThePatcher-1.1.0-beta.36-ForestryC2CompileBarrier/`.
* **Live status:** pending. The gate is listed in the checkpoint (boot through SKLauncher, barrier line present, stay in the world past the old crash window, no new `hs_err`).

## 1.1.0-beta.35 - BackhandLifecycleFix - 2026-09-25 23:54
*Superseded by beta.36.* SHA-256 `c48d3ec3b1ef35f907baca47cd78ead48730b4cd556592e529c0140d7a869c17` - 330348 B - 159 entries.
* **Base:** beta.34 (verified: only 3 of 159 entries differ).
* **Delta:** `com/akashic/forbiddenbackhand/core/BackhandBackendTransformer.class`, `META-INF/MANIFEST.MF` (`Implementation-Version`), `mcmod.info` (`version`).
* **What the class change is** (from the CFR-decompiled class, see `versions/Akashic-ThePatcher-1.1.0-beta.35-BackhandLifecycleFix/recovered-source/`): the transformer's target constants moved from MCP names to obfuscated runtime names -
  `NET_HANDLER` `net/minecraft/client/network/NetHandlerPlayClient` -> `bjb`; `PACKET_DESC` `(Lnet/minecraft/network/Packet;)V` -> `(Lft;)V`; the obfuscated alias of `PlayerControllerMP.syncCurrentPlayItem` `j` -> `k` (checked at two call sites); JoinGame descriptor prefix `(Lnet/minecraft/network/play/server/S01PacketJoinGame;` -> `(Lhd;`.
* **Reading of the code (inference, not documented by the author):** in `patchPlayerController` and `patchNetHandlerPlayClient` the *owner/descriptor* comparisons now use only the obfuscated literals, while method-name alternatives still include the MCP and SRG names. The packet redirect therefore matches an obfuscated runtime; a deobfuscated dev environment would not match it.
* **Why it is called "LifecycleFix":** not documented anywhere that was found. Do not assume.
* **Evidence:** binary diff + decompiled class + recovery report. **No source, no checkpoint, no build audit.**
* **Live status:** it is the build in use; no acceptance document exists.

## 1.1.0-beta.34 - ItemIconMainThread - 2026-09-25 20:35
SHA-256 `fd13dea51ad36b04c2357083b136f1174b4882c572f86c0492875e9b356570a8` - 330139 B - 159 entries. Base: beta.33.
* **Incident:** client crash 2026-09-25 20:23:27 during "Registering texture". `FMLClientHandler.trackBrokenTexture` received a `RuntimeException` with a null message; Guava `HashBasedTable` rejects null column keys, which masked the real per-sprite exception. Failing atlas: `textures/atlas/items.png`. The first attempt failed after the hybrid async loader finished, TextureManager removed resource packs and retried; the retry failed the same way and became fatal.
* **Cause found:** Ars Magica 2 `SpellTextureHelper` ("Located 803 spell IIcons") ran on an `AkashicIconLoader` worker thread (telemetry `asyncItems=6055, syncItems=347`); `AMSpawnEgg` calls `SpellTextureHelper.loadAllIcons` and mutates shared singleton icon state, which is not thread-safe.
* **Change:** `akashic.asyncItemIcons` now defaults to `false`: every `Item.registerIcons` runs on the client thread. Opt back in for diagnosis with `-Dakashic.asyncItemIcons=true`. Block-icon policy unchanged.
* **Delta (proven):** only `AkashicThePatcherMod.class` (version) and `dev/akashic/asynciconcompat/CompatHooks.class` differ from beta.33.
* **Evidence:** checkpoint, build script (`tools/beta34-final-build.py`). **Live status:** acceptance pending at the time of the checkpoint.

## 1.1.0-beta.33 - WindowLifecycleFix - 2026-09-25 20:04
SHA-256 `6957c792cc4555c0de6eecf63d375799942269f976bfca1a2d396f116f31921d` - 329876 B - 159 entries. Base: beta.32.
* **Incident:** the Minecraft process stayed alive, responsive, with network/audio activity, while `MainWindowHandle=0`: a full Win32 enumeration found no LWJGL top-level or child window. The client thread sat in `Minecraft.runGameLoop` -> Angelica `FramePacer.beforePresent`. No Windows TDR, driver reset, DWM crash or normal shutdown was recorded. No evidence that either startup optimizer was active at the time.
* **Change:** vanilla 1.7.10 does `Display.setDisplayMode` and `Display.setFullscreen` as two separate transitions; LWJGL 2.9.1 can destroy and recreate the native window in each. beta.33 redirects only those two validated runtime calls to `Display.setDisplayModeAndFullscreen`. Pre-display startup selection stays vanilla (`Display.isCreated()` false). Fails open if the exact bytecode shape is absent. Telemetry under `Akashic-ThePatcher/WindowGuard`.
* **New classes:** `module/windowguard/WindowLifecycleGuard`, `WindowLifecycleGuardTransformer`.
* **Validation:** Gradle clean/test/reobfJar PASS; real SRG `Minecraft.class` smoke: 2 target calls replaced, 1 unrelated startup call preserved; final-JAR smoke PASS; beta.32 critical classes byte-identical.
* **Evidence:** checkpoint. **Live status:** "runtime production approval pending one real boot/session".

## 1.1.0-beta.32 - HotspotAudit - 2026-09-25 19:43
SHA-256 `ee26b8b61c1c93e7611a7ad898989356cb9e38bf03c68be09882559a1b107f30` - 324850 B - 157 entries. Base: beta.31. **Diagnostic only.**
* Adds `module/hotspotaudit/HotspotAuditTransformer` (+`$Target`): passive timing spans around 20 named startup hotspots (Decocraft `Props.loadModels`, GeckoLib `initialize`, ChromatiCraft `CCAPICore.load`, `ChromaRecipes.loadDictionary`/`addRecipes`, `ChromaDimensionManager.initialize`, `ChromaStructures.buildStructures`, `ChromaDescriptions.loadData`, `addTileEntities`, `addEntities`, CustomNPC `LoadConfiguration.init`/`EnchantInterface.load`/`CustomItems.load`/`CommonProxy.load`/`ClientProxy.load`, Eln `ConfigHandler.loadConfig`/`MqttManager.init`, MobsInfo `ClientProxy.loadComplete`/`generateMobRecipeMap`/`generateVillagerTrades`).
* Contract: nothing is cancelled, redirected, reordered, skipped, cached, parallelized or replaced. Runtime smoke PASS on 18/18 real installed classes and 20/20 span entries.
* **Evidence:** checkpoint. **Live status:** needs one boot; goal is to find optimization candidates "with semantic equivalence".

## 1.1.0-beta.31 - FMLPhaseAudit - 2026-09-25 16:53
SHA-256 `45a2c442e9173e33364084b6c73bdd570d570c330a609d6b812ade4d83ee1228` - 318703 B - 155 entries. Base: beta.30.2. **Diagnostic only.**
* Early ASM transformer on `cpw.mods.fml.common.LoadController` (`propogateStateMessage`, `buildModList`, per-mod `sendEventToModContainer`). Each phase summary: wall time, current-thread CPU time, sum of per-mod callbacks, time outside callbacks, callback count, counts >= 50 / 250 / 1000 ms, heap delta, top-15 slowest mods. Logged once per phase.
* Replaces the beta.20/29 approaches (a Mixin on `LoadController` fails because the class is loaded too early - see beta.20/21). Registered as a LaunchWrapper `IClassTransformer`.
* Safety: original `EventBus.post`, `ModContainer.registerBus` and `sendEventToModContainer` calls preserved exactly once; idempotency and hook-sorting tests; runtime smoke against the Technic `modpack.jar` PASS; 4 tests, 0 failures. Inherited batchers/guard/mixin config byte-identical.
* **Evidence:** checkpoint, build audit. **Live status:** one boot needed.

## 1.1.0-beta.30.2 - BlockAtlasReobfFix - 2026-09-25 16:23
SHA-256 `a47b80478d5e64736fd624c75569cab00a2dbc11270bef0f24e89e624b5a705b` - 300660 B - 141 entries. Declared base: beta.28 (same feature as beta.30).
* **Crash fixed:** `NoSuchMethodError Minecraft.getMinecraft` - the compiled classes referenced deobfuscated (MCP) names. The classes now come from RFG `reobfJar`; the build gate requires the runtime symbols `func_71410_x`, `field_71441_e`, `field_71474_y`, `field_74337_g`, `field_94254_c` and forbids `getMinecraft`, `theWorld`, `gameSettings`, `basePath`.
* **Delta vs beta.30.1:** 10 entries: the `BlockAtlasUploadBatcher` family (5 classes), both items-batch mixins, mod class, MANIFEST, mcmod.info. Tests: 6, 0 failures. `productionInstalled: true` in its audit.
* **Evidence:** build audit (no checkpoint of its own; the folder reuses the beta.30 checkpoint text via 30.1).

## 1.1.0-beta.30.1 - BlockAtlasShadowFix - 2026-09-25 15:59
SHA-256 `c906c6dfe9b6c38018eaec0870d6b76878b852f64fe35350f1725a8aa4f0ca77` - 300721 B - 141 entries. Declared base: beta.28. *Superseded by beta.30.2.*
* "Shadow fix": the audit records `shadowFix: { field: "field_94254_c", remap: false, runtimeGate: true }` - i.e. the `@Shadow` of the SRG field `field_94254_c` is declared without remapping and gated at runtime. Changes both items-batch mixins vs beta.30.
* Its folder contains a checkpoint file that is **byte-identical to beta.30's** (copied, not updated). Do not read it as a description of 30.1.
* **Evidence:** build audit + binary diff.

## 1.1.0-beta.30 - BlockAtlasUploadBatcher - 2026-09-25 15:18
SHA-256 `75499a492a62cc9540f64cf7a30e86abad5310e877a741e5049772d89c089ef6` - 300712 B - 141 entries. Base: beta.28. *Superseded by 30.1 / 30.2.*
* **Feature:** `upload/BlockAtlasUploadBatcher` (+`$1`, `$2`, `$Rect`, `$State`) - batches the large startup `textures/blocks` atlas upload into far fewer GL calls. Property `akashic.blocksAtlasBatch`.
* **Safety policy:** startup only; path must be `textures/blocks`; atlas >= 2048x2048; actual allocated mip levels must be 0; upload `mipmaps.length` must be 1; blur=false; clamp=false; bounds valid; overlapping rectangles rejected; first valid upload executed by vanilla; only exact-adjacent rectangles merged; unused atlas padding never written; any unexpected input fails open to vanilla **and disables block batching for the rest of the session**; no threading added.
* **Inheritance:** beta.28 items batcher, FOV guard, mixin config and refmap byte-identical; beta.29 diagnostics absent. `BlockAtlasUploadBatcherTest`: 6 tests, 0 failures.
* **Acceptance gates listed for the next boot:** "armed for 4096x4096", `FLUSH reason=normal`, `stagedCalls` about 19336, `cancelled` about 19335, `mergedPixels == stagedPixels`, `batchGlCalls` well below 19336, no fail-open, no GL error/crash.
* **Evidence:** checkpoint + build audit.

## 1.1.0-beta.29 - StartupAudit - 2026-09-25 13:30
SHA-256 `45cc1b2d1a8f80e0cc2416050477f17d96a151568fffec73090aeab69b029317` - 311047 B - 152 entries. Base: beta.28. **Diagnostic side branch (not inherited by beta.30).**
* Contract: "No startup work is skipped, delayed, parallelized, cached, redirected, cancelled, or replaced."
* Probes: **BlockAtlasEligibility** (mip levels, atlas size/ID/anisotropy, upload count and shape, blur/clamp, out-of-bounds and duplicate rectangles, pixel totals, observer overhead, batch-eligibility verdict); **FMLLifecycle** (per-mod callback time on `LoadController.sendEventToModContainer`, slow threshold 50 ms, phase totals, top 12); **StartupSpan** (`NEI ClientHandler.loadPluginsList`, `MobsInfo.generateMobRecipeMap`, `processMobRecipeMap`, `MobHandler.sortCachedRecipes`, with time and heap delta).
* 16 added classes, 6 new mixins. Gates: RFG compileJava, deterministic rebuild, inherited beta.28 classes bit-identical except the version class, passive-only static gate (forbidden mutation APIs absent from the new mixins).
* **Evidence:** checkpoint + build audit. Its findings led directly to beta.30 (block atlas batching) and beta.31/32 (FML phase and hotspot audits).

## 1.1.0-beta.28 - NuminaFovFiniteGuard - 2026-09-25 02:30
SHA-256 `c84d21a316879b8afe9a50e928caef7788acf769c3d75926cdff1a21fd038443` - 289778 B - 136 entries. Base: beta.27.
* **Feature:** a finite-safety guard on `ForgeHooksClient.getOffsetFOV(EntityPlayerSP, float)` via `MixinForgeHooksClientFovFiniteGuard` + `graphics/NuminaFovSafety`. Preserves every finite, positive `FOVUpdateEvent` listener result; only an invalid output (NaN / Infinity / non-positive) is repaired before `EntityRenderer` can latch it into `fovModifierHand`. Fallback: the vanilla/Forge input FOV, then 1.0. At most 12 diagnostic warnings (`baseFov`, `invalidResult`, `entityClass`). No direct reference to Numina classes. Root-cause candidate named in the audit: **Numina 0.4.1.105 `FOVUpdateEventHandler`**.
* Supporting material: `investigations/numina-pre-fov-ab-2026-09-25.cfg` (Numina config with "Ignore speed boosts for field of view" = true, kept as the A/B pre-state) and `rollback-numina-fovfix-off.cfg` in the version folder.
* Two other builds named beta.28 were **rejected** - see the next two entries.
* **Evidence:** build audit. **Live status:** not recorded.

### beta.28 - REJECTED: direct-numina-mixin - 2026-09-25 02:08
SHA-256 `720a14f28df074c5c8ab517a0a0dad8e77390318736f5709212d7e9f1293efe6` - 290377 B. Same version string as beta.28 but contains `MixinNuminaFovFiniteGuard` (a mixin aimed *directly at Numina*) instead of the Forge-hook mixin. The accepted build explicitly records `directNuminaClassReference: false`. **Do not install.** Kept as evidence of the abandoned approach.

### beta.28 - REJECTED: stale-b317103 - 2026-09-25 02:19
SHA-256 `b317103891f28d5b1e5e9b37447b0acb682d3083da5498302ac17fe18636355b` - 290015 B. Same class names as the accepted beta.28 but different bytes (290015 vs 289778). The word "stale" is the author's file name; no document explains the rejection further. **Do not install.**

## 1.1.0-beta.27 - ProxyVanillaChunkTrackingCompat - 2026-09-25 01:04
SHA-256 `fd0a88afa9ec037f326be8cc5d702f865d6ded70f80b2c7f3002d330ce43140c` - 287216 B - 134 entries. Base: beta.26. **Behavior change** (not a probe).
* Network-aware Angelica chunk readiness: the configured Angelica behavior is preserved by default, but aggressive "vanilla" chunk tracking is forced on for **remote** connections whose FML handshake classifies the server as `VANILLA` or `BUKKIT`, using the existing Backhand connection state machine. `MixinAngelicaProxyVanillaChunkTracking` + `graphics/ProxyVanillaChunkTrackingPolicy`. Fail-closed, requires connected + remote, targets Angelica 2.2.18 (4 field reads), never turns off a value the user configured true.
* The folder keeps `rollback-angelica-modules-pre-beta27.cfg`, so installation also touched Angelica's module config; how is not documented.
* **Evidence:** build audit. **Live status:** not recorded. The investigation that led here is in HISTORY (chunk tracking behind the proxy was a suspect for the white/translucent terrain).

## 1.1.0-beta.26 - DrawSubmissionProbe - 2026-09-25 00:15
SHA-256 `8b5b24170ddcf4ad4d1ef88de91e6ef558b2e241146bf02b3f5d91ffc3fcbe0e` - 283752 B - 132 entries. Base: beta.25-TerrainBlendAlphaProbe. **Telemetry only** (`behaviorMutation: false`).
* `MixinDefaultChunkRendererDrawSubmissionProbe` records, for the Celeritas draw path: render-list regions, pass storages, geometry section counts, matrices, non-empty batch execute calls, draw-command counts, and the GL bindings just before the draw. AsyncCompat component alpha.2.15.
* Inherits the beta.25 blend/alpha probe bit-identically (including its default-on opaque-blend guard).

## 1.1.0-beta.25 - TerrainBlendAlphaProbe - 2026-09-24 23:35
SHA-256 `f49b424c4000eb992a42cc9baff66c353d2c86bc28b21d10b19bed83b70766de` - 279857 B - 131 entries. Base: beta.23 (not beta.24). **The beta.25 that beta.26 inherits.**
* Probes absolute terrain blend semantics, **forces `GL_BLEND` off for opaque terrain layers** (default on; disable with `-Dakashic.forceOpaqueTerrainBlendOff=false`), and samples vertex alpha before the encoder (`-Dakashic.terrainVertexAlphaProbe=false` to disable). Classes: `TerrainSemanticBlendProbe`, `TerrainVertexAlphaProbe`, `MixinCeleritasTerrainSemanticBlendProbe`, `MixinAngelicaChunkBuildContextVertexAlphaProbe`. AsyncCompat component alpha.2.14.
* `TerrainStagingFallback` (beta.24) is **absent** here; `WorldGLState` probe absent.

## 1.1.0-beta.25 - TerrainSemanticProbe - 2026-09-24 22:52
SHA-256 `1c06d807ea25832ec0dcb9a42a79feace4d1ce341702576a60562fc8010b05a1` - 277172 B - 129 entries. Base: beta.23. *Sibling probe, not inherited.*
* Probes terrain blend semantics after pass setup and samples raw terrain vertex alpha, with the same default-on opaque-blend-off guard. Classes: `MixinTerrainRenderPassSemanticBlend`, `MixinAngelicaChunkBuildContextVertexAlpha`. Replaced by the Blend/Alpha variant above, which adds the explicit probe classes.

## 1.1.0-beta.24 - TerrainStagingFallback - 2026-09-24 20:12
SHA-256 `41c66f3567a66544118e71ed0ab60343fa352c56b89836f8668af959376f5922` - 273707 B - 128 entries. Base: beta.23. *Sibling probe, not inherited by beta.25+.*
* Hypothesis: Celeritas' persistent-mapped terrain staging buffer (`MappedStagingBuffer`, OpenGL >= 4.4 / `ARB_buffer_storage`) is involved in the white/translucent terrain. `MixinRenderRegionManagerStagingFallback` makes `RenderRegionManager.createStagingBuffer` return the official `FallbackStagingBuffer` when mapped staging is supported; logs `TerrainStaging mappedSupported=... forceFallback=... selected=...`. Default `-Dakashic.forceTerrainFallbackStaging=true`.
* The checkpoint also records an **audit of Numina 0.4.1.105 and ModularPowersuits QMX.2** concluding they are "secondary/unlikely root causes" (neither is a coremod; MPS' `RenderWorldLast` handler is effectively empty; Numina `RenderState` push/pop only on GUI/HUD paths; "Use Pixel/Vertex Shaders" is dead config in this build), and the **`WorldGLState` result of beta.22**: the only persistent mismatches (`texture2D` cache=true raw=false; `alphaFunc` cache=GL_GREATER vs raw GL_ALWAYS@0.0) are states Angelica 2.2.18 emulates in its fixed-function shader path, so a generic GLSM cache/driver divergence is **not** the cause.
* **Status in the checkpoint:** built and gated; not installed because the Minecraft process was still running (it refused to replace a loaded JAR and did not force-kill it).

## 1.1.0-beta.23 - VertexCompatIsolation - 2026-09-24 19:11
SHA-256 `5a3c563b61f26a24d84b3b4fe89e626afa82e87f35e1ccd51bd9e39acd6097c3` - 272076 B - 127 entries. Base: beta.22.
* Removes the `WorldGLState` probe (2 classes) "for clean vertex-format A/B; no renderer behavior patch".
* It also marks an **A/B on Angelica's own config**, outside the JAR: `advanced.use_vertex_array_objects` true -> false and `quality.texture_filter_mode` `RGSS_ANISOTROPIC` -> `NONE`. **The translucent world remained**, so VAO and texture filtering were ruled out (per the beta.24 checkpoint). Config snapshots of these experiments are in `investigations/`.

## 1.1.0-beta.22 - WorldRenderStateProbeFix - 2026-09-24 18:38
SHA-256 `1843eec1e4c0a98b67fcbf74d98f55cef8a51ac33eadff95c07b3010d72f1fff` - 279865 B - 129 entries. Base: beta.21.
* Fixes the beta.21 probe's buffer contract only: LWJGL2 `glGetBoolean` / `glGetFloat` require a buffer with >= 16 remaining elements. `logicRepairChanged: false`. AsyncCompat component alpha.2.12 (`Akashic-WorldRenderStateProbe-alpha212`).
* Result of running it is summarized under beta.24.

## 1.1.0-beta.21 - WorldRenderStateRepair - 2026-09-24 18:14
SHA-256 `79dcb3f15653dc764c7075a06eafd0fb494261c8db35d3af3b5a2d830e1720f7` - 279861 B - 129 entries. Base: beta.20.
* **Removes** the failed beta.20 startup profiler Mixin and its 7 classes (the error was "LoadController was loaded too early").
* **Adds** the `WorldGLState` probe + conditional repair: `MixinCeleritasWorldStateProbe` / `graphics/WorldRenderStateProbe` run at the exact head of `CeleritasWorldRenderer.drawChunkLayer(BlockRenderLayer, double, double, double)` and compare the GLSM cache with the real backend (active texture unit, `GL_TEXTURE_2D`, texture binding, blend, depth test, alpha test, cull face, depth mask/func, color mask, blend func/equation/color; current color and alpha func/ref diagnostic-only). When they disagree it makes the backend match the cache for states with safe setters. Samples the first 12 observations of pass 0 and 1 after each new world. Switches `-Dakashic.worldRenderStateProbe=false`, `-Dakashic.worldRenderStateRepair=false`.
* Build gates pin exact third-party versions: Angelica 2.2.18 (SHA-256 `563d907f...`), GTNHLib 0.11.51 (`9d31e3a5...`); neither is bundled. AsyncCompat component alpha.2.11.
* **Interpretation key** written in the checkpoint: mismatch + repair + fixed -> divergence isolated; mismatch persists -> next setter; zero mismatches + still broken -> rule out the GLSM cache, look at Celeritas vertex/culling/translucency.

## 1.1.0-beta.20 - StartupLifecycleProfiler - 2026-09-24 17:07
SHA-256 `00a29e58ebb428e915d3579ba3f6b9bceb6464d29d4f8c08ef7fe20285e3a48a` - 280369 B - 134 entries. Base: beta.19.
* **Purpose:** explain a ~110 s regression between beta.14 (~5m00 to menu) and beta.19 (~6m51). Measured per phase (config +25 s, PreInit +45 s, Init +77 s, PostInit +96 s, LoadComplete +109 s cumulative; final texture reload only +0.4 s) -> the regression is **before** the final texture reload, so it is neither StitchCache nor items batching.
* **Change:** passive Mixin profiler on `LoadController` (`propogateStateMessage`, `sendEventToModContainer`), top-15 mods per phase, `-Dakashic.startupLifecycleProfiler=false`. **This Mixin failed at runtime ("LoadController was loaded too early") and was removed in beta.21; beta.31 re-did the idea as an early ASM transformer.**
* **Forestry C2, pack side:** `ForestryC2RuntimeGuard` now requires **6/6** HotSpot CompileCommand exclusions (`Genome.getChromosomes` plus five `ForestryGenomeCompat` helper methods) and logs `[Forestry-C2] Full CompilerOracle pack protection active (6/6)`. The exclusions are delivered from `modpack.jar!/version.json` `arguments.jvm` (only that file differs from the pre-fix `modpack.jar`; the user's `settings.json` carries none). "The rewrite alone is no longer considered sufficient." Java 8u51 harness: 6/6 accepted, guard active, matched=6, rewrite=true. Details and scripts: `investigations/forestry-c2-runtime-test/`, `investigations/forestry-versionjson-packfix/`.
* **Evidence of beta.19 items batching** recorded here: `stagedCalls=15980`, `cancelled=15979`, `batchGlCalls=16`, GL flush 227 ms, ~15963 GL calls saved; items upload previously ~20-32 s.
* Gates: inherited 16/16, JUnit 9/9, guard 6/6 harness, `MixinForestryGenomeC2` absent. AsyncCompat component alpha.2.10.

## 1.1.0-beta.19 - ItemsAtlasBatchPackFix - 2026-09-24 16:23
SHA-256 `c3d2ef2127080898b0a5b0f54305056ee7deb1b8bbb8f50e9b9cf726aab08472` - 271063 B - 127 entries. Base: beta.18.
* **Packaging fix only** (`logicChanged: false`): beta.18 shipped without the inner class `ItemsAtlasUploadBatcher$State`; beta.19 includes it. The name "PackFix" means *packaging*, not "resource pack".
* **Evidence:** build audit.

## 1.1.0-beta.18 - ItemsAtlasBatch - 2026-09-24 16:06
SHA-256 `12f00211e9f8cd66cad9d9a90da7f809d4e1987a72d31461dfbe42edf5169262` - 270312 B - 126 entries. Base: beta.17.
* **Feature:** startup-only batching of the `textures/items` atlas upload (`upload/ItemsAtlasUploadBatcher`, `MixinTextureMapItemsUploadBatch`, `MixinTextureUtilItemsUploadBatch`). One-shot; first vanilla upload passes through; stage buffer `int[atlasWidth*atlasHeight]`; stripe capacity 1,048,576 ints; expects 16 stripe calls for a 4096-wide atlas; requires 0 mip levels, no anaglyph, atlas >= 2048. Disable: `-Dakashic.itemsAtlasBatch=false`. AsyncCompat component alpha.2.9.
* **Known defect:** missing `$State` inner class (fixed by beta.19).

## 1.1.0-beta.17 - ForestryUniversalTransformer - 2026-09-24 15:34
SHA-256 `18177c88421d675da07ab6dc7ed2b5d1437691d95b1b88eeec4c684814238cc7` - 262793 B - 123 entries. Declared base: beta.15 (content-twin of beta.16-ForestryUniversal).
* **Forestry 4.11.36 / Java 8u51 C2 crash, zero-config fix:** a LaunchWrapper transformer (`module/forestry/ForestryGenomeC2Transformer`) replaces the 288-byte `forestry.core.genetics.Genome.getChromosomes(NBTTagCompound, ISpeciesRoot)` with a 4-opcode wrapper that calls `ForestryGenomeCompat.loadChromosomes` (helper's largest bytecode offset: 91). Fail-closed on the exact Forestry fingerprint (SHA-256 `78daf273...`). The JVM CompileCommand stays supported as defense in depth but is no longer required.
* This replaces the Mixin shim approach of beta.16-UniversalForestryC2.

## 1.1.0-beta.16 - ForestryUniversal (alternate) - 2026-09-24 15:03
SHA-256 `3e0bb92a0e7f78f01a15a555c80e5640d64a6145252eb06078d778821e2afffa` - 262795 B - 123 entries. Base: beta.15.
* Same transformer approach as beta.17 (differs in 3 entries: version strings and mod class). **Never installed**: its `README-NOT-INSTALLED.txt` says the Mixin variant was the canonical build because it had stronger completed validation (4 Forestry differential tests, 9 JUnit total, zero-config guard, installed checkpoint). Later events reversed that: beta.17 promoted the transformer, and beta.20 asserts "rejected `MixinForestryGenomeC2` absent". **The reason for the reversal is not documented.**

## 1.1.0-beta.16 - UniversalForestryC2 - 2026-09-24 14:47
SHA-256 `8ec2e72b2fb9488ac759e24705c22a1a05181afb107b861ca67a4c8139a4a483` - 261009 B - 123 entries. Base: beta.15. *Rejected approach.*
* Mixin `@Overwrite` of the private `Genome.getChromosomes` with a 6-byte delegation to `ForestryGenomeC2Shim`, which preserves the original algorithm split into `loadStoredChromosomes`, `repairAndValidateChromosome`, `fillMissingChromosomes` (semantics kept: invalid-slot skipping, `clearInvalidChromosomes` repair, NBT mutation on repair, invalid-allele `RuntimeException`, species-template fallback). Runtime proof markers: log `ForestryGenomeC2Shim ACTIVE...` and property `akashic.forestryC2Shim.executed=true`.
* Live test setup: CompileCommand intentionally removed from the launcher settings; launcher restarted without `JAVA_TOOL_OPTIONS` (2026-09-24 14:50:31), to prove the build protects Java 8u51 by itself. Validation: 4 new differential tests, 9 JUnit total, 16/16 inherited. AsyncCompat component alpha.2.8.
* **Live status:** the checkpoint was written before the result; the approach was dropped by beta.17/20 (see above).

## 1.1.0-beta.15 - MipmapProbe - 2026-09-24 13:40
SHA-256 `1e7008edf76156c07f19be7151554d87c677b675db723a7c61c89e3d5f09bd0d` - 257162 B - 121 entries. Base: beta.14. **Read-only.**
* Extends the upload profiler with Angelica mipmap-generation counters per atlas: `mipChecks` (calls of `GLStateManager.maybeGenerateMipmap(int,int)` while profiling), `mipGen` (actual `RenderBackend.generateMipmap(I)V` invocations), `mipGenMs`. Pinned to Angelica 2.2.18 (SHA-256 `563d907f...`). `MixinAngelicaMipmapProfiler`. AsyncCompat component alpha.2.7.
* Evidence it was built to explain (beta.14 warm boot): FML->menu 5m00; blocks GL path 12.574 s / 19,336 calls / 44.8 MB; items GL path 19.783 s / 15,980 calls / 61.5 MB; all observed uploads at mip level L0.

## 1.1.0-beta.14 - UploadProfiler - 2026-09-24 13:14
SHA-256 `bb352119296eddd4e6e74c8d46a05cb209fedaefdb8f755c120ee8422a0f0ddc` - 255862 B - 120 entries. Base: beta.13. **Read-only.**
* `profile/TextureUploadProfiler` + `MixinTextureUtilUploadProfiler` measure `TextureUtil.uploadTextureSub`: total, filter/clamp setup, CPU `copyToBufferPos`, `glTexSubImage2D`, GL call count, bytes, and per-mip-level breakdown. Marker `UploadBreakdown path=textures/blocks|items ...`. AsyncCompat component alpha.2.6.
* Last accepted performance point (beta.13, cache HIT): FML->menu **6m24**, final texture reload **87.8 s**; remaining cost GL upload blocks 12.3 s + items 18.2 s (~30.5 s).

## 1.1.0-beta.13 - StitchCache - 2026-09-24 04:22
SHA-256 `4ea949e6962e09cee40cedb2da0bdc862e58e3cd77fede3e09334fedf95a570d` - 250914 B - 118 entries. Base: beta.12.
* **Feature:** persistent, fail-closed cache of the **Stitcher geometry** (`cache/StitchLayoutCache`, `MixinStitcherLayoutCache`). Stores only final atlas width/height and per sprite: name, packed x/y, packed w/h, final rotation. It never stores pixels, PNG data, GL textures/IDs or mip contents. Validated by a SHA-256 fingerprint over the format version, mip level, max atlas size, power-of-two mode, max tile size, sorted sprite names/dimensions, effective holder dimensions after the current Angelica gutter logic and initial rotation; payload is CRC-32 protected. Any mismatch/corruption/failure -> cache rejected, normal `Stitcher.doStitch` runs, and a successful normal layout reseeds the cache. Disable: `-Dakashic.stitchLayoutCache=false`.
* Measured baseline from beta.12 (no ParallelMipMap): FML->menu 7m06; final texture reload 115.8 s; blocks stitch 18.8 s + items stitch 11.2 s (~30 s); GL upload blocks 12.6 s + items 18.3 s (~30.8 s). After this build (cache HIT) see beta.14 above. AsyncCompat component alpha.2.5.
* Run protocol: first boot MISS -> SEEDED; second identical boot HIT.

## 1.1.0-beta.12 - AtlasProfiler - 2026-09-24 03:53
SHA-256 `ec498ac793af3dfc755a71b71b15b7bb85fae742b5727d1085c41975d5e274ed` - 236711 B - 114 entries. Base: beta.11. **Read-only.**
* Adds a `TextureMap` atlas profiler inside `MixinTextureMapHybridAsync`: total time, icon registration, ImageIO decode, `Stitcher.doStitch`, GL allocation, GL upload, Forge pre/post-stitch hooks and residual time. AsyncCompat component alpha.2.4. Delta: mod class, that mixin, the refmap, version files (5 entries). No checkpoint; described by its build audit.

## 1.1.0-beta.11 - Async-Forestry - 2026-09-24 03:03
SHA-256 `1fb3947f88442e4f9ebe6bdc8526e7ed288d31bbfa7f0f04ad8da220fa3a152d` - 234571 B - 114 entries. Base: beta.8 (**not** beta.9 or beta.10).
* **Merges the AsyncCompat alpha.2.3 hybrid icon scheduler** into ThePatcher (`dev/akashic/asynciconcompat/*`, `MixinTextureMapHybridAsync`, `mixins.akashicasynccompat.json` + refmap). The standalone `Akashic-Hodgepodge-AsyncCompat` mod is no longer installed. Hodgepodge's own async stays off (`B:asyncIconLoading=false`, `B:removeExtraIconLoad=true`). Icon registration whose owner is in an unsafe root runs on the client thread: `team.chisel.`, `com.cricketcraft.chisel.`, `mekanism.`, `powercrystals.minefactoryreloaded.`, `cofh.` (the `cofh` rule comes from an observed `THashMap` corruption in `cofh.core.render.IconRegistry` during Thermal Expansion's `BlockWorkbench` registration). Abort cleanup: cancels pending futures, completes in-flight ones exceptionally, clears state, `shutdownNow`, cleans stale executors on reload, tolerates late worker completions.
* **Forestry / Java 8u51 native crash:** evidence `EXCEPTION_ACCESS_VIOLATION` on `C2 CompilerThread1`, JRE 1.8.0_51-b16, compile task `forestry.core.genetics.Genome::getChromosomes (288 bytes)`. Mitigation restored: `-XX:CompileCommand=exclude,forestry/core/genetics/Genome.getChromosomes` (exact syntax validated on the Technic Java 8u51: prints `CompilerOracle: exclude forestry/core/genetics/Genome.getChromosomes`). `module/forestry/ForestryC2RuntimeGuard` runs early in the loader, checks the argument and logs whether it is active. Forestry bytecode is **not** rewritten in this build.
* Delta vs beta.8: mod class + loading plugin changed; 6 added entries (guard, `CompatHooks`, `CompatState`, the mixin, mixin config, refmap). Gates: inherited 16/16; 24 targeted checks (ZIP CRC, Mixin bootstrap, alpha.2.3 bit identity, CoFH/MFR/Chisel/Mekanism guards, abort cleanup, Forestry guard, exclusion of the beta.9/10 experiments, Java 8 bytecode).
* Benchmark noted: last clean stable baseline FML->first cinematic menu ~7m25; the alpha.2.2 7m13 run is **not** a valid benchmark because its first final texture reload failed and Minecraft performed resource-pack recovery.
* Full rollback set is described in the checkpoint (beta.8, standalone AsyncCompat alpha.2.2, `settings.json`, `hodgepodge.cfg`).

## 1.1.0-beta.10 - Cinematic-Angelica - 2026-09-23 17:49
SHA-256 `3182e7e3d6b51854eae008ff8eb8f346a1d0a8b291740ceff8dab9c5fabc9dab` - 232088 B - 111 entries. Base: beta.8 (**not** beta.9). *Experiment, not inherited.*
* **Why beta.9 was abandoned:** the live test showed the beta.9 transformer registered but its target `net.machinemuse.numina.render.RenderState` was never loaded during a boot that still produced white world blocks, so beta.9 was not on the failing path.
* **New evidence:** `br.com.redeakashic.cinematic.render.RawScope` (the Akashic Cinematic Menu) was loaded and rewritten by Angelica's redirector (2559 -> 2646 bytes). `RawScope` uses `glPushAttrib(GL_ALL_ATTRIB_BITS)`, disables texture targets on all units and relies on `glPopAttrib()`, which Angelica 2.2.18's GLSM redirector maps to its own state stack - a plausible `GL_TEXTURE_2D` leak. The checkpoint calls this "a hypothesis until live beta.10 acceptance".
* **Two fixes:** (1) *Cinematic RawScope state fence* - after `RawScope.close()` returns, a reflection call replays GLSM state to the backend, disables lighting, sets texture unit 1 off / unit 0 on, replays again, and logs cache-vs-driver `GL_TEXTURE_2D` before->after (`-Dakashic.cinematicAngelicaStateFence.disable=true`). (2) *Angelica VSync fail-soft* - the single `Display.setVSyncEnabled` call in Angelica 2.2.18 `Lwjgl2GLRenderBackend.applyVSyncMode` is routed through `AngelicaVSyncGuard`, which drains/logs pending GL errors and catches the `OpenGLException` (`GL_INVALID_ENUM`, 1280) instead of crashing (`-Dakashic.angelicaVSyncGuard.disable=true`).
* Gates: 6 targeted (exact transform, kill-switch byte-identical, shape-mismatch fail-closed, for both patches); inherited 16/16; binary audit +3 classes.
* **Live result** (from the A/B bundle `investigations/Angelica-Celeritas-AB-2026-09-23/`): "beta.10 loaded and executed its two patches; the world stayed white"; GL error 1280 was already pending before the VSync call; the `texture2D cache=true driver=false` mismatch is *not by itself a bug* (that texture is FFP-emulated). Beta.9/10 "did not fix the symptom and must not stay as an extra variable" during the A/B.

## 1.1.0-beta.9 - MPS-Angelica - 2026-09-23 16:42 (FINAL-CANDIDATE `cefc4f7b`) and 16:40 (earlier build `695d6bd9`)
SHA-256 `cefc4f7b13e9c9bdba5f3c2c3c4a534d75a7d22096c6ea012737ef671e885e70` (233345 B) and `695d6bd9681070bba8bc8e80bc9bc89d9ac02b2b524725dcbc30dc024e116740` (233341 B), 113 entries each, differing in one class. Base: beta.8. *Experiment, not inherited.*
* **Hypothesis:** Numina's `RenderState` (`on2D`, `off2D`, `blendingOn`, `blendingOff`, `glowOn`, `glowOff`) relies on `glPushAttrib/glPopAttrib`, which Angelica 2.2.18's copy-on-write GLSM does not restore properly -> invisible/translucent blocks with Modular Powersuits.
* **Change:** `module/mps/MpsAngelicaCompatTransformer` redirects exactly those six calls to a compatibility push/pop (`MpsAngelica218StateCompat` + `$Snapshot`, `$StateStack`) that explicitly saves/restores the state families Numina mutates. Fail-closed on exact fingerprints (Angelica 2.2.18 GLStateManager incl. Java 8/17/21 multi-release variants; Numina 0.4.1.105 `RenderState`). Kill-switch `-Dakashic.mpsAngelica218.disable=true`. Does not downgrade Angelica or touch GLSM globally.
* Gates: 7 targeted transformer gates (exact, forced, pre-transformed owners, kill-switch, Angelica mismatch, Numina mismatch, shape mismatch - evidence in `versions/Akashic-ThePatcher-beta9-MPS-Angelica/final-mps-transformer-gate.txt`), inherited 16 gates (the earlier build's README says 17/17), double rebuild identical.
* **Live result:** did not participate in the failing render path - see beta.10.

## 1.1.0-beta.8 - 2026-09-22 14:05
SHA-256 `010c3b9f4fdd20528a772904f13238aa836c8af13759aebfe7184ed07beed44b` - 224019 B - 108 entries. Nearest: beta.7. **Binary only** (found as rollback copies and as `...-beta.8-BASELINE.jar`).
* Delta vs beta.7: `module/rgb/AngelicaTextCompat` added; `AngelicaDecorationPostProcessor`, `RgbFormatBridge`, `RgbFormatPostProcessor`, `RgbTextTransformer` changed. From this point it is the "verified production beta.8" that every later checkpoint rebuilds from, and the origin of the 16-gate inherited regression suite (RGB trim 16128 cases / 327169 checks; wrapping 768 + 10028 cases; format continuation 3072; legacy parity 20256; bridge 5182 + 3003; transformed format 4004).
* **No source and no checkpoint for beta.8 itself.**

## 1.1.0-beta.7 - 2026-09-14 22:15
SHA-256 `6b0f6a4dd0cb4a7d06eadcc7211be44aa99bda5e31e3b5720e34a1aaafc4517d` - 220825 B - 107 entries. Nearest: beta.3. **Binary only** (found in AkashicCinematicMenu QA instances).
* Delta vs beta.3: DimDoors client sync as a different design from beta.4 (`DimDoorsClientAccess`, `DimDoorsClientSyncHooks`(+`$Pending`), `DimDoorsClientSyncTransformer`(+`$ShapeMismatch`), `DimDoorsClientTickListener`; module switch `module.dimDoorsClientSync`); RGB format work (`RgbFormatBridge`, `RgbFormatPostProcessor`, `AngelicaDecorationPostProcessor`; `RgbTextTransformer` and `PatchModule` changed).
* **beta.5 and beta.6 are missing.** No source, no checkpoint.

## 1.1.0-beta.4 - 2026-09-08 04:12 *(side branch)*
SHA-256 `38a41936cd3a82dca08c351ae3b4901f13900b2a71a5c1e17c0be66bd0b1ee2c` - 216004 B - 112 entries (110 classes). Base: beta.3.
* **Crash fixed:** client crash 2026-09-08 03:13:45 in `PocketManager.getDimensionData`, line 494 of Dimensional Doors 2.2.6, called by the watcher of the `TileEntityDimDoor` S35 update; the `dimensionData` map is null. NBT update happens *before* the failing notification.
* **Design:** preserve NBT reading; intercept only the notification that creates the link; the two dimension queries keep null-returning semantics when the map is absent. The notification is **deferred** until the native map is loaded and connected and the source dimension exists - no fake roots, no early `PocketManager.load`. Replay uses the original watcher. The queue holds weak references to world, tile and connection; drops old state, replaced tiles and duplicates. Limits: 512 notifications, 64 lookups per tick, expiry after 600 ticks (checked per entry). Expiry/overflow are logged and never reported as synchronized. Switch `module.dimDoorsClientSyncGuard` in `config/akashic-thepatcher.properties` (default on).
* **Preservation:** 94 of beta.3's 96 classes byte-identical; the coordinator gets a registration hook and the main class a version + lifecycle method. Built as a **reproducible binary overlay** on beta.3 (fixed hash), not a full recompile; two clean builds gave the same SHA-256. 17 validation steps all exit code 0; includes a controlled-fixture run of the real DimDoors/NBT/S35/watcher binaries and Java 8 runs. The original defect is reproduced before the fix.
* **Limits stated by the author:** no graphical client, no authenticated proxy route was run; "approved for isolated homologation only"; does not replace CubicChunks dev.6 fixes; does not promise to fix every dimension-sync divergence.
* Sources of this overlay: `versions/_workspace-AkashicDev-ThePatcher-1.1.0-beta.4/` (Gradle-less `javac` workspace with `Overlay.java`, `WorldFixture.java`, sources and `evidence/` javap dumps of the beta.3 classes it touched).
* Superseded: beta.7 solves DimDoors client sync with a different architecture and does not contain beta.4's classes.

## 1.1.0-beta.3 - 2026-09-08 03:28 *(base)*
SHA-256 `d39feb760fd74b3fd596b50832fd85f80d0d056ec47f33bfa48a244415bd7fb0` - 197009 B - 98 entries (96 classes).
* The oldest build on disk and the base of everything: a unified client compatibility / handoff patch bundle for the Forbidden Series 1.7.10 network (`mcmod.info`: "Unified client compatibility and handoff patch bundle ... Consolidates the validated Forbidden Series and Akashic compatibility modules"). It already contains the RGB chat/text modules, the Backhand, Baubles, Handoff, Hologram and Register modules, MOTD, Botania cache, Mekanism creative guard, IndustrialUpgrade guards, NecroTempus boss bar and the sampler HUD guard (see [ARCHITECTURE.md](ARCHITECTURE.md)).
* Found as `base/` inside the beta.4 workspace. **No source, no checkpoint.** beta.1, beta.2, beta.5 and beta.6 are not on disk.
