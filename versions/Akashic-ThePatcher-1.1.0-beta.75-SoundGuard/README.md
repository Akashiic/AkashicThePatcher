# Akashic-ThePatcher 1.1.0-beta.75 — SoundGuard

A sound file that cannot be opened or read no longer freezes the game. It is beta.74 with one new transformer and a quieter log.

## The freeze

After nine hours of play the game stopped answering, without a crash report. The last lines about sound in the log, some 28 seconds before:

```
Error in class 'CodecJOrbis'
java.io.IOException: Resource does not exist: minecraft_26.4.1:sounds/ambient/underwater/underwater_ambience.ogg.mcmeta
```

`CodecJOrbis` belongs to the sound library that Minecraft 1.7.10 ships. Three threads take part:

1. **Streamed sounds.** The codec could not open the file. Its `read()` asks for more until the sound has ended, and after a failure it never says that it has ended. The thread turns in place and keeps the lock of the streamed sounds.
2. **Sound commands.** The next long sound (music, rain) needs that lock. This thread waits for it, and meanwhile keeps the lock of all sounds.
3. **The game.** In the next tick it asks whether a sound is playing, needs the lock of all sounds, and waits forever.

A file that ends in the middle does the same. If the second try after a failure works, another defect stops thread 1 with a `NullPointerException`: music and ambience are gone until the sounds are loaded again.

Why the file "did not exist" is a defect of its own, in the resource pack of AssetDirector, which Et Futurum brings: all threads share a field there. It is corrected in Et Futurum Chrono. Any mod can hand over a broken file, so the library itself is corrected here.

## What changes

| Class | Before | Now |
| --- | --- | --- |
| `CodecJOrbis.readBytes` | returned nothing, and never said that the sound had ended | says so, once no page of the sound is left in memory |
| `CodecJOrbis.initialize` | failed with a `NullPointerException` after an earlier failure | works again; while the file is missing it is tried after 0.1 s, then half as often each time, up to 25.6 s |
| SuperTiC `TooltipEventHandler` | a `NullPointerException` for a material without an effect (84 in that log, from the search of NEI) | no effect |
| `PatchLog` of the Backhand module | the same line every 5 seconds on some servers (6519 in that log) | written when something else than its number changes |

The sound that comes out of a healthy file is the same, byte for byte. Classes of another shape are left as they are.

Switches: `-Dakashic.soundGuard.disable=true` turns off the first three; `-Dakashic.soundGuard.skip=CodecJOrbis` or `=TooltipEventHandler` leaves one class alone.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.75-SoundGuard/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.74-NoAngelica/!Akashic-ThePatcher-1.1.0-beta.74-NoAngelica.jar' /path/to/new.jar
```

## Gates (`test/check.sh`)

All pass on Java 8 and Java 21:

* the build gives the same bytes twice, and only the listed entries of the JAR differ from beta.74;
* `SoundGate` runs Minecraft's own sound library with a made-up sound card, and a thread that asks what the game asks:

| The file | Original | beta.75 |
| --- | --- | --- |
| is fine | plays | plays |
| fails at the second opening, as in the report | **the game freezes** | plays again after 0.1 s |
| ends in the middle | **the game freezes** | plays |
| fails at the third opening | no long sound any more | plays |
| cannot be read to its end, once | not a gate: millions of log lines | plays |
| is gone | not a gate: no long sound any more | silent, 6 more tries during the test |

* `SoundGate decode`: the original and the changed codec give the same sound, byte for byte;
* `ClassesGate`: the tooltips with and without an effect, classes of another shape, the switches, and the log of Backhand.

## Tried in the game

The pack TEOF 7.9 on Linux with Java 21, single player, for almost three minutes in a world: the sound engine started with the changed codec, both classes were changed, and the game ran without a crash. That computer has no sound card, and the freeze itself was only brought about in the gate. Not tried: Windows, a real sound card, a server with players.
