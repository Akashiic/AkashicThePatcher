# Akashic-ThePatcher 1.1.0-beta.68 — FrameCost

Less work repeated on every frame and tick, and a debugger that says where the time of a session goes. It is beta.67 plus one transformer, its helpers and the debugger. The game shows and does the same as before.

## What changes

* **Forge events** (`EventLanes`). `EventBus.post` reaches every handler of the pack through the same two call sites, which the JIT cannot resolve. Once a list of handlers proves hot, a class is generated with one direct call per handler: same order, phases, cancelling, results and exceptions. The list stays the source of truth: a new handler takes effect on the next post. It stands aside while Opis or the debugger times handlers.
* **JourneyMap minimap** (`MinimapBatch`). Three draws per creature become one draw per run of equal textures, with every square at the same place, height and order. Players, names and the full screen map are not touched.
* **OBJ models drawn in parts** (`ModelPart`). With Angelica a whole Forge OBJ model is a buffer on the graphics card, but `renderPart`, `renderOnly` and `renderAllExcept` still sent every vertex on every frame (BiblioCraft, Galacticraft, Extra Planets, Thaumcraft, Immersive Engineering and others). From its second draw on, each part is a buffer too. Each draw checks one face in turn, so a mod that changes a model gets a new buffer, and a part that keeps changing goes back to the original draw.
* **Witching Gadgets mirror** (`MirrorFrame`). Its frame took 1,056 draws per mirror and frame, always the same. It is one buffer.
* **Light of new terrain** (`LightMarks`). ArchaicFix asked the renderer to rebuild the same few sections once per block whose light changed. It asks once per section in each run; every other listener still hears of every block.
* **Industrial Upgrade magnet** (`MagnetScan`). Every half second, all in the same tick, each magnet asked for the machine at 9,261 positions to know whether another magnet was near. It looks at the machine lists of the chunks instead. This one also runs on the server.
* **Angelica's batches with DragonAPI** (`RendererBatches`). Angelica draws the model parts of creatures and machines in groups. It hooks the line of the game that calls each renderer, and DragonAPI replaces that same line with its own event, so in this pack Angelica never saw a renderer start and every part of every creature, chest and machine was one draw. DragonAPI's two events now call the renderers with what Angelica does at its hooks around them; the watchers of DragonAPI still run before and after. The renderers that looked different in a group (compared in the game, picture by picture: rainbow colors, parts that hide one another) are named in `RendererBatches.ALONE` and are drawn as before; `-Dakashic.rendererBatches.alone=<class names>` adds more. The game compiles the boxes of a model part once, with the scale of its first draw; Angelica built the part again at each new scale, so a renderer that passes something else in that argument changed size on every frame (the Blood Magic meteor passes the partial tick). `ModelRenderer` now remembers the scale of its list and the batches use it.
* **Names for DragonAPI's textures** (`TextureNames`). DragonAPI loads its textures itself and binds them by number, so Angelica could not tell which texture a part used and left out the 147 renderers of RotaryCraft, ReactorCraft, ElectriCraft, ChromatiCraft and Armourer's Workshop's blocks, some of them with 95 draws per machine. Each of these textures now has a name in the texture manager, registered the first time it is bound, and Angelica is told of every bind.
* **Contents of Mekanism's cables and pipes** (`PipeContents`). What flows inside each cable, conductor, tube and pipe was put together again on every frame, side by side, and drawn on its own. The shape depends only on the connections, the icon and, for a fluid, the level, so each shape is one mesh in Angelica's cache and all the pipes of that shape are drawn together. The amount and the temperature are the color of each copy. Outside a pass of Angelica the original draws.
* **Small cubes of ChromatiCraft** (`CubeFaces`). The cubes that fly around the altars and crystals took 14 draws each, or 28 with an outline. They take one, and one more for the outline. The lines at the back of an outlined cube, which were drawn between its faces, are drawn after them; the rest is the same triangles in the same order.
* **Fossils dinosaurs** (`HerdChecks`). On every tick, on the client and on the server, each dinosaur searched 9,801 positions for plants, twice, and 64 blocks for its kind, twice, for an answer it uses once a minute (0.5 ms per dinosaur and tick on the client). It searches on that tick only. A dinosaur that follows a flock also joined it again on every tick, so the list grew without end and its leader walked all of it; it joins once.
* **Dynamic Surroundings sounds** (`SoundReads`). The file of a small sound was read on the game's thread the first time it played (a 409 ms freeze in one session, on a slow disk). The sound thread reads it, as it already did with the big ones.
* **Tessellator vertices** (`VertexWriters`). GTNHLib (0.11.54 and 0.12.11) copies each attribute of each vertex through an interface call. The order of the integers is read once per format, from the attributes themselves, and copied in one loop.
* **Repeated lookups** (`FrameCosts`). AM2 PlayGround listed all the methods of a class for each living entity and tick; Ars Magica 2 wrote the UUID of each one as text and took seven modifiers off entities that never had an effect; The Aether, Galacticraft and three `Reflect` classes of this JAR looked the same members up each tick or frame.
* **Fossils and Archeology fish** (`FishCrowd`). The game counts them as land animals, so the limit of water creatures never stopped them, and thousands gathered in deep water. Natural spawns now stop at 40 fish per player in a world and at 12 within 24 blocks. Eggs, buckets and spawn eggs are not limited. The search for a mate runs only on the server and for a grown fish, or one that has just mated and still has to tell the other.
* **JourneyMap's outline of the loaded chunks** (`LoadedChunks`). It crosses out the edges between two chunks. A chunk that is twice in the game's list, which happens while a dimension makes its terrain, puts back an edge that was crossed out, and the server stopped with `NoSuchElementException`. Each chunk counts once. This one runs on the server.
* **Thread priorities** (`ThreadPriorities`). On Windows the JIT threads run above the threads of the game. The client thread gets priority 9 and the integrated server 7; the threads they create go back to 5. Client only, with more than four logical processors.
* **Debugger** (`/depurador`). See below.

