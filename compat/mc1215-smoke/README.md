# Minecraft 1.21.5 smoke overlay

Prepared source only; not compiled or client-tested. Apply `integration.patch`
after the current shared fixture is frozen, then use the ordered smoke sources
`compat/pre12111-smoke` and `compat/mc1215-smoke`.

The patch replaces the shared harness's three direct `prepareText` calls with
`SmokeGeometry.bounds`. It adds the default helper that keeps the existing
prepared-text behavior for the newer families. This overlay instead invokes
Minecraft's actual `Font.drawInBatch` with a position-recording `VertexConsumer`.
Consequently the measured bounds include native glyph geometry, bold, italic,
effects and shadows, without hard-coded glyph sizes or field-access estimates.
The fixture measures chat-local coordinates before the GUI pose transform, as
the existing shared fixture does. No finite emitted vertices is a test failure.

The other two files adapt the observer to the integer-returning
`GuiGraphics.drawString` overload and obtain the version through
`WorldVersion.getId()`. Official 1.21.5 mappings confirm that the existing shared
screen's chat render signature and `Screenshot.takeScreenshot` callback API
remain usable; they do not need copied implementations.

Bytecode inspection disproves the assumed three-pixel subtraction for 1.21.5.
`BakedGlyph.render` computes top and bottom directly as `y + up` and `y + down`.
`Font.StringRenderOutput` retains its incoming y and passes it unchanged into
`GlyphInstance`; `GuiGraphics.drawString` likewise forwards y without an offset.
The production `mc1215` glyph's current `up = -1` therefore needs the parent's
centering regression check; a minus-three adjustment must not be assumed.

The official client jar was checksum-verified and inspected only in the existing
Boat sandbox. No game classes or bytecode are included here. Remaining checks:
compile this overlay on both loaders, confirm the integer observer applies,
exercise the real client, reproduce/fix vertical centering, and inspect the
captured rows and screenshots. These source files declare no version support.
