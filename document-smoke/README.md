# Full-document client fixture

This development-only fixture opens the real Minecraft 26.3 document library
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
