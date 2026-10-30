# Minecraft 1.21.5 smoke overlay

Verified on both Fabric and Forge clients on 2026-10-30. Use the ordered smoke
sources `compat/pre12111-smoke` and `compat/mc1215-smoke`.

The shared harness delegates glyph bounds to `SmokeGeometry`. Its default uses
native prepared text for newer clients; this overlay invokes Minecraft’s actual
`Font.drawInBatch` with a position-recording `VertexConsumer`. Measured bounds
include native glyph geometry, style effects and shadows, without hard-coded
glyph sizes. Coordinates are chat-local, before the GUI pose transform. No
finite emitted vertices fails the check.

The other files adapt the observer to the integer-returning
`GuiGraphics.drawString` overload and obtain the version through
`WorldVersion.getId()`. The shared chat render and screenshot callbacks remain
usable without copied implementations.

The production glyph uses `up = -4`: native `BakedGlyph.render` applies its
bounds directly to y. Both clients passed the centering regression against a
vanilla capital letter, actual row non-overlap, wrapping/rescaling, GPU upload,
raw/signature preservation, invalid fallback, currency, styles, and clear/reset.
The loader captures are byte-identical and visually inspected. See the
[verified capture](../evidence/1.21.5-chat.png).

These are isolated vanilla development clients without a world/server login;
online signed-chat delivery and third-party chat renderers remain untested.
