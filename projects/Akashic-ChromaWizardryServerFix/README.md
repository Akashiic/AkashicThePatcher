# Akashic-ChromaWizardryServerFix

Small **dedicated-server-only** coremod that lets the TEOF server start with **Akashic Chromatic Expansion 1.33.2** and
**Electroblob's Wizardry 1.1.6**. It is separate from ThePatcher (which is client-side); on a client it does nothing.

`dist/Akashic-ChromaWizardryServerFix-1.0.0.jar`, SHA-256 in `dist/SHA256SUMS.txt`. Put it in the server's `mods/`.

## Symptom

Server crash in pre-init (crash report 2026-11-29 22:57, Crucible 1.7.10-staging-67b53034, Java 21):

```
LoaderException: java.lang.NoClassDefFoundError: electroblob/wizardry/entity/construct/EntityForcefield
  at electroblob.wizardry.WizardryRegistry.registerEntities(WizardryRegistry.java:349)
Caused by: MixinApplyError: Mixin [mixins.akashicchroma.late.json:compat.emp.WizardryForcefieldMixin ...] FAILED during APPLY
Caused by: InvalidMixinException: @Shadow field ownerName was not located in the target class
  electroblob.wizardry.entity.construct.EntityForcefield. No refMap loaded.
```

## Cause

Akashic Chromatic Expansion's `AkashicLateMixins` registers `compat.emp.WizardryForcefieldMixin` whenever Wizardry is
loaded, in a `"required": true` config. The mixin shadows `EntityForcefield.ownerName` / `ownerCache`, which
Electroblob's Wizardry 1.1.6 does not have (the server's own log also shows that several other Wizardry classes the addon
targets, `GhostManager`, `PossessionManager`, `DarkLockManager`, `EntityDeathEye`, `ContainerPlayerInventory`, are not in
1.1.6: Mixin only warns about those, but a missing `@Shadow` is fatal).

## Fix

Only the list returned by `AkashicLateMixins.getMixins(Set)` is changed (one call before its `return`): a mixin with a
`@Shadow` field that none of its installed target classes has is left out, with a log line. Such a mixin can never apply.
Every other mixin of the addon is registered as before, in the same order; no class of the addon or of Wizardry is
otherwise changed. With a Wizardry build that has the fields, nothing is left out.

Server log (`logs/fml-server-latest.log`):

```
[AkashicChromaWizardryServerFix]: AkashicLateMixins.getMixins routed through the late mixin filter (1 return(s))
[AkashicChromaWizardryServerFix]: late mixin compat.emp.WizardryForcefieldMixin not registered: @Shadow field(s) [ownerName, ownerCache] not in [electroblob.wizardry.entity.construct.EntityForcefield] (...)
[AkashicChromaWizardryServerFix]: Akashic Chromatic Expansion late mixins: N registered, 1 left out
```

then `Forge Mod Loader has successfully loaded ... mods`. Effect in game: the addon's rule "a Fractured owner's Force
Field is dispelled" is not active (it never was with Wizardry 1.1.6: the mixin could not apply).

Kill-switch: `-Dakashic.chromaWizardryServerFix.disable=true`.

The proper fix is in the addon: write `WizardryForcefieldMixin` against Wizardry 1.1.6 (the owner is
`EntityMagicConstruct.getCaster()` upstream), or stop registering it.

## Build and gates

```
python3 build.py --jdk8 <jdk8 home> --jdk21 <jdk21 home> --libs <dir from tools/ci/fetch_build_libs.sh> --out dist/Akashic-ChromaWizardryServerFix-1.0.0.jar
```

Deterministic double build, then `test/ServerFixGate.java` (`-Xverify:all`) on the real `AkashicLateMixins` of 1.33.2
(and its real `WizardryForcefieldMixin` / `WizardryPlayerInventoryBondMixin`):
dedicated server + Wizardry 1.1.6 shape -> the forcefield mixin is left out, the other entries are the same and in the
same order, a second pass is a no-op; server + a Wizardry with the fields -> unchanged; client -> no transformer,
unchanged; kill-switch -> unchanged. Not yet booted on the real server (Crucible + RetroFuturaBootstrap on Java 21).
