# Client runs for Minecraft 26.4 and the stroke fix

Local runs on 2026-12-25 with real development clients under Xvfb. 26.3 and later
used software Vulkan (llvmpipe). No OpenGL, real GPU or distance-readability claim
follows from them.

| Check | 26.4.1 | 26.4 | 26.3 |
| --- | --- | --- | --- |
| Build, chat client and packaged metadata | Fabric, Forge | Fabric, Forge | Fabric, Forge |
| Inline books and lecterns | Fabric, Forge | Fabric, Forge | Fabric, Forge |
| Signs in a world | Fabric, Forge | Fabric, Forge | Fabric, Forge |
| Sign details, lifetime and interaction | Fabric, Forge | Not run | Fabric, Forge |
| Book texture-ID reuse | Fabric, Forge | Not run | Fabric, Forge |
| PDF reader and Tectonic 0.17.0 compiler | Fabric, Forge | Fabric, Forge | Fabric, Forge |

26.4 and 26.4.1 compile the same MineTeX sources, so the longer sign and texture
profiles ran on 26.4.1 only. For each version the Fabric and Forge chat captures
are byte-identical.

Captures: [26.4.1 chat](../chat-preview.png), [26.4 chat](26.4-chat.png),
[26.3 chat](26.3-chat.png), [book](26.4.1-book.png), [sign](26.4.1-sign.png),
[PDF page](26.4.1-pdf-fit-page.png).

## Thin strokes

Minecraft draws GUI textures without filtering. A 63-pixel formula shown 32 pixels
high lost every other row, and with it fraction bars and equals signs. Compare the
Basel series in the [old 26.2 capture](../backports/26.2-chat.png) with the current
[26.4.1 capture](../chat-preview.png), or the PDF page
[before](../documents/26.3/fabric-page-1-fit.png) and [after](26.4.1-pdf-fit-page.png).
MineTeX now averages chat, book and PDF rasters down to the screen pixels they cover.
Signs keep the full raster, because their size on screen changes with distance.

After the fix the Fabric chat client also passed on 26.2, 1.21.11, 1.21.10, 1.21.8,
1.21.5, 1.21.4, 1.21.1, 1.20.6, 1.20.4, 1.19.4, 1.18.2 and 1.17.1.
These share the drawing code of the remaining targets, which CI builds but which were not rerun.
