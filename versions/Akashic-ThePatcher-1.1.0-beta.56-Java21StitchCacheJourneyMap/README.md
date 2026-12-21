# Akashic-ThePatcher 1.1.0-beta.56 — Java21StitchCacheJourneyMap

TEOF 7.4 on Java 21 (Prism or Technic with lwjgl3ify 3.1.2, Angelica 2.2.47) had two problems that ThePatcher can fix without any JVM argument. Players do not need to add launcher parameters.

## 1. Teal blocks with no texture

**Symptom:** every block in the world is a flat teal colour. Items and the GUI look normal. The log shows `StitchLayoutCache HIT ...` followed by `BlocksAtlasBatch fail-open ... reason=out-of-bounds rect=-1,-1`.

**Cause:** AkashicAsyncCompat's stitch layout cache (`cache/akashic-thepatcher/stitch-layout-v1/<fingerprint>.bin`) keeps the block atlas layout of a previous run. A file written by a **Java 8** run still matches the fingerprint under **Java 21**, where Angelica loads its Java 21 stitcher. The cached rectangles are then wrong for that atlas, so the blocks sample the wrong place. The Java 21 stitcher also never yields a layout the cache can save (`Not caching stitch layout: leaf count 0 != holder count N`). On Java 9+ the cache can only cause harm.

**Fix:** `StitchLayoutCache.isEnabled()` now starts with `if (StitchCacheJavaGuard.blocked()) return false;`. `blocked()` is true on Java 9 and newer, so the cache is neither read nor written there. One log line says so. Java 8 keeps the cache exactly as in beta.55. Cache files on disk are not deleted, so a later Java 8 run can still use them.

* The old opt-out `-Dakashic.stitchLayoutCache=false` still turns the cache off on any Java.
* Kill-switch for the new guard: `-Dakashic.stitchCacheJavaGuard.disable=true`. This restores beta.55 behaviour.

## 2. "Connection Lost" when joining a saved world (JourneyMap)

**Symptom:** a new world works, but joining a saved world disconnects the player. The log shows `java.lang.AbstractMethodError: ... journeymap.common.nbt.Jm12NbtOps.getBooleanValue(Ljava/lang/Object;)Lcom/mojang/serialization/DataResult;` in `PlayerData.getPlayer` during the `PlayerLoggedIn` handshake.

**Cause:** GTNHLib 0.12 pulls DataFixerUpper-J8 10.0.21 through FalsePatternLib (`falsepattern/com.github.GTNewHorizons-DataFixerUpper-J8-10.0.21-2-preshadow.jar`). That copy wins over the DFU embedded in JourneyMap 6.0.2. In it, `DynamicOps.getBooleanValue` is abstract, while in the DFU JourneyMap was built against it was a default method. `Jm12NbtOps` never implemented it.

**Fix:** a new LaunchWrapper transformer, `JourneyMapBooleanOpsTransformer`, runs on the client and the server and is registered last, after beta.54's ChromaShadowGuard. When `journeymap.common.nbt.Jm12NbtOps` implements `com.mojang.serialization.DynamicOps` and has no `getBooleanValue`, it adds this method:

```java
public DataResult getBooleanValue(Object in) {
    return (DataResult) JourneyMapBooleanOps.getBooleanValue(this, in);
}
```

The helper does what DFU's old default did, `getNumberValue(in)` and then `byteValue() != 0`. It works through reflection, so it fits both DataResult shapes: JourneyMap's `error(String)` and DFU-J8 10.x's `error(Supplier)`.

* A JourneyMap that already has the method is left untouched.
* On any surprise the original bytes are kept.
* Kill-switch: `-Dakashic.journeyMapBooleanOps.disable=true`.

## Build into ThePatcher

The base is the released beta.55 JAR (SHA-256 `93c302c3…6837`). Five entries change: the manifest, `mcmod.info`, the mod class (version), the loading plugin (one `register` call after ChromaShadowGuard's) and `StitchLayoutCache` (the guard call). Three classes are added under `com/akashic/thepatcher/module/java21/`. Everything else is byte-identical to beta.55. The binary-only edits are made by `tools/PatchBeta56.java` with ASM 9.7 and checked by the ASM BasicVerifier.

From the repository root, with Java 8 and 21 JDKs and the pinned libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.56-Java21StitchCacheJourneyMap/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.55-CreativeTabIconGuard/!Akashic-ThePatcher-1.1.0-beta.55-CreativeTabIconGuard.jar' \
  '/path/to/!Akashic-ThePatcher-1.1.0-beta.56-Java21StitchCacheJourneyMap.jar'
```

## Gates

`test/check.sh` is also run by CI. All of these pass:

* Deterministic double build.
* Exact JAR delta against beta.55. Class major ≤ 52.
* `javap` instruction comparison:
  * The plugin differs only by the added register call, right after ChromaShadowGuard's.
  * `StitchLayoutCache` differs only by the four guard instructions at the start of `isEnabled`.
* Runtime gates, run with `-Xverify:all` on Java 8 and on Java 21. `StitchLayoutCache.isEnabled()`, loaded from the built JAR, returns:
  * Java 8: `true`, and `false` with `-Dakashic.stitchLayoutCache=false`.
  * Java 21: `false`, `true` with the kill-switch, and `false` with the kill-switch plus `-Dakashic.stitchLayoutCache=false`.
* JourneyMap stubs:
  * The unpatched `Jm12NbtOps` stub throws `AbstractMethodError` against a DFU whose `getBooleanValue` is abstract. This reproduces the bug.
  * Once patched, it answers `true` / `false` / error like the old default, with both DataResult shapes.
  * A second pass and the kill-switch leave the bytes unchanged.

## Live test (TEOF 7.4 MANUAL, Java 21, lwjgl3ify 3.1.2, Angelica 2.2.47, Xvfb + Mesa llvmpipe)

The setup used no `-Dakashic.*` argument, the original JourneyMap 6.0.2 JAR, and the stitch cache file from a Java 8 Technic run left in `cache/akashic-thepatcher/stitch-layout-v1` (fingerprint `13621781e244`, the one that produced the teal blocks). The Forge loading screen was left enabled. See the pull request for the result and screenshots.
