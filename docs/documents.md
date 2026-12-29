# PDF reader and local LaTeX projects

Fabric and Forge builds for **26.3, 26.4 and 26.4.1** include a local PDF library and page
reader. Compile a LaTeX document to PDF using your preferred engine, then put it
in `<game directory>/minetex/documents/`. Open **MineTeX documents** from the title
screen, pause menu, or a book/lectern reading screen and select its filename.
The empty library shows the actual local folder. **Refresh** picks up new files;
you can also drop one local PDF onto the library. Books and servers never select
or download files for you, and book contents remain unchanged.

Use **Previous/Next** or **Page Up/Page Down** to turn pages, **Fit page** to see
the whole page, **Fit width** to read across the screen, and **+/-** to zoom.
Drag, scroll, or use the arrow keys to pan. **Home** fits the page. **Back** or
**Escape** returns to the library, then to the screen you came from. Closing
or changing a document cancels pending work and frees its page textures.

The reader displays compiled pages, preserving paragraphs, user macros,
`amsmath`, tables, TikZ figures, images, and cross-references as they appear in
the PDF. It does not interpret LaTeX source or promise every TeX package: PDFs
from a full TeX Live installation or other engines can be imported directly.
The bounded inline chat dialect is unchanged. Older Minecraft
targets continue to provide their existing chat feature without this reader.

PDFBox 3.0.8 rasterizes pages lazily in a separate Java process with a 256 MiB
heap and a 20-second deadline per operation. Only two page textures, each at
most 2048 × 3072 pixels, are kept. Files are limited to 64 MiB and 2000 pages;
page dimensions above 20,000 points are rejected. The bundled helper and its
temporary files are removed after the process exits. The process boundary can
stop a parser hang or excessive heap use; it is not an operating-system sandbox.
Password-protected PDFs, interactive links/forms, selection/search, and optional
PDFBox codecs such as JPEG 2000/JBIG2 are not supported in this first reader.
Errors leave the original PDF untouched and let you return to the library.

## Compile a local TeX project (optional, 26.3 and later)

The library also lists `.tex` sources in the document folder and up to two
nested project directories. Select one, or drop a local `.tex` file onto the
library. The compile screen shows the source and its project directory. Enter
the path to an **existing Tectonic executable**, then click **Compile**.
Selecting a source or opening a book never starts compilation automatically.
The saved engine path is local to this game directory (`minetex/tectonic.properties`).

Tectonic 0.17.0 is tested. Install/configure the engine and prepare its package
cache yourself outside Minecraft before using it here. MineTeX invokes it with
`--only-cached --untrusted`, fixed arguments and the source's parent directory,
so ordinary project images and included sources remain available. It never
installs TeX, downloads packages, enables shell escape or compiles a server's
request. A missing engine, missing cached package or source error stays visible
with the original project retained; **Copy log** preserves the bounded diagnostic.

For an uncached project, run the existing engine yourself in a terminal first:

```sh
/absolute/path/to/tectonic -X compile --untrusted /absolute/path/to/project/main.tex
```

That external setup command can fetch the project's missing packages. Once it
succeeds, retry in Minecraft, which always stays offline. A source error such as
an undefined command still needs a source edit; filling the cache cannot fix it.

A successful compilation opens the real PDF in the same reader. **Back** returns
to its source screen; compile again to rebuild after editing your original file.
**Cancel**, **Back**, switching screens and normal game shutdown stop the owned
compiler/process tree and clean private job output. Each job has a 120-second
deadline, a 64 KiB diagnostic cap and a monitored 64 MiB output limit. These are
process controls; `--untrusted` is an engine flag, not an OS sandbox or a hard
native-memory/disk quota. Sources and project assets are never copied over or
rewritten by the product.

This uses Tectonic's XeTeX-based engine and available cached packages, including
many practical LaTeX packages. It does not promise every LuaTeX/pdfTeX package
or an external-tool workflow. Compile with a full TeX Live installation or another
engine outside Minecraft and import its PDF when those features are required.
The [Tectonic compile reference](https://tectonic-typesetting.github.io/book/latest/v2cli/compile.html)
describes its flags and offline/untrusted limits.

The separate [document client fixture](../document-smoke/README.md) exercises the
reader using a real, multi-page LaTeX PDF. Its source and test clients are excluded
from distributable jars.
