# Full-document client fixture

This development-only fixture opens the real Minecraft document library (26.3, 26.4 or 26.4.1)
and reader on Fabric and Forge. It compiles a two-page LaTeX project containing
paragraphs, an enumerated list, a custom command, aligned amsmath, a booktabs
table, a TikZ figure, an embedded PNG and resolved cross-references.

Use an existing Tectonic 0.17.0 executable and an explicitly prepared package
cache. The verification script uses `--only-cached --untrusted` and never
installs a compiler or downloads TeX packages:

```sh
TECTONIC=/absolute/path/to/tectonic scripts/verify-documents.sh 26.3
```

Set `XDG_CACHE_HOME` when the prepared cache is in a separate directory. An
initial cache warm is an explicit setup action outside the product. The
fixture's binary inputs and generated TeX outputs are ignored by Git.

The harness clicks the actual title and book entry buttons and local file
buttons. It checks page navigation, fit/zoom, scroll/drag, close/reopen,
immediate cancellation, originating-screen restoration, narrated loading and
errors, invalid PDF, oversized page, empty library and GUI scaling. It saves
state captures under `build/document-smoke/26.3/`. The capture assertion first
rejects the actual [blank Fit page regression](../assets/documents/26.3/blank-fit-before.png)
and a paper-only raster. Green page captures require document ink inside the
visible PDF paper, with toolbar/footer/border/background excluded. It requires fresh success
markers and `MINETEX_DOCUMENT_SMOKE PASS` in each client log. Inspect the page
captures visually; successful assertions do not prove text readability.

The test opens a vanilla book screen without a world. It does not prove a live
server lectern lifecycle, multiplayer menu invalidation or third-party UI
compatibility. Run the existing `-Psmoke` chat fixture separately for chat
regression. The document fixture and its input files must remain excluded from
both distributable jars.

## Verified reader proof (2026-10-30)

Both Minecraft 26.3 clients reached their natural title screens, rejected the
actual pre-fix blank capture and a paper-only control, and passed all eleven
capture states. Nine page/book/error captures per loader are byte-identical;
the library and empty-library pairs differ in the actual loader folder path.
All distinct captures were visually inspected. Fit shows the whole two-page
layout; width/zoom produces readable text with working pan and clipping.

[All captures and helper test results](../assets/documents/26.3/) include the
original blank regression. Nine helper tests cover real page/aspect/colour
rendering, invalid/huge PDFs, operation deadlines, interruption, close while
blocked, bounded protocol images, scoped font/temp cleanup, symlink safety and
normal JVM shutdown during a blocked render. Each dependency's license/notice,
Java 8 class version, isolated helper bundling and fixture exclusion are checked
by the verification script. This proves PDF importing, not product TeX compilation.

## Optional local compilation fixture

The compiler verification runs the complete reader flow first, then selects a
local `.tex` project through the real library's drop handler. Selection alone
must leave the compiler idle. The harness fills the explicit executable field
and clicks **Compile**, then waits for the actual Tectonic process, generated
PDF and Minecraft reader. Both page captures use the same document-ink check
and original blank-capture rejection as the importing flow.

```sh
TECTONIC=/absolute/path/to/tectonic scripts/verify-compilation.sh 26.3
```

This requires the same explicitly prepared offline package cache and does not
download an engine or packages. The harness copies the fixture project into its
isolated game directory and checks that the source and image bytes survive
successful compilation. It also exercises an absent executable, a real
undefined-command TeX error with retained diagnostics and cache guidance, and
cancellation of a real infinite TeX loop. Cancellation waits for the native
process to start, clicks **Cancel**, and checks that it exits while the source
stays available. Temporary compiler output remains owned by the product flow.

The runner sets `MINETEX_COMPILE_SMOKE=1` only for this explicit verification and
copies logs, state captures and `compilation-verified.json` to
`build/compile-smoke/26.3/`. It leaves the published reader proof under
`assets/documents/26.3/` unchanged. A successful compile here demonstrates this
project and cached Tectonic package set; it does not claim every TeX engine,
package or external-tool workflow is supported.

## Verified explicit compiler proof (2026-10-30)

`verify-compilation.sh 26.3` passed both real clients on the combined reader fix
and shared resource metadata prerequisite. It clicks the actual Compile button
with an explicitly selected executable/project and reads the resulting real PDF
inside Minecraft. Missing engine, actual undefined-command error and cancellation
of an observed native compiler all preserve the selected source/project bytes.
The entire reader flow, invalid file drops, red blank-page controls and packaging
checks run before the compiler flow. The 17 process tests comprise nine PDF and
eight compiler tests, including process-tree cancellation and normal JVM shutdown.

[Final compiler captures and results](../assets/compilation/26.3/) contain seven
states for each loader. Four compiled-page pairs are byte-identical. All ten
distinct captures were visually inspected: zoomed text is readable, the full
second page includes TikZ and the embedded image, and errors expose the engine
message and offline setup guidance without hiding the source selection.

The original 10-point error control stopped at an uncached `size10.clo`, as the
[preserved offline failure](../assets/compilation/26.3/uncached-size10.log) shows.
Using the same already-cached 12-point class as the main fixture reaches the
[deliberate source error](../assets/compilation/26.3/source-error.log) without
fetching packages. This illustrates the cache requirement; it does not establish
universal package availability.

The shared metadata change also passed full `verify-version.sh` chat recipes on
both loaders for 26.3 and 26.1. Their captures are byte-identical to the existing
verified captures (26.3 `c577c7b1…3730`, 26.1 `f7e28643…ab88`). Both 26.1 jars
exclude the document API/helper, preserving the latest-only document feature.
