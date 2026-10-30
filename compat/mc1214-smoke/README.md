# Minecraft 1.21.4 and 1.21.3 smoke overlay

Minecraft 1.21.4 and 1.21.3 passed both builds and actual clients on 2026-10-30.
The shared fixture delegates three platform calls to a default helper using the current event classes and asynchronous screenshot
callback. This overlay substitutes the older event constructors and synchronous image
capture, then calls the same consumer once.
The existing capture consumer still saves evidence, closes the `NativeImage`
and stops Minecraft; image close ownership and completion sequencing are kept.

Use ordered smoke sources `compat/pre12111-smoke`, `compat/mc1215-smoke`, then
`compat/mc1214-smoke`. No fixture screen, font, geometry collector, observer or
chat accessor copies are needed.

Official mappings for both 1.21.4 and 1.21.3 confirm the following differences
from 1.21.5:

- Click events use `new ClickEvent(Action.SUGGEST_COMMAND, String)` rather than
  `ClickEvent.SuggestCommand`.
- Hover events use `new HoverEvent(Action.SHOW_TEXT, Component)` rather than
  `HoverEvent.ShowText`.
- `Screenshot.takeScreenshot(RenderTarget)` returns a `NativeImage` directly;
  the newer overload accepts a callback instead.

The checked chat fields and methods, integer-returning `GuiGraphics.drawString`,
`WorldVersion.getId`, `Font.drawInBatch`, six abstract `VertexConsumer` methods,
screen render method, options and client startup hooks match the reused fixture.
Both loaders passed mixin application, image capture and all existing rendering
assertions: native glyph centering and row non-overlap, wrapping/rescaling, GPU
upload, raw/signature retention, fallback, currency, styles and clear/reset.
The new default platform helper also passed both 1.21.5 clients with unchanged
captures. Each target’s loader images match and were visually inspected: see
[1.21.4](../evidence/1.21.4-chat.png) and [1.21.3](../evidence/1.21.3-chat.png).
Online signed-chat delivery and third-party renderers remain unverified.

The production `mc1214` display-text overlay is independently required
because its source-hover creation also uses the older `HoverEvent` constructor.
Its parser, font selection, fallback and preservation behavior otherwise match
the classic implementation.
