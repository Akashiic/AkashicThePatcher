# Akashic-ThePatcher 1.1.0-beta.55 — CreativeTabIconGuard

The two Minecraft 1.7.10 client crash reports from December 5, 2026 end in `GuiContainerCreative.func_147051_a`, then `RenderItem.func_82406_b`, `ForgeHooksClient.renderInventoryItem` and `ItemStack.func_94608_d`. This GUI method draws a creative tab's icon. Both reports record `Item Type: null`, consistent with an `ItemStack` whose backing `Item` is missing. The reports do not identify which tab supplied it.

The client-only mixin skips both icon calls when the stack or its item is null. The tab background, renderer depth reset, lighting cleanup and normal rendering of valid icons still use the existing code. The first skip for each affected tab logs its label and implementation class under `Akashic-ThePatcher`. This is a rendering guard. A mod registering an invalid icon can use that log to locate and fix the registration.

## Build into ThePatcher

The base is the original `beta.54-ChromaShadowGuard` artifact, verified against the SHA-256 of its [GitHub Actions build](https://github.com/Akashiic/AkashicThePatcher/actions/runs/46335718239). The build adds the creative tab mixin and changes the Forge mod version, manifest and `mcmod.info` to beta.55. The ChromaShadowGuard transformer, its loading plugin and the other inherited payloads are byte-identical to beta.54.

From the repository root, with Java 8 and 21 JDKs and the pinned libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash versions/Akashic-ThePatcher-1.1.0-beta.55-CreativeTabIconGuard/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  'releases/v1.1.0-beta.54-ChromaShadowGuard/!Akashic-ThePatcher-1.1.0-beta.54-ChromaShadowGuard.jar' \
  '/path/to/!Akashic-ThePatcher-1.1.0-beta.55-CreativeTabIconGuard.jar'
```

The command checks the bytecode delta and both injections through UniMixins 0.3.1 with Minecraft 1.7.10 and Forge 1614 mappings. Use beta.55 in place of beta.54 in the client. Verification in the full modpack is pending. Open the same creative inventory page and check `latest.log` for `Skipping invalid creative tab icon`.
