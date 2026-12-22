# Akashic-ThePatcher 1.1.0-beta.61 — HologramWatcherGuard

Fixes a client crash near server holograms. Client only. It is beta.60 with one class changed, `HologramFastPath` (beta.43).

## The crash

A server, 2026-12-21, beta.59, TEOF on Java 21:

```
java.lang.ClassCastException: class java.lang.Short cannot be cast to class java.lang.Byte
	at net.minecraft.entity.DataWatcher.func_75683_a          getWatchableObjectByte
	at net.minecraft.entity.Entity.func_70083_f               getFlag
	at net.minecraft.entity.Entity.func_82150_aj              isInvisible
	at Reika.DragonAPI...EntityInvisibilityDeRenderEvent.fire
	at net.minecraft.entity.Entity.func_98034_c               isInvisibleToPlayer
	at com.akashic.hologramfastpath.HologramFastPath.renderLines
```

Every entity keeps its flags (burning, sneaking, invisible...) as a `Byte` in slot 0 of its data watcher. The horse of one hologram line had a `Short` there. When a metadata packet (`S1C`) arrives, the 1.7.10 client stores the value with whatever type the packet has, and the next read of the flags throws. The line renderer reads them every frame, so the game stopped.

**Who sent it is not known.** The mods of TEOF 7.6 were scanned for writes of a `Short` to a data watcher, and none uses the constant slot 0, so the server (a plugin or a mod there) is the likely source. The new log line below will show it.

DragonAPI only appears in the stack because it hooks `isInvisibleToPlayer`. It is not at fault and is not modified (servers check its hash).

## The fix

* **Flags:** checked on every tick and right before a line is drawn. A wrong type is reset to 0 (visible), which is what HolographicDisplays spawns, and the line is drawn as usual. Other mods that read the flags also find them right. Correct flags are never changed, so a hidden line stays hidden.
* **Name, name shown, age:** if one has the wrong type, that line is skipped until the right value arrives. The other lines are drawn.
* **Log:** the first five cases list everything the line had received:
  `Hologram fast path: wrong data type on hologram line <id> (entity flags reset); data: 0=Short:300 1=Short:300 ... 10=String:... 12=Integer:-1700000`

It covers hologram text lines, not other entities. `-Dakashic.hologramFastPath.disable=true` still turns the whole fast path off.

## Build

From the repository root, with Java 8 and 21 JDKs and the libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.61-HologramWatcherGuard/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.60-AngelicaRgb257/!Akashic-ThePatcher-1.1.0-beta.60-AngelicaRgb257.jar' /path/to/new.jar
```

## Gates (`test/check.sh`, also in CI)

* Deterministic double build. Exact delta against beta.60: the manifest, `mcmod.info`, the mod class (version) and `HologramFastPath`.
* `WatcherGate`, `-Xverify:all`, Java 8 and 21. With the class shipped until beta.60 it reproduces the `ClassCastException`. With the new one: a `Short` or `Integer` in the flags, a hidden line, a wrong name and a wrong age (the line comes back when the right value arrives), and 50 repeated bad packets (five log lines).

## Live test (cloud)

PASS in the cloud: TEOF 7.6 MANUAL, OpenJDK 21, lwjgl3ify 3.1.2, Xvfb + llvmpipe, a single-player world with 300 HolographicDisplays-style lines and one of them given a `Short` in slot 0 every 40 ticks. beta.59 crashed on the first bad packet with the reported stack; beta.61 took 8, logged 5, kept drawing the lines, and finished the run without a crash. Not tested: Windows, the real server.

`tools/wrong-type-test/WrongTypeTest.java` is the test mod that sends the bad packet. It is built together with beta.43's `tools/holobench`.