Kill-switches: `-Dakashic.frameCost.disable=true` for all the edits, or `-Dakashic.frameCost.skip=EventBus,MiniMap,...` (simple class names) for some; `-Dakashic.eventLanes.disable=true`, `-Dakashic.minimapBatch.disable=true`, `-Dakashic.modelParts.disable=true`, `-Dakashic.mirrorFrame.disable=true`, `-Dakashic.lightMarks.disable=true`, `-Dakashic.magnetScan.disable=true`, `-Dakashic.rendererBatches.disable=true`, `-Dakashic.textureNames.disable=true`, `-Dakashic.pipeContents.disable=true`, `-Dakashic.cubeFaces.disable=true`, `-Dakashic.herdChecks.disable=true`, `-Dakashic.soundReads.disable=true`, `-Dakashic.vertexWriters.disable=true`, `-Dakashic.threadPriorities.disable=true`, `-Dakashic.profiler.disable=true`. The limits of the fish: `-Dakashic.fish.perPlayer=40`, `-Dakashic.fish.near=12`.

## Measured

In the TEOF 7.6 pack, in the cloud without a graphics card, processor time of the client thread. Each change was turned on and off inside one game, in alternating slices.

| Scene | Change | Before | After |
| --- | --- | --- | --- |
| Spawn | `EventLanes` | | 6% less per frame, 17% less per tick |
| Spawn | `MinimapBatch` | | 9% less per frame (2.8 ms) |
| 16 mirrors | `MirrorFrame` | 22.1 ms per frame | 15.2 ms |
| 112 BiblioCraft blocks | `ModelPart` | 16.1 ms per frame | 13.8 ms |
| Open sea | `VertexWriters` | 5.0% of the frame | 0.9% |
| 60 OreSpawn creatures | `RendererBatches` | 36.2 ms per frame | 13.7 ms |
| 32 Mekanism energy cubes | `RendererBatches` | 23.2 ms per frame | 10.2 ms |
| One of each Mekanism machine, with creatures | `RendererBatches` | 21.4 ms per frame | 14.9 ms |
| 45 vanilla creatures | `RendererBatches` | 8.8 ms per frame | 7.9 ms |
| 40 machines each of ChromatiCraft to ReactorCraft, RotaryCraft (two sets), and 26 more | `RendererBatches` with `TextureNames` | 25.7, 19.2, 15.7, 17.0 ms per frame | 18.3, 10.2, 10.1, 11.6 ms |
| 256 full Mekanism cables, 256 fluid pipes, 256 gas tubes | `PipeContents` | 13.9, 11.9, 13.2 ms per frame | 9.2, 9.0, 8.6 ms |
| About 20 ChromatiCraft altars | `CubeFaces` | 35.8 ms per frame | 17.4 ms |
| Open sea, empty land | `RendererBatches` | | no difference |

