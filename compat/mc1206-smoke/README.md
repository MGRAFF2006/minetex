# Minecraft 1.20.6 and 1.20.5 smoke overlay

Minecraft 1.20.6 passed both Fabric and Forge; 1.20.5 passed Fabric on 2026-10-30.
Use ordered smoke sources `compat/pre12111-smoke`, `compat/mc1215-smoke`,
`compat/mc1214-smoke`, then `compat/mc1206-smoke`.

The collector observes vertices from actual native `Font.drawInBatch`, adapting
the nine-method legacy `VertexConsumer` interface. It includes native glyphs,
styles and shadows without hard-coded glyph sizes or GPU-buffer substitutes.
The screen, chat accessor, startup guard and integer draw observer are reused.

The first 1.20.6 client reached the natural title screen and reproduced the
centering failure: formula y=-1/height17 versus capital-letter y=0/height9.
Using production glyph bounds up=-4/down=height-4 fixed the three-pixel shift.
Both loader clients then passed the centering and row non-overlap assertions.

Forge 50.2.14 supplies Mixin 0.8.5, which does not recognise JAVA_21. Production
and smoke JSON use JAVA_17/minVersion0.8.5; client and adapter bytecode remain
Java 21. This combination passed both actual clients without a runtime Mixin
upgrade or compiler-release workaround.

All declared clients reached the natural title screen and passed wrapping,
rescaling, GPU upload, raw/signature retention, fallback, currency, styles,
clear/repopulate and spacing reset. Packaged resource format is32. Captures were
visually inspected; the 1.20.6 loader pair matches byte-for-byte. See
[1.20.6](../evidence/1.20.6-chat.png) and [1.20.5](../evidence/1.20.5-chat.png).
Online signed-chat delivery and third-party renderers remain unverified.
