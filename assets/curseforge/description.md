# MineTeX

MineTeX turns LaTeX math in Minecraft into real equations. Write
`\(e^{i\pi}+1=0\)` or `$$\frac{1}{\sqrt{2}}$$` in chat, and the message shows the
typeset formula instead of the source.

Only you need the mod. It runs on the client and never changes what is sent, so the
server doesn't need it. Players without MineTeX see the LaTeX source.

## What it does

- **Chat, on every supported version:** fractions, roots, sums, integrals, Greek letters, matrices and more. Hover over an equation to read its source, unless the message already has its own hover text. A price like `$5` stays plain text.
- **Books, lecterns and signs, on 26.3 and later:** equations appear when you read them. Editing always shows the source.
- **PDF reader, on 26.3 and later:** open PDFs from a folder on your own computer inside the game. You can also compile local `.tex` files if you already have the Tectonic program and the LaTeX packages your document needs.

Formulas are drawn on your computer. There is no web service, and chat math needs no TeX installation.

## Which file do I need?

Pick the file for your loader and your exact Minecraft version. MineTeX supports
releases from 1.17 to 26.4.1 on Fabric. Forge is supported on most of them, but not on
1.17, 1.20.5 and 1.21.2. Fabric API is not required. There is no NeoForge version.

## Limits

- Equations in chat are at most 16 pixels high, so tall matrices get small. Very wide equations shrink too.
- Chat, books and signs show math only, not whole LaTeX documents. Unknown commands and formulas that are too large stay as text.
- Signs can lose thin lines from a distance.
- If a server splits a formula across differently styled text, it stays as source.
- Item names, tooltips, titles and scoreboards show the source.
- All test games ran offline with software rendering, not on a real graphics card. The newest three versions were tested on Fabric and Forge, and twelve older ones on Fabric. The other builds, including older Forge versions, were not rerun for 0.1.0.

Something looks wrong? Please [open an issue](https://github.com/MGRAFF2006/minetex/issues)
with your Minecraft version, loader and the formula.

## How it was made

The code was largely written with AI agents under Mathis Graff's direction. The
screenshots are unedited captures from the game's test runs.

## Licences

MineTeX's own code is [open source](https://github.com/MGRAFF2006/minetex) under the MIT
licence. The files also contain:

- [JLaTeXMath](https://github.com/opencollab/jlatexmath) 1.0.7, which draws the formulas, under the GPL with a linking exception, and its fonts under their own licences.
- [Apache PDFBox](https://pdfbox.apache.org/) 3.0.8 with FontBox and pdfbox-io, and Commons Logging 1.4.0, for the PDF reader (26.3 and later), all under the Apache License 2.0.

The licence texts are inside each file.
