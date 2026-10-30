# Minecraft 1.20.4 Java 17 smoke overlay

Verified on 2026-10-30: Java 17 builds, both real loader clients, and the
separately packaged Forge 49.2.13 SRG client passed. The unchanged native vertex,
row-spacing, alignment, wrapping/rescale, source-preservation and cleanup checks
all passed after the target-specific bearing correction below. Evidence is
linked from [the compatibility record](../README.md).

Apply the smoke overlays in this order:

```json
["compat/pre12111-smoke", "compat/mc1215-smoke", "compat/mc1214-smoke", "compat/mc1206-smoke", "compat/mc1204-smoke"]
```

The only Java API override is `SmokeScreen`: `ChatComponent.render(GuiGraphics, int ticks, int mouseX, int mouseY)` has no trailing boolean before 1.20.5. The screen remains separate from a world and retains the shared recording begin/end calls. This older renderer determines focus from the current screen; the fixture uses its configured full unfocused chat height.

Resources select `JAVA_17`, minimum Mixin `0.8.5`, and Fabric Java `>=17`. The existing three smoke mixins and Fabric loader requirement are preserved. The shared harness retains its natural TitleScreen guard.

Official Mojang client mappings for exact 1.20.4, 1.20.3 and 1.20.2 agree on the exercised APIs: Minecraft startup/tick/frame hooks, chat message/line record accessors and backing lists, Screen rendering, int-returning GuiGraphics drawString, getId, synchronous Screenshot.takeScreenshot, NativeImage.writeToFile(Path), ResourceLocation texture lookup, and the nine-method legacy VertexConsumer used by mc1206-smoke. They can reuse this source overlay subject to real builds and clients. Mapping downloads are selected from Mojang's version_manifest_v2.json; the read-only queries used the existing Boat mapping probe.

Shared Java language/library audit: records and Stream.toList require Java 16; List.of/copyOf, Path.of, Files.writeString, try-with-resources variables and the remaining calls are available by Java 17. No Java 21 API use was found in the effective shared harness/helpers. The exact 1.20.4 Java 17 fixture subsequently compiled and passed both real clients.

Exact 1.20.1 has the same exercised rendering/message APIs but lacks Minecraft.isGameLoadFinished() and its gameLoadFinished field. Its [readiness overlay](../mc1201-smoke/README.md) records normal onGameLoadFinished() RETURN per Minecraft instance, while newer targets keep the native getter through the shared helper. Natural TitleScreen, error-screen and empty-overlay checks remain unchanged. Both named clients and genuine production passed this callback path; a fresh complete 1.20.2 regression passed the native-getter path.

The named development clients and genuine installed production SRG clients were verified separately for 1.20.4, 1.20.3, 1.20.2 and 1.20.1. The [compatibility record](../README.md) links each exact target's evidence.

The inherited 1.20.6 glyph bounds (`up=-4`, `down=height-4`) produced actual
1.20.4 vertices at y=-7/height17, while the vanilla capital glyph remained at
y=0/height9. Both loaders reproduced these bounds through the unchanged native
vertex collector. The family-specific texture adapter moves its vertical
bearings down three pixels (`up=-1`, `down=height-1`), compensating for that
translation. Geometry, row-spacing and alignment assertions are unchanged. Both
clients and the production SRG artifact passed with this correction.
