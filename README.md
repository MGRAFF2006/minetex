<img src="assets/icon.svg" width="64" height="64" alt="">

# MineTeX

MineTeX shows LaTeX formulas in Minecraft Java as real maths: in chat, and in newer versions also in books and on signs. Only you need the mod. Servers and players without it see the original text.

![Minecraft chat with rendered formulas: Euler's identity, a fraction, a root, a sum and Pythagoras; two invalid formulas stay as text](assets/chat-preview.png)

*Chat in Minecraft 26.4.1, drawn by the project's test client without a world. "Invalid stays raw" shows what happens to formulas MineTeX cannot read.*

## Install

1. Open the [latest release](https://github.com/MGRAFF2006/minetex/releases/latest)
   and download **one** JAR: the one naming your loader and your **exact** Minecraft
   version. For Fabric on 26.4.1 that is `minetex-fabric-26.4.1-0.1.0.jar`.
2. Close the game and put the JAR into the `mods` folder of that profile.
   Remove any older MineTeX JAR there.
3. Start the profile with Fabric Loader 0.20.1 or newer, or with the Forge version
   from the [version table](compat/LOADERS.md).

You don't need Fabric API or a TeX installation for formulas. Some versions support
only Fabric. On older Forge versions the right file ends in `-srg.jar`.

## Try your first equation

Open a single-player world, press **T**, paste `\(\frac{1}{2}\)` and press **Enter**.
The input shows the source. The sent message should show a stacked fraction.
Point at the fraction in the open chat to see its source.

If the sent message still shows source, check the active profile, its game
directory and the exact JAR filename, then retry with the delimiters intact.

## Write math

Put a formula between `\(` and `\)`, or between `$$` and `$$`:

```text
Euler: \(e^{i\pi}+1=0\)
A fraction: $$\frac{1}{\sqrt{2}}$$
Basel: \(\sum_{n=1}^{\infty}\frac{1}{n^2}=\frac{\pi^2}{6}\)
```

Single dollar signs stay ordinary text, so `$5` remains a price. Fractions, roots,
powers and indices, Greek letters, sums, integrals, accents, matrices and cases work.
Anything invalid, unsupported or too large stays visible as text. Macros and file
access are left out on purpose; the
[full command list](core/src/main/java/dev/minetex/core/FormulaRenderer.java) is in the code.

## Where it works

| Minecraft | Formulas in | Also |
| --- | --- | --- |
| 26.3, 26.4, 26.4.1 | Chat, books, lecterns, signs | [PDF reader](docs/documents.md) for whole documents, opened from the title screen, pause menu or a book |
| 1.17 to 26.2 | Chat | |

[Every supported version and loader](compat/LOADERS.md) has its own JAR. Item names,
tooltips, scoreboards and titles stay as text. NeoForge, Bedrock, snapshots, shader mods and
other chat mods are not supported. [Verified versions and limits](docs/compatibility.md) has the
details, including how small tall formulas get.

**What was tested:** all test games ran offline with software rendering, not on a
real graphics card. The newest three versions were tested on Fabric and Forge.
Twelve older versions were rerun on Fabric for 0.1.0. The remaining versions and
the older Forge builds were built but not rerun for this release. The
[test record](assets/26.4/README.md) has the details.

**How it was made:** the code was largely written with AI agents under
Mathis Graff's direction.

## Develop

Install a JDK 25 and set `JAVA_HOME` to it, then run from the repository root:

```sh
./gradlew build
./gradlew :fabric:runClient
./gradlew :forge:runClient
```

This builds for the newest version. Pick another one with
`-Pminecraft_version=26.2`. [docs/development.md](docs/development.md) explains the
code structure, the version catalog, CI and releases;
[docs/books-and-signs.md](docs/books-and-signs.md) how books and signs are laid out.

## Licenses

MineTeX's own code is MIT licensed. Bundled JLaTeXMath 1.0.7 and its Greek/Cyrillic
font modules retain their upstream GPL and font licenses and notices. The core
library's license includes an independent-module linking exception. Original
notices remain inside the nested Fabric jars and under `META-INF/licenses/` in
the Forge jar. [Upstream source for these exact dependencies](https://github.com/opencollab/jlatexmath/tree/1.0.7)
is available; source jars are also published on Maven Central.

The document helper (26.3 and later) bundles Apache PDFBox, FontBox and pdfbox-io 3.0.8,
and Commons Logging 1.4.0 under the Apache License 2.0. Their original license
and notice files remain under distinct `META-INF/licenses/` paths inside
`META-INF/minetex/pdf-worker.jar`. PDF processing limits follow
[PDFBox's security guidance](https://pdfbox.apache.org/security.html); the
[dependency documentation](https://pdfbox.apache.org/3.0/dependencies.html)
describes optional codecs that are not bundled.
