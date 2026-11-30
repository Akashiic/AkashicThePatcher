# beta.54 - ChromaShadowGuard - 2026-11-30

`!Akashic-ThePatcher-1.1.0-beta.54-ChromaShadowGuard.jar`, SHA-256
`d25e414fd3f439027059cf86e20a31be24f70e53a053e7efdebda227b1d3958a`, 431646 B, 197 entries. Base: beta.53
(`17ab2fac...`). Built and gated by `tools/beta54-build.py` (report: `reports/final-build-audit.json`).

## Problem

A TEOF client crashed in pre-init (crash report of 2026-11-29 22:19, beta.53 installed, Electroblob's Wizardry 1.1.6,
Akashic Chromatic Expansion 1.33.2):

```
LoaderException: java.lang.NoClassDefFoundError: electroblob/wizardry/entity/construct/EntityForcefield
  at electroblob.wizardry.WizardryRegistry.registerEntities(WizardryRegistry.java:349)
Caused by: MixinApplyError: Mixin [mixins.akashicchroma.late.json:compat.emp.WizardryForcefieldMixin from mod (unknown)]
  ... FAILED during APPLY
Caused by: InvalidMixinException: @Shadow field ownerName was not located in the target class
  electroblob.wizardry.entity.construct.EntityForcefield. No refMap loaded.
```

Cause, read in the addon's source (`praioq/AkashicChromaticExpansion`, 1.33.2, `21f215e`):

* `AkashicLateMixins` adds `compat.emp.WizardryForcefieldMixin` whenever `wizardry` is loaded, in a config with
  `"required": true`.
* The mixin (its own comment: "versão do servidor") shadows `private String ownerName` and
  `private EntityLivingBase ownerCache` of `EntityForcefield`: fields of the **server's** Wizardry build. Upstream's
  1.7.10 `EntityForcefield` keeps its owner in `EntityMagicConstruct` and has neither field, and the client's 1.1.6 has
  no `ownerName` either (the crash). A missing `@Shadow` is fatal for the mixin, the required config fails, and the class
  `EntityForcefield` cannot be defined.
* The mixin's logic is server-side only (`if (w.isRemote) return;`), so on a client it does nothing useful anyway.

The client's Wizardry JAR could not be read from this session (the pack's release assets were not reachable), so the
fix does not assume which fields it has: it reads the installed class at load time.

## Fix

`ChromaShadowGuardTransformer` (client only, registered last, after beta.53's `NeoStatesWaterPassTransformer`,
`@MixinSafeTransformer` so UniMixins' Mixingasm lets it see mixin classes, beta.39's lesson).

Armed once, when `mixins.akashicchroma.late.json` is on the class path (else it logs why and changes nothing).

| Target | Edit |
|---|---|
| every mixin class of `br.com.redeakashic.chromaabilities.mixin` (as Mixin reads it) | A `@Shadow` field that **none** of the mixin's targets has (target classes read unchanged from the installed jars) stops being a shadow: it becomes the mixin's own private, non-final field `akashicpatcher$<name>` (annotations `@Shadow`/`@Final`/`@Mutable` removed), and every `GETFIELD`/`PUTFIELD` of it in the mixin is renamed with it. Everything else (shadows that resolve, injectors, methods, class annotations) is unchanged. |

For `WizardryForcefieldMixin` on the client: `ownerName` and `ownerCache` become own fields that stay `null`, so
`akashic$update` finds no owner and returns (the server-only rule does nothing on the client, as before the crash);
`isProtecting` is untouched (an `@Inject` with the config's default `require` 0: if the client's class has no such method
it is skipped by Mixin with a warning, not an error). With the server's Wizardry the fields are found and nothing is
touched.

The guard is generic on purpose: any other mixin of the addon written against a server build with a field the client
lacks is handled the same way, instead of crashing the next time.

