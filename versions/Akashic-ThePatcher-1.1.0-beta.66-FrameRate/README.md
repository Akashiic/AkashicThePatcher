# Akashic-ThePatcher 1.1.0-beta.66 — FrameRate

Less work per frame on the client thread, the one that limits the frame rate of TEOF on most machines. Client only. It is beta.65 plus one Mixin config with three independent changes.

## What changes

* **Occlusion culling** (`OcclusionCulling`). Angelica's entity culling asks whether the 16-block section around an entity is in view, so a room behind a wall is still drawn, entity by entity. Now lines go from the camera to a grid of points on the faces of the entity's box; when full opaque cubes stop all of them, the entity or block entity is not drawn.
  * Four covered checks in a row to disappear, each with the grid of points shifted by half a cell, and one free line to come back. The box has a margin of 0.5 to 1.5 blocks.
  * At most 0.4 ms per frame; past it, everything is drawn. Blocks already looked up in the same tick come from a bitmap around the camera, so a check costs about 3.5 µs.
  * Always drawn: players, named or leashed mobs, bosses, holograms, and kinds whose models or beams leave their box or show through walls (Reika's mods, EnderIO, Thaumcraft nodes, CustomNPCs, Waystones, Galacticraft and others, listed in the class).
* **Lazy texture animation** (`LazyAnimations`). With `animate_only_visible_textures`, Angelica still walks every animated sprite (about 1,270 in TEOF) each tick to count frames. A sprite nobody drew now sleeps and catches up, to the exact frame, when it is drawn again.
* **Particle movement** (`ParticleMove`). A particle in free air skips the full collision search. The result is the same as vanilla's, bit by bit.

Kill-switches: `-Dakashic.occlusionCulling.disable=true` (or `-Dakashic.occlusionCulling.blockEntities.disable=true` for block entities only), `-Dakashic.lazyTextureAnimation.disable=true` and `-Dakashic.particleMove.disable=true`.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.66-FrameRate/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.65-VaultEventHandlers/!Akashic-ThePatcher-1.1.0-beta.65-VaultEventHandlers.jar' /path/to/new.jar
```

## Gates (`test/check.sh`)

* Deterministic double build. Exact delta against beta.65: the manifest, `mcmod.info` and the mod class (version) change; the Mixin config and its classes are added.
* `FrameRateGate`, `-Xverify:all`, Java 8 and 21: Mixin applies every mixin to the real 1.7.10 classes, with and without Angelica 2.2.57, and none on a server. A sprite that slept ends on the same frame as one that did not, in 4,800 random cases.

## Live test (cloud)

PASS in the cloud: TEOF 7.6, OpenJDK 21, lwjgl3ify 3.1.2, Angelica 2.2.57, Xvfb + llvmpipe, 4 cores, single-player, render distance 4, CPU time of the client thread. Alternating each change on and off in one session: occlusion culling 17.0 ms per frame against 19.6 ms (18.4 against 21.3 in a second session; no difference inside a small house), lazy animations 3.7 ms per tick against 4.3 ms, particle movement 4.1 against 4.3 ms and 3.9 against 4.1 ms. Culling checked with depth queries while the camera circled a house with a door and windows: of 9,288 checks of hidden objects, 5 still showed a part, a few pixels through a narrow gap. 80,000 particle moves equal to the original. The mixins also apply on the start that reads the class vault. Not tested there: Windows, a real GPU, a server, shaders. These measurements were made with the same classes on top of beta.64. In beta.66 the 15 added entries are byte-identical to the ones measured, and the rest is beta.65. The pack's owner then played with beta.66 on Windows and reported that it works well (no measurements from that session).
