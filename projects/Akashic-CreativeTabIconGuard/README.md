# Creative tab icon guard

The two Minecraft 1.7.10 client crash reports from December 5, 2026 end in `GuiContainerCreative.func_147051_a`, then `RenderItem.func_82406_b`, `ForgeHooksClient.renderInventoryItem` and `ItemStack.func_94608_d`. This GUI method draws a creative tab's icon. Both reports record `Item Type: null`, consistent with an `ItemStack` whose backing `Item` is missing. The reports do not identify which tab supplied it.

The client-only mixin skips both icon calls when the stack or its item is null. The tab background, renderer depth reset, lighting cleanup and normal rendering of valid icons still use the existing code. The first skip for each affected tab logs its label and implementation class under `Akashic-ThePatcher`. This is a rendering guard. A mod registering an invalid icon can use that log to locate and fix the registration.

## Build into ThePatcher

Use the same ThePatcher base JAR that the client already uses. `beta.54-ChromaShadowGuard` is the base seen in the reports. `beta.53` is available in the repository and serves as the CI baseline. The build appends one client Mixin config, preserves the base version and keeps every existing JAR payload apart from the manifest unchanged.

From the repository root, with Java 8 and 21 JDKs and the pinned libraries from `tools/ci/fetch_build_libs.sh`:

```bash
bash projects/Akashic-CreativeTabIconGuard/test/check.sh \
  /path/to/jdk8 /path/to/jdk21 /path/to/thepatcher-libs \
  '/path/to/!Akashic-ThePatcher-1.1.0-beta.54-ChromaShadowGuard.jar' \
  '/path/to/!Akashic-ThePatcher-1.1.0-beta.54-ChromaShadowGuard-CreativeTabIconGuard.jar'
```

The command rebuilds against Minecraft 1.7.10 with Forge 1614's SRG mappings and checks the two injections through UniMixins 0.3.1. Use the resulting JAR in place of its base JAR in the client. The original reports' complete modpack and its beta.54 binary are needed to confirm the fix in game. Open the same creative inventory page and check `latest.log` for `Skipping invalid creative tab icon`.
