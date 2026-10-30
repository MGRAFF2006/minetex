# Local PDF process boundary

`PdfSession.open(Path)` and `render(zeroBasedPage, maxWidth, maxHeight)` are
blocking background operations. `close()` and interruption stop the session's
helper process, including during parsing or rasterization. The client must
bound its own page/texture cache and discard results from a closed selection.

PDFBox 3.0.8 parses only the explicitly selected local file in a helper JVM,
with a 256 MiB Java heap and a 20-second deadline per open/render operation.
This is a killable resource boundary, not an operating-system security sandbox
or a hard cap on total native JVM memory. The helper may read the selected PDF
and local fonts; it does not extract attachments, execute PDF actions, follow
links, download URLs, or invoke shell commands.

Inputs are limited to 64 MiB and 2000 pages. Page sides must be between 1 and
20,000 effective PDF points. A single requested raster is at most 2048 × 3072
pixels (24 MiB of RGB integer data); only the requested page is rasterized.
The game receives dimensions and raw pixels over a bounded binary protocol,
without loading PDFBox or decoding arbitrary PDF image formats in its JVM.
PDFBox's optional JPEG 2000/JBIG2 codecs are not included.

The helper runs in a private temporary directory. Its JVM temporary files and
PDFBox font metadata cache are scoped there; the directory tree is removed after
process exit without following symbolic links. A JVM shutdown hook also kills
the helper and performs bounded cleanup when Minecraft exits, and is removed
when the helper exits normally. Cleanup has finite traversal/time
limits and reports a warning if it cannot finish. Its
Apache dependency licenses and notices live under `META-INF/licenses/` inside
`META-INF/minetex/pdf-worker.jar`. The module's public API is compiled for Java 8;
this does not claim Minecraft feature support outside the selected client overlay.

PDFBox references: [dependencies](https://pdfbox.apache.org/3.0/dependencies.html),
[security model](https://pdfbox.apache.org/security.html).
