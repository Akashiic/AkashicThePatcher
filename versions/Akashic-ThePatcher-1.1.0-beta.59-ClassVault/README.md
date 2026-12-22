# Akashic-ThePatcher 1.1.0-beta.59 — ClassVault

Third round of start-up work for TEOF 7.5 on Java 21, built on beta.58-FasterStartup2. Client only, no mod JAR is modified and players set nothing.

The start-up sends about 48,000 classes through about 200 class transformers, with the same result every time. **ClassVault** keeps the finished bytes in `cache/akashic-thepatcher/class-vault-v1.bin` (about 210 MB). While the pack stays the same, the next starts take them from there, and a second thread loads about 43,000 of them before the game asks.

## When it is used

* Java 21 or later only. On older versions the class is never loaded and nothing changes.
* The file belongs to one set of mods, libraries, Java version, `-Dakashic.*`/`-Dfml.*`/`-Dmixin.*` options and configuration (`VaultKey`). JARs count by name, size and date, configuration files by content without comment lines (Forge's `.cfg` also without the order of the lines). If anything differs, that start records again at the old speed, and the log names the first differences.
* The first start after installing writes some configuration files, so the configuration is noted when the loading ends.
* A start that uses the file leaves a mark until the loading is over. If the mark is still there, the next start records again.
* If a crash report newer than the file mentions a class error (`VerifyError`, `NoSuchMethodError`...), the file is not used until the pack changes.
* Each class has a CRC32C. A damaged class goes through the transformers as before.

## What is not kept

About 200 classes are transformed on every start:

* classes edited by the pack's own core mods (`STATEFUL`), because other code reads the flags those transformers set;
* classes that refer to names Mixin makes up on each start (`$md$...`, `$Anonymous$...`, synthetic argument classes);
* classes that refer to a class some transformer generated.

Classes from signed JARs are kept, but the original is still read, because Java and Forge look at the signature. Mixin is still asked to pick its configurations at the same moments as before.

The second thread never runs a transformer: it only loads a class once everything the class extends or implements is in the file or already loaded. Otherwise it could wait for a class the game is initialising while the game waits for the class loader.

## Switches

* `-Dakashic.classVault.disable=true`: off.
* `-Dakashic.classVault.preload=false`: no second thread.
* `-Dakashic.classVault.verify=true`: transforms everything as before and writes each difference to `cache/akashic-thepatcher/class-vault-differences`.

## Checked in the cloud (Java 21, Xvfb + llvmpipe, 301 mods)

* Time to menu, same day and machine: beta.58 72 to 75 s, beta.59 60 to 67 s. Alternating: 73.7, 73.7, 73.7 s against 60.6, 62.6, 60.6 s. A start that records: 72 to 83 s; the first one after installing: 110 s, 107 s with beta.58.
* Self check: 47,227 of 48,042 classes identical. 814 differ only in names or ids made up on each start. The last one, `EntityPigZombie`, gets two DragonAPI hooks whose order already varies between starts without the vault.
* New world entered with the vault on, inventory opened: no new kind of error message compared with beta.57 and beta.58, no crash report.
* Failures: a start killed while loading (the next one recorded again), 2 KB of the file overwritten in 40 places (41 classes went through the transformers, menu reached), a changed configuration value (recorded again), a class error in a crash report (not used).

Not covered yet: Windows, joining a server, and the automated `test/check.sh` gates the earlier versions have.
