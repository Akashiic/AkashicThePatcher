# Akashic-ThePatcher 1.1.0-beta.65 — VaultEventHandlers

Fixes mods whose event handlers were dead from the second start on: Relics' Shift key first of all. Client only, Java 21 only. It is beta.64 with one rule added to `ClassVault`.

## The bug

Since beta.59 (shipped in TEOF 7.6), holding Shift over a relic does nothing, and its tooltip has no Shift hint. It works on the first start after the pack changes, then stops.

* Relics registers its handlers with GTNHLib's `@EventBusSubscriber`. GTNHLib finds the methods in `EventBusSubTransformer`: as each annotated class goes by, it writes the handlers down in `EventBusUtil.methodsToSubscribe`, usually without changing the class. Later it registers what is on that list.
* `ClassVault` hands out the finished class without running the transformers. The list stays empty and nothing is registered. GTNHLib only logs this with `-Dgtnhlib.debug.eventbus=true`.
* Everything that uses the annotation was hit: Relics, Backhand, Hodgepodge and GTNHLib itself.
* `-Dakashic.classVault.verify=true` cannot see it, because the bytes are the same.

## The fix

A class that carries the annotation is left to the transformers on every start, like the ones beta.59 already leaves out. The vault file belongs to one ThePatcher JAR, so the first start with beta.65 records a new one.

The other transformers of TEOF 7.6 that keep static lists were looked at: they only use them to edit other classes, whose finished bytes are in the vault.

Without this build, `-Dakashic.classVault.disable=true` avoids the bug, at beta.58's start-up time.

## Build

From the repository root, with a Java 21 JDK and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.65-VaultEventHandlers/test/check.sh /path/to/jdk21 /path/to/thepatcher-libs \
  /path/to/thepatcher-libs/lwjgl3ify-3.1.2-forgePatches.jar /path/to/thepatcher-libs/+unimixins-all-1.7.10-0.3.1.jar \
  'releases/v1.1.0-beta.64-MiraiFogLeak/!Akashic-ThePatcher-1.1.0-beta.64-MiraiFogLeak.jar' /path/to/new.jar
```

An optional seventh argument, the pack's GTNHLib JAR, checks that the annotation still has this name.

## Gates (`test/check.sh`)

* Deterministic double build. Exact delta against beta.64: the manifest, `mcmod.info`, the mod class (version) and the `ClassVault` classes.
* `NotedGate`, `-Xverify:all`, Java 21: beta.64 keeps an annotated class (the bug), beta.65 does not, and both keep a plain one.

## Live test (cloud)

PASS in the cloud, OpenJDK 21, lwjgl3ify 3.1.2, Angelica 2.2.57, Xvfb + llvmpipe. TEOF 7.6 MANUAL, single-player: with its own JARs (beta.58 + beta.59, relics-878ad99), holding Shift over a relic opens nothing on a start that reads the vault; with beta.65 it opens the relic screen on such a start (55,274 classes in the vault, 454 transformed). 34-mod client on a local Crucible: with beta.64 it worked on the start that recorded and failed on the next one, twice; with beta.65 it worked on both. Classes left to the transformers there: 51 with beta.64, 113 with beta.65, the 62 @EventBusSubscriber classes. Not tested: Windows, a real GPU, the real server.
