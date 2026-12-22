# Akashic-ThePatcher 1.1.0-beta.57 — FasterStartup

Shortens the client start-up of TEOF 7.5 on Java 21. No mod JAR is modified and players set nothing. Nothing here runs on a server.

## 1. StartupScanGate

DragonAPI, RotaryCraft and Inventory Tweaks register seven class transformers that parse **every** class the game loads with ASM's tree API; four of them also write every class back. Each one only changes a few classes.

At the end of `injectData` the list elements in `LaunchClassLoader.transformers` are replaced by `GatedTransformer`, which reads only the constant pool strings and calls the original transformer when the class could match (its annotations, its class or super class name). The last transformer that rewrites every class (`RotaryASMHandler$InterfaceVerifier`) stays ungated, so every class still gets one max stack/locals recomputation. A malformed or unknown class file always goes to the original transformer.

Kill-switch: `-Dakashic.startupScanGate.disable=true`.

## 2. StartupWaitTransformer

Work the client thread waited for, although the result is not needed at that point:

* Reika's donator lists are fetched ahead on daemon threads; `ReikaFileReader.getFileAsLines` takes the result.
* LLibrary's language download, Ars Magica 2's SeventhSanctum, Galacticraft's cape list, Forgotten Relics' update check and DevCapes' config run on a worker thread.
* CustomNPC+ no longer starts the Scala compiler only to find out whether it exists.

Kill-switch: `-Dakashic.startupWait.disable=true`.

## Build

```bash
MAVEN_CENTRAL=https://repo1.maven.org/maven2 bash tools/ci/fetch_build_libs.sh /path/to/libs
python3 versions/Akashic-ThePatcher-1.1.0-beta.57-FasterStartup/build.py --jdk21 /path/to/jdk21 --libs /path/to/libs \
  --base 'releases/v1.1.0-beta.56-Java21StitchCacheJourneyMap/!Akashic-ThePatcher-1.1.0-beta.56-Java21StitchCacheJourneyMap.jar' \
  --out /path/to/beta57.jar
```

## Checked in the cloud (Java 21, Xvfb + llvmpipe)

* A test build also ran the original transformer on every class the gate skipped, for all classes loaded until the menu and for all 113,636 classes in the pack's mod JARs: 982,925 comparisons, 0 differences (max stack/locals and frames ignored).
* Main menu with 301 mods, and a new world created and entered.

Not covered yet: Java 8, and the automated `test/check.sh` gates the earlier versions have.
