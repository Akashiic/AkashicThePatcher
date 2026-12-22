# Akashic-ThePatcher 1.1.0-beta.58 — FasterStartup2

Second round of start-up fixes for TEOF 7.5 on Java 21, built on beta.57-FasterStartup. Client only, no mod JAR is modified and players set nothing.

* **StartupSampler**: the Sampler mod records the whole start-up and stops every thread about 90 times per second to do so. The recording now ends as soon as the core mods are loaded. The mod and its commands still work. Keep the recording: `-Dakashic.startupSampler.keep=true`.
* **ClassPathIndex**: looking for a class asked each of about 300 JARs in turn, twice per class. An index now says which JAR has it first. `LaunchClassLoader`'s private `URLClassPath` is replaced by a forwarding subclass; if this Java does not have the expected members, nothing changes. Off: `-Dakashic.classPathIndex.disable=true`. Self check against the full search: `-Dakashic.classPathIndex.verify=true`.
* **ClassPrefetch**: one or two threads read class files ahead of the loading thread, using the list of the last start (`cache/akashic-thepatcher/startup-classes-v1.gz`). Classes are still transformed and defined in the same order. Off: `-Dakashic.classPrefetch.disable=true`.
* **GatedTransformer.Rewriter**: RotaryCraft's InterfaceVerifier rewrote every class; it now skips classes that no transformer edited after FML's deobfuscation. Off, with the rest of the scan gate: `-Dakashic.startupScanGate.disable=true`.

## Checked in the cloud (Java 21, Xvfb + llvmpipe)

* Index: a full start and a new world with the self check on, 0 mismatches.
* Rewriter: a test build also ran InterfaceVerifier on every class it skips, for 107,192 classes. One differs: `net.minecraft.util.Direction` keeps 4 max locals instead of 5, which is enough for its code (no VerifyError in the world test).
* Menu with 301 mods, new world entered, no new error messages compared with beta.56 and beta.57.

Not covered yet: Java 8, joining a server, and the automated `test/check.sh` gates the earlier versions have.
