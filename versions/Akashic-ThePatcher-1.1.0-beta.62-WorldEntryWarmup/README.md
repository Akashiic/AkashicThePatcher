# Akashic-ThePatcher 1.1.0-beta.62: WorldEntryWarmup

Shortens the freeze between the menu's play button and a playable world. Client only. It is beta.61 plus the `worldentry` package.

## Cause

The first world entry of a session loaded about 3,500 classes and 50 textures on the client thread, while NEI built its item list on every core and TC4Tweaks hashed Thaumcraft's item table for over a minute on one more.

## Changes

* **At the menu:** one lowest-priority thread loads (does not initialise) the classes in `assets/akashicthepatcher/world-entry.txt.gz`, and the listed textures one at a time on the client thread. It pauses when a connection or a world opens. Names learned in a session are kept in `cache/akashic-thepatcher/world-entry-v1.txt.gz`.
* **NEI:** item list, tooltips, search and plugin loading use half the cores or fewer, at the lowest priority. The first list build waits up to 8 s, or until a screen with slots opens.
* **TC4Tweaks:** `generateItemHash` only walks the table's ranged keys instead of all of them (68 s to 0.9 s).
* **omniconfig:** its file watcher polls every 50 ms instead of every microsecond.
* **SuperTic:** a repeated tooltip exception is printed once.

NEI's plugins and Thaumcraft's table still start inside the world. Started at the menu, five Thaumcraft recipe handlers vanished from NEI and two spawn eggs from the table.

## Measurements

Cloud, 4 cores, software rendering, TEOF on Java 21, Velocity with a lobby and a modded server. Two runs each, alternated.

| | beta.61 | beta.62 |
|---|---|---|
| Lobby: longest freeze | 5.2 s, 5.1 s | 1.7 s, 1.2 s |
| Lobby: last freeze over 0.7 s ends after the click | 13.6 s, 11.2 s | 2.5 s, 1.9 s |
| Lobby: frames drawn in seconds 1 to 12 | 5, 10 | 113, 121 |
| Modded server: longest freeze | 3.3 s, 1.8 s | 1.2 s, 2.1 s |
| Modded server: frames drawn in seconds 1 to 12 | 28, 48 | 81, 112 |

NEI's list is built later, so FPS dips between about 10 and 20 s in the lobby.

Checked against beta.61: Thaumcraft table (29,153 entries, 6 values differ), NEI item information, handlers and log error kinds. Also: rejoin, a new local world, clicking as soon as the menu opens. Not tested: Windows, a real GPU, the real server.

## Switches

`-Dakashic.worldEntryWarmup.disable=true` (menu part), `-Dakashic.worldEntryWarmup.classes=false`, `-Dakashic.worldEntryWarmup.textures=false`, `-Dakashic.worldEntryLoad.disable=true` (NEI, TC4Tweaks, omniconfig, SuperTic).

## Build

`test/check.sh` builds the JAR twice, compares both, checks the exact delta against beta.61 and runs `EntryGate` on Java 21. Its arguments are in its header.
