# Akashic-ThePatcher 1.1.0-beta.70 — ShorterStalls

Removes the freezes, and some of the small repeated work, that a player's own recording showed in a heavy base with beta.68. It is beta.69 plus one transformer.

## What changes

* **New sounds** (`SoundOpens`). The first time a sound plays, its file is read and decoded. The sound library does that in its own thread, but holds its lock meanwhile, and the game needs the lock on every tick. Dynamic Surroundings goes further: after each sound it runs the queue of the library on the game's thread, so the game itself did the decoding. Now the thread of the library decodes without the lock. Only the commands of that sound wait, in their order; the other sounds go on.
  * Dynamic Surroundings also took away the second that the game gives a sound to start, so a sound that is not playing one tick later is thrown away. A sound that waits to be played now counts as playing.
  * The library plays at the end of a run of its queue, so "play, stop" in one run would play what was stopped. Each play ends its run, as it did before.
* **Elements of an item** (`RecipeIndex`). ChromatiCraft works out the elements of an item from its recipes, and those of each ingredient from theirs. For each one it went through every recipe of the pack, and DragonAPI made the whole list of the furnace again. The recipes are now sorted by what they make, for one second at a time. ChromatiCraft gets the same recipes in the same order.
* **Fields of IndustrialCraft 2** (`FieldLookups`). Each update of a machine looked its fields up by name, with an exception for each class that does not have it. The answer is kept.
* **Nearest pylon** (`NearestPylons`). ChromatiCraft's HUD searched every known pylon of every dimension, for 16 colors, on every frame. The answer is kept while the player cannot have come closer to another one, for a second at most.
* **Ender pillars of Extra Utilities** (`PillarScans`). On the client, a pillar that is not at work no longer goes through the machines around it.

**A correction to beta.68:** its notes say that the sound thread reads the sound files. `SoundReads` did move the reading out of the start of a sound, but the queue run of Dynamic Surroundings brought it back to the game's thread. It is true from this version on.

Kill-switches: `-Dakashic.stalls.disable=true` (all), `-Dakashic.stalls.skip=SoundSystem,...` (simple class names), or one by one: `akashic.soundOpens.disable`, `akashic.recipeIndex.disable`, `akashic.fieldLookups.disable`, `akashic.nearestPylons.disable`, `akashic.pillarScans.disable`.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.70-ShorterStalls/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.69-RestoredFaces/!Akashic-ThePatcher-1.1.0-beta.69-RestoredFaces.jar' /path/to/new.jar
```

`tools/PatchBeta70.java` edits the loading plugin of this JAR.

## Gates (`test/check.sh`)

* Deterministic double build. Exact delta against beta.69: the manifest, `mcmod.info`, the mod class (version) and the loading plugin change; only classes of `module/stalls` are added.
* `ShorterStallsGate`, `-Xverify:all`, Java 8 and 21:
  * the real sound library of the game and the class of the game on top of it, with a sound card that does nothing and a codec that takes 150 ms: the game waits under 75 ms, every sound arrives once and in order, a broken file does not stop the others, a known sound does not wait for a new one, and one that was stopped stays stopped. The game's rule of throwing away what is not playing is applied after each sound.
  * 600 random recipes of each kind: the same answers in the same order with and without the change, also after a recipe is added or changed.
  * fields, nearest pylon (24,000 questions on random walks, pylons coming and going) and pillars: the same answers as the original.
  * a class with another shape comes back untouched.

The searches of the mods are copied into fixtures, because the mods cannot be downloaded by the CI.

## Live test (cloud)

Whole pack (TEOF 7.6), OpenJDK 21, single-player, no graphics card. On and off inside one game.

| | Before | After |
| --- | --- | --- |
| 200 new sounds, one per tick: time the game waited (3 runs each) | 2.0 to 2.2 s | 0.04 to 0.05 s |
| the longest wait for one sound | 158 to 166 ms | 3 to 4 ms |
| how many of the 189 that can be followed were playing 6 ticks later | 154 to 157 | 155 to 157 |
| elements of 1,000 items, nothing remembered | 3.5 to 3.8 s | 0.2 to 0.5 s |
| the slowest of those items | 443 to 474 ms | 24 to 66 ms |
| one field lookup of IndustrialCraft 2 | 5.4 µs | 0.2 µs |
| HUD with about 16,000 known pylons, per frame | 3.04 ms | 2.32 ms |

With 640 known pylons the HUD shows no difference. The elements of a few items (1 to 15 in 1,000) change from run to run also without the change, because the list of the furnace has no fixed order; 8 runs with it and 8 without it differ among themselves by the same amount. The pillars were not measured in the game.

Not tried: Windows, a real sound card, the base where the freezes were recorded.
