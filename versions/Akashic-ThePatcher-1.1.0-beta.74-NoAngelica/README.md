# Akashic-ThePatcher 1.1.0-beta.74 — NoAngelica

The game opens again on computers where Angelica is not installed or was switched off. It is beta.73 with two classes split in four.

## The defect

The launcher of a player with an Intel HD Graphics 2000 (OpenGL 3.1) had switched Angelica off. The game stopped before the first menu:

```
java.lang.NoClassDefFoundError: com/gtnewhorizons/angelica/glsm/states/PolygonState
    at net.minecraft.client.renderer.EntityRenderer.func_78480_b
```

Since beta.69 the game calls `DrawStates.frame()` at the start of each frame. `DrawStates` was meant to work without Angelica: it has a `catch (LinkageError)`. But Java checks a whole class before its first line runs, and for that check it had to load `PolygonState`, a class of Angelica. The error came before the `catch` could help.

`PipeContents` had the same defect since beta.68. It draws what flows inside the cables and pipes of Mekanism, so without Angelica the game would stop at the first one in sight.

## What changes

| Called by the game, no type of Angelica | Needs Angelica |
| --- | --- |
| `DrawStates` | `FaceStates` (new) |
| `PipeContents` | `PipeMeshes` (new, the code of the old `PipeContents`) |

Without Angelica the first ones find out that the second ones cannot be loaded, write one line in the log, and Minecraft and Mekanism draw as they always did. With Angelica the same code runs as before. The switches `-Dakashic.drawStates.disable=true` and `-Dakashic.pipeContents.disable=true` stay.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.74-NoAngelica/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.73-QuietMic/!Akashic-ThePatcher-1.1.0-beta.73-QuietMic.jar' /path/to/new.jar
```

## Gates (`test/check.sh`)

All pass on Java 8 and Java 21:

* the build gives the same bytes twice, and only the listed entries of the JAR differ from beta.73;
* `NoAngelicaGate`, with no Angelica in the class path: the calls of the first frame and of the four kinds of Mekanism pipes work. It then loads every class of `module/`: only `FaceStates` and `PipeMeshes` (with its inner class) need Angelica. The JAR of beta.73 fails in the same test, as it did for the player;
* the gates of beta.68 and beta.69 run again on the new classes, with Angelica.

## Tried in the game

The pack TEOF 7.9 on Linux with Java 21, single player. With Angelica taken out of `mods/`: beta.73 stopped before the menu with the error of the player, twice; with `-Dakashic.drawStates.disable=true` it reached the world and crashed at the first Mekanism pipes (`TesrMeshBuilder`). beta.74 opened the menu and a world, ran for almost three minutes, and drew 36 cables, pipes, tubes and conductors of Mekanism without a crash. With Angelica back, beta.74 ran in the same scene without a crash.

Not tried: Windows, an old Intel card, a server with players.
