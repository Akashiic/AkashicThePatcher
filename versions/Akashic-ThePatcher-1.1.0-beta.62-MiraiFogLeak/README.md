# Akashic-ThePatcher 1.1.0-beta.62 — MiraiFogLeak

**Release candidate, not released yet.** Fixes the HUD painted in the fog colour above the clouds and in the End. Client only. It is beta.61 plus one transformer.

## The bug

TEOF 7.6: above the clouds the HUD (hearts, food, hotbar, items) is washed out in grey-blue. In the End it goes dark. Angelica is not at fault.

* Akashic: Horizons of The Mirai (the pack's Distant Horizons fork) calls `RenderHelper.enableFog()` at the start of every `EntityRenderer.setupFog`. It turns `GL_FOG` on, even with Distant Horizons' rendering disabled, which is the pack's default. The call exists to undo Mirai's own `disableFogDuringSetup()`.
* With the camera above the clouds, the clouds are the last thing vanilla draws: `renderCloudsCheck` ends with `glDisable(GL_FOG)` and then `setupFog(1)`. Vanilla only sets fog values there. With Mirai the fog comes back on, and nothing turns it off before the HUD.
* Below the clouds, `renderWorld` turns the fog off later, which hides the bug. In the End the clouds are at y = 8, so the player is nearly always above them.

## The fix

`MiraiFogLeakTransformer` makes `enableFog()` start with `if (!MixinVanillaFogCommon.cancelFog()) return;`, the condition `disableFogDuringSetup()` already uses. When Mirai does not hide the vanilla fog, vanilla's own on/off is left alone. When it does, nothing changes.

* It only edits the exact shape of Mirai 1.0-BETA. A Mirai that fixes this itself is left alone (`Mirai fog leak fix not applied: ...`).
* Log: `Mirai fog leak fix applied: the fog no longer stays on for the HUD above the clouds.`
* Kill-switch: `-Dakashic.miraiFogLeak.disable=true`.

The same one-line change in Mirai's `RenderHelper.enableFog()` would fix it at the source.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.62-MiraiFogLeak/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.61-HologramWatcherGuard/!Akashic-ThePatcher-1.1.0-beta.61-HologramWatcherGuard.jar' /path/to/new.jar
```

An optional sixth argument, the Mirai JAR of the pack, also checks its real `RenderHelper`.

## Gates (`test/check.sh`)

* Deterministic double build. Exact delta against beta.61: the manifest, `mcmod.info`, the mod class (version) and the loading plugin (one register call) change; `MiraiFogLeakTransformer` is added.
* `FogLeakGate`, `-Xverify:all`, Java 8 and 21: reproduces the leak with Mirai's original methods, passes with the fix, and gives the same result as before when Distant Horizons hides the vanilla fog. Kill-switch and second pass covered.

## Live test (cloud)

PASS in the cloud: TEOF 7.6 MANUAL, OpenJDK 21, lwjgl3ify 3.1.2, Angelica 2.2.57, Xvfb + llvmpipe, single-player, the same JAR in two clients. With the kill-switch, `GL_FOG` was on when the HUD started at y = 160 and in the End, and the HUD was painted in the fog colour (grey-blue; invisible on black in the End). With the fix it was off and the HUD was drawn normally in both places. At y = 80 the fog was off in both clients. The inventory screen looked the same in both. Not tested: Windows, a real GPU, a server, Distant Horizons' rendering enabled, shaders.
