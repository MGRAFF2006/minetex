# Minecraft 1.20.4 Java 17 smoke overlay

Private verification is in progress. Java 17 builds and artifact checks passed;
both Fabric and Forge named clients reached the natural title screen and
reproduced the alignment failure described below. Production SRG proof remains
pending; this source preparation is not a published support claim.

Apply the smoke overlays in this order:

```json
["compat/pre12111-smoke", "compat/mc1215-smoke", "compat/mc1214-smoke", "compat/mc1206-smoke", "compat/mc1204-smoke"]
```

The only Java API override is `SmokeScreen`: `ChatComponent.render(GuiGraphics, int ticks, int mouseX, int mouseY)` has no trailing boolean before 1.20.5. The screen remains separate from a world and retains the shared recording begin/end calls. This older renderer determines focus from the current screen; the fixture uses its configured full unfocused chat height.

Resources select `JAVA_17`, minimum Mixin `0.8.5`, and Fabric Java `>=17`. The existing three smoke mixins and Fabric loader requirement are preserved. The shared harness, including its natural TitleScreen guard, is untouched.

Official Mojang client mappings for exact 1.20.4, 1.20.3 and 1.20.2 agree on the exercised APIs: Minecraft startup/tick/frame hooks, chat message/line record accessors and backing lists, Screen rendering, int-returning GuiGraphics drawString, getId, synchronous Screenshot.takeScreenshot, NativeImage.writeToFile(Path), ResourceLocation texture lookup, and the nine-method legacy VertexConsumer used by mc1206-smoke. They can reuse this source overlay subject to real builds and clients. Mapping downloads are selected from Mojang's version_manifest_v2.json; the read-only queries used the existing Boat mapping probe.

Shared Java language/library audit: records and Stream.toList require Java 16; List.of/copyOf, Path.of, Files.writeString, try-with-resources variables and the remaining calls are available by Java 17. No Java 21 API use was found in the effective shared harness/helpers. This is a source inspection, not a javac result.

Exact 1.20.1 has the same exercised rendering/message APIs but lacks Minecraft.isGameLoadFinished() and its gameLoadFinished field. The current shared harness therefore needs a thin startup helper integration before compiling 1.20.1. Its natural TitleScreen and empty-overlay checks must remain. One possible completion signal is the mapped onGameLoadFinished() method, recorded by an extra RETURN hook; investigate actual ordering before implementing. Do not copy or bypass the shared harness guard to claim 1.20.1 compatibility.

Remaining proof: real Java 17 loader builds, actual vertex/centering/spacing checks and screenshots, startup guard, and Forge packaged SRG-runtime launch. A named development client alone does not verify the production -srg.jar.

The inherited 1.20.6 glyph bounds (`up=-4`, `down=height-4`) produced actual
1.20.4 vertices at y=-7/height17, while the vanilla capital glyph remained at
y=0/height9. Both loaders reproduced these bounds through the unchanged native
vertex collector. The family-specific texture adapter moves its vertical
bearings down three pixels (`up=-1`, `down=height-1`), which should emit
y=-4/height17 and align both centers at4.5. Geometry, row-spacing and alignment
assertions are unchanged. The compute owner must rerun both clients and the
production SRG artifact before accepting this correction.