## The debugger

A client command; it needs no permission and sends nothing anywhere.

* `/depurador [segundos]`: records (60 seconds by default) and writes `logs/akashic-depurador/<date>.txt`, in Portuguese, with a summary in the chat.
* `/depurador vigiar`: stays on and records only the slow frames, until `/depurador parar`.

The report has the frame times and each drop with its cause (garbage collection, a call, or the mods it is spread over), what limits the frame rate (processor, graphics card or the frame limit), the parts of the frame, memory and collections, the processor time of each thread, the clock of the processor along the recording (heat), and the share of each mod, event handler, entity, block entity and particle. The `.col.gz` beside it holds the raw stacks for a flame graph.

It samples the stack of the client thread every 5 ms from another thread, so it misses no native call and slows the game little: in one session, 26.8 and 27.9 FPS without it and 25.8 and 28.3 with it.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.68-FrameCost/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.67-DimensionSwitch/!Akashic-ThePatcher-1.1.0-beta.67-DimensionSwitch.jar' /path/to/new.jar
```

`stubs/` has the few types of Forge and of the other mods that the sources call, for the compiler only. `tools/PatchBeta68.java` edits five classes of this JAR that exist only as bytecode.

## Gates (`test/check.sh`)

* Deterministic double build. Exact delta against beta.67: the manifest, `mcmod.info`, the mod class (version, and the line that installs the debugger), the loading plugin and three `Reflect` classes change; the classes of two packages are added.
* `FrameCostGate`, `-Xverify:all`, Java 8 and 21, with the real `EventBus` (Forge 1614) and `VertexFormat` (GTNHLib 0.11.54), and classes with the shapes of the other mods' (`test/fixtures`):
  * 4,800 random posts with up to 150 handlers that cancel, un-cancel and throw: same calls, phases, results and exceptions.
  * all 17 vertex formats of GTNHLib: same bytes and end address.
  * 200 random minimaps: same squares, heights and order, in fewer draws.
  * a model part that changes its texture, loses a face, moves, or is drawn inside a display list, and the mirror: same vertices and colors as the original, one buffer at most, none for a part that keeps changing.
  * light: the renderer is asked for the same sections and other listeners hear every block.
  * 120 random groups of magnets: each gives way in the same cases, without asking for a position.
  * DragonAPI's events: the calls around a renderer are the ones of Angelica, in the same order, also when it throws.
  * a model part drawn in a group keeps the scale of its display list, and gets a new mesh when the list is compiled again.
  * DragonAPI's textures: every bind reaches Angelica with a name that gives back the same number, and nothing else about the bind changes.
  * dinosaurs: the same moods on every tick, one search a minute, one place in the flock.
  * sounds: the game's thread reads no file, except the silence the mod keeps for errors.
  * the small cubes: the same triangles, then the same lines, with the same colors and width, in one or two draws.
  * the outline of the loaded chunks is the same with a chunk listed twice.
  * cables: one mesh for one shape, another for other connections, the color, light and culling of the original and the state given back; the original draws outside a pass of Angelica and with the switch.
  * lookups, effects, fish and priorities: same answers, and the skipped work is skipped. Two fish that mate both get their new age.
  * a class with another shape comes back untouched.

## Live test (cloud)

Whole pack (TEOF 7.6), OpenJDK 21, single-player, no graphics card.

* Every change was turned on and off inside one game, in alternating slices; the table above has the numbers.
* 1,289 kinds of machine and about 850 creatures were compared in pictures with the groups on and off. The ones that looked different are in `RendererBatches.ALONE`. The 146 machines that `TextureNames` brings in were compared the same way, from near: no difference.
* Water, gas, energy and heat in Mekanism's pipes were compared in pictures with `PipeContents` on and off, from the same place: no difference beyond the animation of the textures.
* 56 dimensions visited with `/depurador` on; whole games with all the changes together: spawn, open sea, Nether, Twilight Forest and back.

Not tried: Windows, a real graphics card, shader packs, the real server.
