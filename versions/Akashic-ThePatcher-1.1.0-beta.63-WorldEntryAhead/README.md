# Akashic-ThePatcher 1.1.0-beta.63: WorldEntryAhead

Shortens the first world entry when the player clicks the play button as soon as the menu opens. Client only. It is beta.62 with the world entry warm-up started earlier. No entry is added to the JAR.

## Cause

beta.62 prepared the first world only while the menu was idle, for about 7 s. A player who clicked sooner met part of the old freeze. The classes of the world entry were also missing from the class vault, so they went through all transformers again on every start.

## Changes

* **Class vault:** on the start that records it, recording goes on until the warm-up has loaded its classes, and the finished file gets about 4,900 more. A game closed before that keeps the vault without them. If a world opens first, they are added 45 s after entering it.
* **Warm-up:** later starts have those classes ready before the menu appears, without running a transformer. The rest loads at the menu and also on the connection screen.
* **Order:** the shipped list now follows the order in which a world first needs the classes, for the first start and an early click.
* **Login:** Java's TLS and cipher classes load at the menu (about 0.45 s on the first use). Nothing is sent.
* **Log:** `World entry times, counted from the end of the menu` says when the login ended, when the world opened and when the first second with 20 frames ended. It tells a slow connection from a slow computer.

## Measurements

Cloud, software rendering, TEOF on Java 21, Velocity with a lobby. The harness clicks 2 to 4 s after the menu opens, in the first world entry of the session.

| | beta.61 | beta.62 | beta.63 |
|---|---|---|---|
| 2 cores: longest freeze | 5.9 s | 1.7 s | 1.4 s, 1.9 s |
| 2 cores: last freeze over 0.7 s ends after the click | 13.8 s | 3.7 s | 3.6 s, 2.8 s |
| 2 cores, first start: longest freeze | not measured | 1.7 s | 1.8 s |
| 2 cores, first start: last freeze over 0.7 s ends | not measured | 2.5 s | 2.9 s |
| 4 cores: longest freeze | 5.0 s | 1.9 s | 1.4 s, 1.7 s |
| 4 cores: last freeze over 0.7 s ends after the click | 10.6 s | 3.1 s | 2.5 s, 2.7 s |

"First start" is the one after the JAR or a mod changes, while the vault records.

The gain over beta.61 is large. The one over beta.62 is within the variation between runs: what is left is mostly code that runs for the first time on the client thread, not class loading.

Checked against beta.61: Thaumcraft table, NEI item information and handlers, log warnings. `-Dakashic.classVault.verify=true` found 858 of 52,874 kept classes different from fresh ones, only in names made up at each start (and `EntityPigZombie`'s hook order, random before the vault too). Also: rejoin, the modded server, a new local world. Not tested: Windows, a real GPU, the real server.

## Switches

The ones of beta.62: `-Dakashic.worldEntryWarmup.disable=true`, `-Dakashic.worldEntryWarmup.classes=false`, `-Dakashic.worldEntryWarmup.textures=false`. `-Dakashic.classVault.disable=true` turns the vault off.

## Build

`test/check.sh` builds the JAR twice, compares both, checks the exact delta against beta.62 and runs beta.62's `EntryGate` on Java 21. Its arguments are in its header.
