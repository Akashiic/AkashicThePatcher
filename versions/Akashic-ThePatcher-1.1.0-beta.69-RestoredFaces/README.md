# Akashic-ThePatcher 1.1.0-beta.69 — RestoredFaces

Fixes the screen that breaks when the player looks away from Mekanism cables in a full base: solid blocks vanish, the hand is seen from the inside, and the hotbar, the texts and the map of the HUD are gone. It is beta.68 plus one transformer. It also corrects what the debugger said about itself.

## The defect

OpenGL hides one side of each face. The game chooses the side once, when it opens, and never again.

Angelica 2.2.57 keeps two groups of queued draws, one of model parts and one of block entity meshes. Each saves the OpenGL state when it starts to draw and gives it back when it ends. When a draw of a mod has to come after what is queued, `TranslucentPeel.flush` draws the opaque part of both groups and leaves both saves open, the meshes inside the model parts. The model parts end first and take the save of the meshes with them; the meshes still believe that they have one, draw the rest without saving anything, and what they set stays.

beta.68 is what made it show: it gave Angelica both groups (`RendererBatches`, the model parts; `PipeContents`, the contents of the cables, which are drawn with the front hidden). While a cable is in view, its own draw puts the side right again. Looking away from it leaves the whole game inside out.

## What changes

* **Saves closed in order** (`DrawStateTransformer`). `ModelPartBatcher.drawOpaque` and `TesrBatchRenderer.drawOpaque` close their save when the opaque part is done (`AngelicaBufferSource.pauseBatch`, which Angelica has for this), and open another one for the rest.
* **A net below it** (`DrawStates`). The side that is hidden is put back after each creature or block that changes it, and at the start of each frame. The log names, once, each renderer that left it changed.
* **Cables** (`PipeContents`). The state is given back also when the draw fails.
* **Debugger** (`/depurador`). Asking the graphics card for the time made the game wait for it on every frame (about 5 ms on an Intel UHD); it is asked every 20 s. What the recording costs has its own line. Time in the events of Forge and DragonAPI goes to the mod that they call. The report has the frame rate along the recording, says when Java was still compiling the game, and counts the times the faces were put back.

Kill-switch: `-Dakashic.drawStates.disable=true` (the whole fix). With beta.68, `-Dakashic.pipeContents.disable=true` avoids the defect; it is not needed any more.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.69-RestoredFaces/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.68-FrameCost/!Akashic-ThePatcher-1.1.0-beta.68-FrameCost.jar' /path/to/new.jar
```

The compiler uses the stubs of beta.68. `tools/PatchBeta69.java` edits the loading plugin of this JAR.

## Gates (`test/check.sh`)

* Deterministic double build. Exact delta against beta.68: the manifest, `mcmod.info`, the mod class (version), the loading plugin and five classes change; the classes of `DrawStates` and `DrawStateTransformer` are added.
* `FrameCostGate` of beta.68 again, on the new classes.
* `RestoredFacesGate`, `-Xverify:all`, Java 8 and 21:
  * the real classes of Angelica 2.2.57, the ones for Java 8 and the ones for Java 17: each closes its save right after the opaque draws, by a field and a method that exist. The real `EntityRenderer` starts the frame with the check. A class with another shape comes back untouched.
  * a block and a creature that change the side, also when they throw: put back. One drawn inside another that changed it on purpose leaves it as it was. With the switch, nothing is touched.
  * a cable whose draw fails gives the state back.

## Live test (cloud)

Whole pack (TEOF 7.6), OpenJDK 21, single-player, no graphics card. The scene has 50 kinds of machine, 40 energy cables and 20 fluid pipes on chests; the camera looks at them and then away, and each stage of the frame is asked for its OpenGL state.

| | Wrong readings in each pass |
| --- | --- |
| beta.68 (4 passes) | 247 |
| beta.68 without `PipeContents`, or without `RendererBatches` (2 passes each) | 0 |
| beta.69 (2 passes) | 0 |
| beta.69 with `DrawStates.enabled` off, so only the saves in order (2 passes) | 0 |

The picture from the same place has the hotbar, the texts, the map and the hand right again. Another 300 kinds of machine, 50 at a time with the same cables: no wrong reading.

Not tried: Windows, a real graphics card, shader packs, the base where the defect was seen.
