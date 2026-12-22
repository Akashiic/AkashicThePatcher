# Akashic-ThePatcher 1.1.0-beta.60 — AngelicaRgb257

TEOF 7.6 runs Angelica 2.2.57 on Java 21. Two text features of ThePatcher silently stopped working with it.

## 1. RGB colours drawn as the 16 legacy colours

**Symptom:** `§x§R§R§G§G§B§B`, `&#RRGGBB` and JSON `"color":"#RRGGBB"` are all drawn with the nearest legacy colour, in chat, the tab list, tooltips and holograms. The log shows `RGB text: native Angelica font/RGB path unavailable (or display-list path); using 16-color fallback`.

**Cause:** before it hands RGB text to Angelica, `RgbFontBridge` asks for the current display list mode through `GLStateManager.getListMode()`. In Angelica 2.2.57 that method is in `GLSMDraws` (and `DisplayListManager`). The lookup failed and the bridge used its fallback for all text.

**Fix:** the bridge looks for a static `int getListMode()` in `GLStateManager`, then `GLSMDraws`, then `DisplayListManager`. Older Angelica versions resolve to the same method as before.

## 2. Struck-through spaces are invisible

**Symptom:** the separator lines of the tab list header and footer (`§m` over spaces) are missing. The log shows `Angelica whitespace decoration fix skipped: unsupported drawString fingerprint 6c03…`.

**Fix:** `AngelicaDecorationPostProcessor` has the profile of 2.2.57's `drawString` (locals 12, 46 and 49, as in 2.2.40).

## Build

The base is the beta.59-ClassVault JAR that TEOF 7.6 ships, kept in `base/` (SHA-256 `112aad25…0826`). beta.57, beta.58 and beta.59 were never recorded in this repository. Seven entries change: the manifest, `mcmod.info`, the mod class (version) and the four classes of the two sources in `src/`. Those sources were decompiled from beta.59 with Vineflower and then edited, because the originals are not recorded.

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.60-AngelicaRgb257/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs /path/to/new.jar
```

## Gates

`test/check.sh`, also run by CI: deterministic build, exact JAR delta, where the real Angelica 2.2.57 keeps `getListMode()`, and with `-Xverify:all` on Java 8 and 21:

* `RgbModeGate`: beta.59 lowers RGB on a 2.2.57-shaped Angelica (the bug); beta.60 keeps it, and still lowers it while a display list is compiled or when Angelica's RGB option is off.
* beta.44's `DecorationGate` and `PlacementGate` on the real 2.2.57 and 2.2.40 `BatchingFontRenderer`.

## Live test (TEOF 7.6 MANUAL, Java 21, lwjgl3ify 3.1.2, Angelica 2.2.57, Xvfb + Mesa llvmpipe)

With beta.59, every RGB form was drawn in 16 colours and the struck-through spaces were missing. With this fix, all forms are drawn in RGB and the lines are visible. Connected through a local Velocity to a local copy of the lobby, chat, tab list, item name and lore and holograms are in RGB. A test on a player's PC is pending.

Remove older ThePatcher JARs from `mods/`: TEOF 7.6 ships beta.58 and beta.59 together.
