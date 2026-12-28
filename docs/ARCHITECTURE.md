# Architecture (as of 1.1.0-beta.35)

Facts below come from scanning the beta.35 JAR (`data/` + `analysis-tools/`) and from checkpoints. Where something is inference it says so.

## 1. What the JAR is

One file, `!Akashic-ThePatcher-<version>.jar` (the leading `!` makes it sort first in `mods/`). 159 entries, Java 8 bytecode (class major <= 52). It is simultaneously:

* a **Forge coremod** - `MANIFEST.MF`: `FMLCorePlugin: com.akashic.thepatcher.core.AkashicThePatcherLoadingPlugin`, which registers LaunchWrapper class transformers;
* a **Mixin provider config** - `TweakClass: ...MixinTweaker` (UniMixins) and `MixinConfigs: mixins.akashicasynccompat.json` (+ a refmap);
* a normal **mod** (`mcmod.info`, main class `AkashicThePatcherMod`) for lifecycle hooks and logging.

All patching is **client-side**; nothing here is needed on the server.

## 2. Two code families

| Family | Packages | Origin | Source in this repo |
|---|---|---|---|
| **Core bundle** | `com.akashic.thepatcher.*` (modules `rgb` 20 classes, `network` 14, `startupaudit` 14, `sampler` 7, `dimdoors` 6, ...) and `com.akashic.forbiddenbackhand`, `forbiddenhologram` | beta.3 and the overlay chain | **binary only** (except beta.4's overlay workspace, beta.34 startup-audit/forestry/windowguard sources, and the beta.35 decompiled Backhand transformer) |
| **AsyncCompat** | `dev.akashic.asynciconcompat.*`, `mixins.akashicasynccompat.json` | merged in beta.11; extended alpha.2.3 -> 2.15 | **full Gradle projects** in `projects/` |

Source coverage of the beta.34 jar: 30 of 104 top-level classes have sources on disk (details: `data/source-coverage-beta34.txt`).

## 3. Module map

**Bundle modules** (master switch `module.<name>` in `config/akashic-thepatcher.properties`, default on):
`botaniaCache`, `industrialUpgradeOreDictGuard`, `industrialUpgradeDraconicCompat`, `samplerHudGuard`, `handoff`, `backhand`, `dimDoorsClientSync` (beta.4 used `dimDoorsClientSyncGuard`), `hologram`, `rgbTextBackport`, `rgbJsonStyles`, `mekanismCreativeGuard`, `legacyRegister`, `baubles`, `necroTempusBossbar`; plus `disableBundledModuleWhenLegacyJarPresent` and `verboseSummary`.

**Startup / rendering modules** (system properties; defaults in brackets):

| Property | Purpose | Introduced |
|---|---|---|
| `akashic.asyncItemIcons` [false] | run `Item.registerIcons` on worker threads (opt-in) | beta.11 (default flipped in beta.34) |
| `akashic.stitchLayoutCache` [true] | persistent Stitcher geometry cache | beta.13 |
| `akashic.itemsAtlasBatch` [true] | batch the items atlas GL upload | beta.18 |
| `akashic.itemsAtlasBatch.guard` [true] | items batch: stay off with Angelica's `AtlasAssembler`, skip a flush with nothing cancelled | beta.40 |
| `akashic.dragonApiResourcePack.disable` [false] | DragonAPI: stop skipping resource packs that are not `AbstractResourcePack` | beta.41 |
| `akashic.crashRecoveryBridge.disable` [false] | CoreTweaks crash recovery: stop resetting Angelica/Iris render state | beta.41 |
| `akashic.crashRecoveryBridge.angelicaReset` [true] | CoreTweaks crash recovery: also run Angelica's `RenderRecovery.resetAfterCrash()` | beta.41 |
| `akashic.miraiShaderBridge.disable` [false] | Mirai x Angelica shaders: stop pointing Angelica's DH probe at Mirai's coremod and drawing the deferred translucent LODs | beta.42 |
| `akashic.miraiFogLeak.disable` [false] | stop fixing Mirai's `RenderHelper.enableFog()`, which leaves the fog on for the HUD above the clouds | beta.64 |
| `akashic.occlusionCulling.disable` [false] | draw entities and block entities behind solid blocks again | beta.66 |
| `akashic.occlusionCulling.blockEntities.disable` [false] | the same, block entities only | beta.66 |
| `akashic.lazyTextureAnimation.disable` [false] | count the frames of every animated sprite each tick, drawn or not | beta.66 |
| `akashic.particleMove.disable` [false] | full collision search for every particle | beta.66 |
| `akashic.dimensionSwitch.disable` [false] | all the changes of beta.67 to the dimension switch off | beta.67 |
| `akashic.chunkSweep.disable` [false] | count the blocks and heights of an arriving chunk block by block again | beta.67 |
| `akashic.chunkPacing.disable` [false] | apply all the chunks that piled up during a switch in one frame | beta.67 |
| `akashic.loadingScreenCache.disable` [false] | decode the images of the loading screen on every switch | beta.67 |
| `akashic.distantTerrainLimit.disable` [false] | Mirai builds distant terrain with all its threads right after a switch | beta.67 |
| `akashic.mapWrites.disable` [false] | FTB Chunks: the game thread waits for its turn to write a map file | beta.67 |
| `akashic.mapSettings.disable` [false] | JourneyMap reads its settings files again on every switch | beta.67 |
| `akashic.fastImageRead.disable` [false] | Akashic Leveza reads big textures pixel by pixel | beta.67 |
| `akashic.oldWorlds.disable` [false] | keep the chunks of the client worlds left behind | beta.67 |
| `akashic.timeCommandCheck.disable` [false] | Galacticraft walks the call stack to see whether `/time` set the time | beta.67 |
| `akashic.frameCost.disable` [false] | all the class edits of beta.68 off (`akashic.frameCost.skip` takes a list of simple class names) | beta.68 |
| `akashic.eventLanes.disable` [false] | post Forge events through the shared loop again | beta.68 |
| `akashic.minimapBatch.disable` [false] | JourneyMap: three draws per creature on the minimap | beta.68 |
| `akashic.modelParts.disable` [false] | Forge OBJ models: send the vertices of `renderPart` and `renderOnly` on every frame | beta.68 |
| `akashic.mirrorFrame.disable` [false] | Witching Gadgets: draw the frame of the mirror cube by cube | beta.68 |
| `akashic.lightMarks.disable` [false] | ArchaicFix: ask for a section again for every block whose light changed | beta.68 |
| `akashic.magnetScan.disable` [false] | Industrial Upgrade: a magnet looks for another one position by position | beta.68 |
| `akashic.rendererBatches.disable` [false] | DragonAPI: call the renderers outside the batches of Angelica | beta.68 |
| `akashic.textureNames.disable` [false] | DragonAPI: bind its textures without telling Angelica which one | beta.68 |
| `akashic.pipeContents.disable` [false] | Mekanism: put the contents of each cable and pipe together again on every frame | beta.68 |
| `akashic.cubeFaces.disable` [false] | ChromatiCraft: draw the small cubes of the altars face by face | beta.68 |
| `akashic.herdChecks.disable` [false] | Fossils: every dinosaur searches for plants and for its kind on every tick | beta.68 |
| `akashic.soundReads.disable` [false] | Dynamic Surroundings: read the file of a sound on the game thread | beta.68 |
| `akashic.vertexWriters.disable` [false] | GTNHLib: copy each vertex attribute through an interface call | beta.68 |
| `akashic.threadPriorities.disable` [false] | leave the priorities of the game threads as they are | beta.68 |
| `akashic.profiler.disable` [false] | no `/depurador` command | beta.68 |
| `akashic.drawStates.disable` [false] | Angelica: leave the saves of its queued draws open, and the side of the faces as each renderer leaves it | beta.69 |
| `akashic.stalls.disable` [false] | all the class edits of beta.70 off (`akashic.stalls.skip` takes a list of simple class names) | beta.70 |
| `akashic.soundOpens.disable` [false] | decode a new sound under the lock of the sound library | beta.70 |
| `akashic.recipeIndex.disable` [false] | ChromatiCraft: go through every recipe for each ingredient | beta.70 |
| `akashic.fieldLookups.disable` [false] | IndustrialCraft 2: look the fields of a machine up on every update | beta.70 |
| `akashic.nearestPylons.disable` [false] | ChromatiCraft: search the nearest pylon of each color on every frame | beta.70 |
| `akashic.pillarScans.disable` [false] | Extra Utilities: on the client, every ender pillar searches the machines around it | beta.70 |
| `akashic.steady.disable` [false] | all of `module/steady` off (`akashic.steady.skip` takes a list of simple class names) | beta.71 |
| `akashic.tickPacing.disable` [false] | run every late tick in one frame, up to 10 | beta.71 |
| `akashic.packetPacing.disable` [false] | only the chunks wait for the next frame, as in beta.67 | beta.71 |
| `akashic.taskPacing.disable` [false] | run every task that other threads left in one frame | beta.71 |
| `akashic.recipeLooks.disable` [false] | ask every crafting recipe on each look | beta.71 |
| `akashic.webLookups.disable` [false] | Wireless Crafting Terminal, Salis Arcana, CustomNPC+: ask web sites on the game's thread | beta.71 |
| `akashic.shaderVariants.disable` [false] | make Angelica's programs when they are first drawn | beta.71 |
| `akashic.worldNoise.disable` [false] | DragonAPI: a new noise generator for each question | beta.71 |
| `akashic.particleSweep.disable` [false] | take each dead particle out of its list by itself | beta.71 |
| `akashic.packetEnds.disable` [false] | IndustrialCraft 2: a full exception at the end of each machine in a packet | beta.71 |
| `akashic.noOwner.disable` [false] | read the empty owner of an untamed animal as an id | beta.71 |
| `akashic.sameRules.disable` [false] | read a game rule again when it is set to what it is | beta.71 |
| `akashic.screenCameras.disable` [false] | RotaryCraft: the camera screen asks for every block up to 64 away, every 8 ticks | beta.71 |
| `akashic.astralBarriers.disable` [false] | Ars Magica 2: each teleport of an enderman asks for 68,921 blocks | beta.71 |
| `akashic.playersStay.disable` [false] | a player that is still listed in an unloaded chunk leaves the world with it | beta.71 |
| `akashic.quietThreads.disable` [false] | all of `module/threads` off (`akashic.quietThreads.skip` takes a list of simple class names) | beta.71 |
| `akashic.trims.disable` [false] | all of `module/trims` off (`akashic.trims.skip` takes a list of simple class names) | beta.72 |
| `akashic.crowds.disable` [false] | all of `module/crowds` off (`akashic.crowds.skip` takes a list of simple class names) | beta.72 |
| `akashic.safeRenderers.disable` [false] | mod blocks are built on the main thread again (`akashic.safeRenderers.skip` takes mod names of its table or simple class names) | beta.72 |
| `akashic.voice.disable` [false] | `module/voice` off: older versions of AkashicVoiceChat ask for a microphone every 3 seconds again | beta.73 |
| `akashic.soundGuard.disable` [false] | `module/soundguard` off: a sound file that cannot be opened may freeze the game again | beta.75 |
| `akashic.soundGuard.skip` [empty] | `CodecJOrbis` or `TooltipEventHandler`, comma separated: these classes stay as they are | beta.75 |
| `akashic.angelicaShaderPackFolders.disable` [false] | Angelica: stop stripping the trailing `/` of `world0/` folder names in `.zip` shader packs (Java 8) | beta.42 |
| `akashic.hologramFastPath.disable` [false] | HolographicDisplays-style holograms: stop freezing the carriers (horse/item/slime on a wither skull) and drawing their text in one pass | beta.43 |
| `akashic.hologramFastPath.range` [unset] | hologram text range in blocks measured from the line (unset: the vanilla 1.7 rule, viewer within 64 blocks of the horse) | beta.43 |
| `akashic.agricraftIrrigation.disable` [false] | AgriCraft: keep the client config's "Disable Irrigation" instead of always registering the irrigation blocks | beta.45 |
| `akashic.thaumcraftRecipeIndex.disable` [false] | Thaumcraft: hand `generateTagsFromCraftingRecipes` the whole recipe list again instead of the list filtered by output item | beta.50 |
| `akashic.elnRecipeCheckIndex.disable` [false] | Eln: run `recipeExists` (full scan) for every `checkRecipe` item instead of the output/ore-id index | beta.50 |
| `akashic.recipeIndex.verify` [false] | diagnostics: check every recipe-index answer against a full scan (slow) | beta.50 |
| `akashic.heldItemCull.disable` [false] | client: cull entities by their own box again, also when they hold an item with a custom hand renderer (3D rods vanish at the edge of the view) | beta.52 |
| `akashic.heldItemCull.margin` [3] | blocks added on every side of the culling box of an entity holding such an item (0 or invalid: off; at most 16) | beta.52 |
| `akashic.neoStatesWaterPass.disable` [false] | client: leave Neo States' water-pass mixin required and DragonAPI's hook untouched (without Angelica the client stops in pre-init again) | beta.53 |
| `akashic.chromaShadowGuard.disable` [false] | client: leave Akashic Chromatic Expansion's mixins as they are (with the client's Electroblob's Wizardry 1.1.6 the client stops in pre-init again: `@Shadow field ownerName was not located`) | beta.54 |
| `akashic.geckoAnimationCopy.disable` [false] | GeckoLib 1.0.4: keep `Animation.copy`'s serialization deep copy (paid at every loop of every looping animation) instead of the field copy | beta.51 |
| `akashic.iconCrossDeps.disable` [false] | hybrid icon loader: stop running the 28 listed block classes that read another block's icon while registering (and their subclasses) on the client thread | beta.49 |
| `akashic.backhandProxyReturn.disable` [false] | Backhand: stop accepting a mod list captured since the previous JoinGame as the proof for the next one (the return from a vanilla lobby behind the proxy ends in TRANSITION again, offhand blocked) | beta.48 |
| `akashic.baublesExpandedApi.disable` [false] | Baubles Expanded: do not add 2.2.26's default `onSlotContentsChanged` to an older embedded `IBaubleExpanded` copy (both sides) | beta.47 |
| `akashic.angelicaGlLookup.disable` [false] | AkashicBackpackCompat: do not resolve GL methods that Angelica 2.2.40 moved out of `GLStateManager` in their new class | beta.47 |
| `akashic.projectorSlotGuard.disable` [false] | Immersive Petroleum: keep the original `VIEWS[currentItem]` lookup of the projector HUD (crashes with Backhand's offhand slot 36) | beta.46 |
| `akashic.chromaPlayerApiPreload.disable` [false] | ChromatiCraft x PlayerAPI: stop holding back `ENTITYPUSHOUT` from Mixin's `EntityPlayerSP` pre-read (Et Futurum elytra) | beta.42 (standalone jar 1.0.0 before) |
| `akashic.blocksAtlasBatch` [true] | batch the blocks atlas GL upload | beta.30 |
| `akashic.forceOpaqueTerrainBlendOff` [true] | force `GL_BLEND` off on opaque terrain | beta.25 |
| `akashic.terrainVertexAlphaProbe` | vertex-alpha telemetry | beta.25 |
| `akashic.fmlPhaseAudit` | FML per-phase timing | beta.31 |
| `akashic.forestryC2Guard.*` | status properties of the Forestry guard | beta.11 |

(The exact name and default of any property should be confirmed in code before relying on this table; names were extracted from class constants.)

## 4. The patching techniques used

1. **LaunchWrapper `IClassTransformer` (ASM)** - used when a target class is loaded too early for Mixin (Forestry `Genome`, FML `LoadController`, Backhand, window lifecycle, hotspot audit).
2. **Mixin** - used for classes that load later (TextureMap, Stitcher, TextureUtil, Celeritas/Angelica internals, `ForgeHooksClient`).
3. **Fail-closed / fail-open fingerprints** - behavioural patches check the exact third-party class fingerprint (SHA-256 or bytecode shape) and *do nothing* if it differs: Forestry 4.11.36, Angelica 2.2.18 (`563d907f...`), GTNHLib 0.11.51 (`9d31e3a5...`), Numina 0.4.1.105. Batchers fail open to vanilla and stay off for the session.
4. **Kill-switches** on every behaviour change.
5. **Overlay builds** - see below.

## 5. How a release is built (the overlay model)

```
previous release jar  +  overlay of changed/added classes  ->  version-patch  ->  new jar
```

* `tools/PatchThePatcherVersion.java` (in each `versions/*/tools/`) rewrites `Implementation-Version` in the manifest and `version` in `mcmod.info` and the mod class constant.
* Output is **deterministic**: two clean builds give the same SHA-256 (asserted by every audit).
* Gate suite: *inherited 16-gate regression* (RGB/text-format behaviour, created for beta.8), JUnit tests of the new component, class-major <= 52, byte-identity of inherited classes, and for batchers a runtime smoke on real Minecraft classes.
* AsyncCompat is built by Gradle (RetroFuturaGradle) from `projects/*`; the compiled classes are copied into the overlay. **The `reobfJar` output must be used** - beta.30/30.1 broke because MCP-named classes were shipped (`NoSuchMethodError Minecraft.getMinecraft`).

## 6. Runtime-environment contract

* Minecraft 1.7.10 with Forge (exact build not recorded in these documents), Java **8u51** (the Technic launcher JRE).
* Rendering stack: Angelica 2.2.18 (the fingerprinted patches were written for it; beta.38 adds Angelica 2.2.37 support for the NecroTempus font fix and the whitespace decoration profile), Celeritas, GTNHLib 0.11.51, Hodgepodge (its own `asyncIconLoading` must stay `false`).
* Pack-side: six HotSpot `CompileCommand` exclusions (see [HANDOFF.md](HANDOFF.md)).
* Remote server network sits behind a proxy; handoff/backhand modules rely on the FML handshake classification (VANILLA/BUKKIT).

## 7. Known structural risks

* beta.35's Backhand transformer matches **obfuscated** owner/descriptor literals only (inference from decompilation) - a deobfuscated dev run would not exercise it.
* Core bundle source is missing: a fix to RGB/DimDoors/Network means decompiling or recovering the original project first.
* The passive diagnostics of beta.31 (FML phase audit) and beta.32 (hotspot audit) are still in the beta.35 JAR (the `startupaudit` package has 14 classes); they are passive but add startup work. beta.29's probes were a side branch and are not inherited.