Fails closed per field (left as it is, and a warning logged once per class): no target class readable (Mixin skips such
targets itself), the field is in some targets but not in others, a target has a field of that name with another type,
the field is static. Every edited method passes the ASM `BasicVerifier`; a second pass changes nothing. Kill-switch
`-Dakashic.chromaShadowGuard.disable=true` (then the original crash comes back with the client's Wizardry).

## Offline gates (all PASS, `reports/final-build-audit.json`)

* **Build:** deterministic double build. 4 entries changed (plugin, mod class, manifest, `mcmod.info`), 1 class added,
  192 entries byte-identical to beta.53. Class major <= 52.
* **Plugin:** only `getASMTransformerClass` differs.
* **Registration on the JVM verifier:** client = beta.53's list + `ChromaShadowGuardTransformer` last; server =
  beta.53's list.
* **Mixingasm:** trusted with the real `+unimixins-all-1.7.10-0.3.1.jar`; without UniMixins the class still loads.
* **`ChromaShadowGuardGate`** (`-Xverify:all`), on the **real Akashic Chromatic Expansion 1.33.2 mixin sources**
  (`WizardryForcefieldMixin`, `WizardryPlayerInventoryBondMixin`, compiled with `-proc:none` against the real UniMixins
  annotations and SRG stubs) and Wizardry shapes:
  * upstream 1.7.10 `EntityForcefield` shape (no owner fields): `ownerName`, `ownerCache` become own fields, 3 accesses
    renamed, no shadow left unresolved, methods/annotations unchanged, second pass no-op, the class passes the JVM
    verifier.
  * a `ContainerPlayerInventory` without `target`: the `@Shadow @Final` field becomes an own non-final field.
  * `ownerName` with another type in the target: left alone (logged), `ownerCache` still handled.
  * Untouched (same bytes): the server's shape (fields present), the bond mixin when its field exists, the kill-switch,
    no addon mixin config, beta.53.

## Not yet seen

A real client boot with this JAR. The fix runs on the same path as beta.53's (Mixin reading a mixin class through a
transformer Mixingasm trusts), which beta.53's real-client run confirmed.

## Acceptance gate in the pack

`logs/fml-client-latest.log` / `latest.log`:
* `Chroma mixin shadow guard armed (Akashic Chromatic Expansion present).`
* `Chroma mixin shadow guard applied: br.com.redeakashic.chromaabilities.mixin.compat.emp.WizardryForcefieldMixin (ownerName, ownerCache not in electroblob.wizardry.entity.construct.EntityForcefield; now own empty field(s), 3 access(es)).`
  (the field list is whatever the installed Wizardry lacks; `ownerName` must be in it)
* `Forge Mod Loader has successfully loaded N mods`, no `InvalidMixinException` / `MixinApplyError` for
  `mixins.akashicchroma.late.json`.
* Any `Chroma mixin shadow guard skipped ...` line names a field the guard did not handle; read it before shipping.

Rollback: beta.53 with Akashic Chromatic Expansion removed from the client, or `-Dakashic.chromaShadowGuard.disable=true`
(only useful once the addon is fixed).

## Proper fix (in the addon)

In `AkashicChromaticExpansion`, `WizardryForcefieldMixin` should not shadow fields that only the server's Wizardry has:
register it only on the dedicated server (`FMLLaunchHandler.side().isServer()` in `AkashicLateMixins`), or read the
owner through a method both builds have. With that, this guard has nothing to do and logs nothing but `armed`.

## Correction (2026-11-30, after the server crash report)

The server crashed the same way (crash report 2026-11-29 22:57, Crucible): its Electroblob's Wizardry is the same
`Electroblob's Wizardry - 1.1.6 - MC 1.7.10.jar`, without `ownerName`/`ownerCache` (its log also shows that
`GhostManager`, `PossessionManager`, `DarkLockManager`, `EntityDeathEye` and `ContainerPlayerInventory`, targets of other
mixins of the addon, are not in 1.1.6). So the mixin was not written against "the server's Wizardry" but against another
Wizardry build that neither side has; "the server's shape" above means a Wizardry with those fields. The server needs
its own fix: `projects/Akashic-ChromaWizardryServerFix` (server-only coremod, leaves that mixin out of the addon's late
mixin list). Nothing in this JAR changes.
