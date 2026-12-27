<img src="assets/icon.svg" width="64" height="64" alt="">

# MineTeX

MineTeX renders LaTeX equations inline in Minecraft Java chat. Only your client
needs the mod. Servers and players without MineTeX receive the original text.

## Install

1. Open the [latest release](https://github.com/MGRAFF2006/minetex/releases/latest)
   and download **one** JAR: the one naming your loader and your **exact** Minecraft
   version. For Fabric on 26.4.1 that is `minetex-fabric-26.4.1-0.1.0.jar`.
2. Close the game and put the JAR into the `mods` folder of that profile.
   Remove any older MineTeX JAR there.
3. Start the profile with Fabric Loader 0.20.1 or newer, or with the Forge version
   from the [version table](compat/LOADERS.md).

You don't need Fabric API or a TeX installation for chat math. Some versions support
only Fabric. On older Forge versions the right file ends in `-srg.jar`. To build
MineTeX yourself, see [Develop](#develop).

**What was tested:** all test games ran offline with software rendering, not on a
real graphics card. The newest three versions were tested on Fabric and Forge.
Twelve older versions were rerun on Fabric for 0.1.0. The remaining versions and
the older Forge builds were built but not rerun for this release. The
[test record](assets/26.4/README.md) has the details.

**How it was made:** the code was largely written with AI agents under
Mathis Graff's direction.

## Try your first equation

Open a single-player world, press **T**, paste `\(\frac{1}{2}\)` and press **Enter**.
The input shows the source. The sent message should show a stacked fraction.
Reopen chat and hover over the fraction to see its source. A price like `$5`
should stay plain text.

If the sent message still shows source, check the active profile, its game
directory and the exact JAR filename, then retry with the delimiters intact.

## Write math

Use explicit delimiters in ordinary chat:

```text
Euler: \(e^{i\pi}+1=0\)
A fraction: $$\frac{1}{\sqrt{2}}$$
Basel: \(\sum_{n=1}^{\infty}\frac{1}{n^2}=\frac{\pi^2}{6}\)
```

Both delimiters produce inline math. Single dollar signs stay ordinary text,
so `$5` remains a price. Hover an equation to read its source (existing server
hover text takes precedence). Normal text, colours and click actions are kept.
Invalid, unsupported or oversized formulas display their original source.
No TeX installation, web service or shell process is used.

![MineTeX rendering math in the Minecraft 26.4.1 client smoke fixture](assets/chat-preview.png)

The supported math dialect includes fractions, roots, scripts, Greek letters,
sums, integrals, common operators, accents and fixed matrix/cases environments.
It deliberately excludes macro definitions, file inclusion, arbitrary dimensions,
array column expansion and document preambles. The command allowlist is in
[`FormulaRenderer`](core/src/main/java/dev/minetex/core/FormulaRenderer.java).

## Verified game versions

Each exact target below passed both distribution builds, the shared core tests,
both isolated vanilla client smoke flows and packaged-metadata checks.
Both screenshots per target matched byte-for-byte and were visually inspected.
Captures for 26.2 and older predate the fix that keeps thin strokes in tall
formulas, so they still show missing fraction bars. The
[26.4 record](assets/26.4/README.md) lists what was rerun after that fix.

| Minecraft | Java | Fabric Loader | Forge | Client capture |
| --- | --- | --- | --- | --- |
| 26.4.1 | 25 | 0.20.1 | 68.0.2 | [Verified](assets/chat-preview.png) |
| 26.4 | 25 | 0.20.1 | 67.0.8 | [Verified](assets/26.4/26.4-chat.png) |
| 26.3 | 25 | 0.20.1 | 66.1.2 | [Verified](assets/26.4/26.3-chat.png) |
| 26.2 | 25 | 0.20.1 | 65.1.5 | [Verified](assets/backports/26.2-chat.png) |
| 26.1.2 | 25 | 0.20.1 | 64.1.5 | [Verified](assets/backports/26.1.2-chat.png) |
| 26.1.1 | 25 | 0.20.1 | 63.0.2 | [Verified](assets/backports/26.1.1-chat.png) |
| 26.1 | 25 | 0.20.1 | 62.0.9 | [Verified](assets/backports/26.1-chat.png) |

Older verified targets and their client captures are listed in the
[legacy compatibility table](compat/README.md). A target is added only after its
own build and client verification; sharing source does not establish support.

## Full documents on Minecraft 26.3 and later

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
The bounded inline chat dialect described above is unchanged. Older Minecraft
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

### Compile a local TeX project (optional, 26.3 and later)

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

The separate [document client fixture](document-smoke/README.md) exercises the
reader using a real, multi-page LaTeX PDF. Its source and test clients are excluded
from distributable jars.

### Inline book and lectern pages (26.3 and later)

The builds for 26.3, 26.4 and 26.4.1 include display-only inline math in ordinary book and lectern
reading screens, using the same explicit delimiters and restricted math dialect
as chat. Plain pages keep vanilla layout. Converted pages wrap within the
vanilla 114 × 128 pixel text area, with row positions measured from actual font
glyph bounds. Drawing, hover areas and click actions use the same positioned text.

A formula wider than the page stays as source. If the complete converted page
does not fit, the whole page keeps its original vanilla source layout, including
vanilla's visible-line limit. There is no scrolling or shrinking in this slice.
Book editing, selection, copying, saving and signing continue to use raw source.
The local PDF library and optional compiler remain separate from inline math.

Book equations have a separate session budget of 64 entries / 8 MiB of raster
images and their own 128-entry / 8 MiB renderer cache. Budget exhaustion leaves
new equations as source. Clearing chat neither changes book glyphs nor shares
their budget; reading formulas in a book does not increase chat row spacing.
Closing or leaving a book retires its glyphs, with native/GPU resources released
after the completed frame. Reopening starts a new session. Resource reloads
retain formula textures; page layout is remeasured on every visit.
Font identifiers remain fresh between sessions; texture identifiers reuse 64
slots after retirement, bounding vanilla's texture-keyed render-type caches.
The [texture-cache regression](assets/inline/26.3/texture-cache/verification.json)
reproduced 128 distinct keys before the fix; both loaders now use 64 keys across
128 book reopenings, with 128 fresh font identities. The book/lectern, chat and
original reader/compiler flows also passed again after this correction.

The additional retained pixel storage is bounded by 16 MiB of Java raster images
(registry plus renderer cache), 8 MiB of native image pixels and 8 MiB of GPU
texture pixels. Shared images can reduce that total; object overhead and temporary
JLaTeXMath rendering allocations are additional. The separate
[inline fixture](inline-smoke/README.md) passed on both isolated 26.3 development
clients; its [captures, source hashes and regression status](assets/inline/26.3/checkpoint.json)
record the tested scope. These captures use llvmpipe software Vulkan and do not
establish OpenGL or older-target book support.
The fresh [original reader/compiler regression](assets/inline/26.3/compiler-original/compilation-verified.json)
also passed on both loaders using the unchanged 12 pt/booktabs fixture and
existing cached public TeX assets. The earlier 11 pt attempt remains a rejected
diagnostic, separate from this accepted original-input proof.

Vanilla's fixed book controls can fall below the viewport at very large GUI
scales. The forced-Unicode/requested-scale-3 capture at 1280 × 720 demonstrates
this existing limit: page math stays bounded, but navigation controls are
offscreen. This slice retains those controls and does not promise navigation
at every GUI scale.

### Inline sign math (26.3 and later)

MineTeX renders bounded inline math on both faces of standing, wall,
ceiling-hanging and wall-hanging signs in 26.3, 26.4 and 26.4.1. The paragraph
below describes the original 26.3 evidence; the [26.4 record](assets/26.4/README.md)
covers the reruns on all three versions.

PR #30 merged it after independent
final review and a passing CI build matrix. The client runs described here used
the pre-merge source revisions. The [integration record](assets/signs/26.3/integration/README.md)
confirms that the audited 26.3 sources, resources and fixture inputs match those
revisions byte for byte; the Forge build file differed only in two legacy version
lists that exclude 26.3. Through `844f793`, later changes left the 26.3 source
selection and packaging rules unchanged. That evidence covers no merged head,
and this development evidence does not establish released support.
[The fixture contract and local evidence](sign-smoke/README.md) describe the
tested behavior and follow-up visual proof.

Math retains its 16-pixel profile. Only exactly empty selected source rows donate
space inside the native 90 × 40 or 60 × 36 face. Converted faces preserve prose
size and source order but may move prose baselines. Any required wrapping,
overwide/overflowing glyph envelope or residual obfuscated prose on a converted
face restores the entire vanilla face. Plain faces retain vanilla rendering.
Editing, packets, stored source, filtering and command execution stay native.
The native editor still limits raw source width; short fractions fit, while the
matrix verification uses server-supplied text.

The separate world-session sign budget is 128 equations / 8 MiB with 128 finite
texture IDs and no eviction. Chunk unload retains entries until world retirement.
Retired font lookup and textures survive queued preparation until a completed
outer world frame drains them. A caught world-render failure stops sign math
admission and retains bounded resources until restart. Book and chat pools keep
their existing limits and independent cleanup.

Both real loaders passed local world, editor, command, filtering, lighting,
chunk/world, lifecycle and affected regression assertions on software Vulkan
llvmpipe. A targeted fixture follow-up closes the original reload screenshot gap:
both old sky/ground captures are rejected by the same projected ink check, and
both new completed-frame captures visibly show fitting math after font/language
reload. No OpenGL, arbitrary font/mod compatibility or universal distance/readability
claim follows from these runs. [Checkpoint and hashes](assets/signs/26.3/README.md).

## Current scope and limits

- **Implemented:** received player, server and local system chat, including chat
  history rewrapping. Original message components and signatures remain intact.
  Builds for 26.3 and later also have bounded inline book/lectern reading and sign math as
  described above; older targets retain their existing chat scope.
- **Pending:** broader text surfaces.
  The local PDF reader (26.3 and later) is available from book/lectern screens; it does not
  replace their vanilla text. Editing fields keep source text. Tooltips, item names/lore, scoreboards,
  subtitles, titles and entity labels are later candidates.
- Compatibility is declared only for exact catalog targets. Snapshots,
  NeoForge, Bedrock, shader mods and alternate chat renderers are not claimed.
- Equations fit a 16-pixel text area. Chat uses at least 18-pixel rows once
  equations are present, preserving larger configured spacing; clearing chat
  restores vanilla spacing. Tall matrices can still be small, and there is no
  display-math layout yet. A formula is an indivisible wrapping unit, so very
  narrow chat can overflow.
- Delimiters must occur within one styled text run. A server splitting an
  equation across differently styled components leaves it as source text.
- Rendering is bounded to 512 source characters, 16 brace levels, 64 commands
  and a 1024 × 256 raster. Up to 256 distinct equations / 16 MiB of raster data
  are retained per chat session, with a separate 128-entry / 8 MiB renderer cache.
  At capacity, new equations stay as source; clearing chat with **F3+D** frees
  textures and resets the budget. Resource reloads do not discard chat equations.

## Develop

Install a JDK 25 and set `JAVA_HOME` to it for the Gradle/Loom runtime. The
selected target determines the client and adapter Java version: Java 25 for
26.x and Java 21 for the verified 1.21.x targets. The checked-in Gradle wrapper
downloads Gradle 9.8.2. Run from the repository root:

```sh
./gradlew build
./gradlew :core:test
./gradlew :fabric:runClient
./gradlew :forge:runClient
```

Select an exact Minecraft target with `-Pminecraft_version=26.2`, for example:

```sh
./gradlew build -Pminecraft_version=26.2
./gradlew :fabric:runClient -Pminecraft_version=26.2
```

The build reads [`versions.json`](versions.json) and the legacy catalog
[`compat/versions.json`](compat/versions.json). After changing
targets, loader requirements or the mod version, regenerate the table with
`python3 scripts/verify-loader-matrix.py --write`. Omit `--write` to check it offline.

Each loader compiles separately for the selected game version and embeds that
exact version in its metadata.
Distributable jars are in `fabric/build/<minecraft>/libs/` and
`forge/build/<minecraft>/libs/`, with both loader and game version in each filename.
Use the jar matching your Minecraft version and loader.
A catalog entry can select `"loaders": ["fabric"]` with `"forge": null`
when that Minecraft release has no Forge artifact. `"loaders": ["forge"]`
selects a Forge-only target; omitting the field selects both loaders. Unavailable
loader projects are excluded before dependency resolution.
The initial Forge build downloads and prepares game development sources.
The toolchain resolver can also download the Java 8 helper used by Forge’s
development launcher; this helper does not determine the selected client’s Java version.

The development-only [client smoke fixture](smoke/README.md) exercises actual
chat layout/rendering in an isolated client; it is excluded from both jars.

`core/` owns delimiter parsing and bounded headless rasterization without
Minecraft dependencies. `common/` converts display text to formula glyphs and
integrates with vanilla fonts/chat. The two loader projects compile the same
common sources. Ordered `source_set` overlays replace only files changed by an
older API family; they do not widen compatibility metadata without a build. New text surfaces can call `FormulaText.render` at their display
boundary without changing saved data or adding another math engine.

CI builds every catalog target on pushes to `main`, except when a push changes
only documentation, evidence or development-only fixtures. A pull request that changes
compiled sources or resources builds one target per source-overlay chain, plus
another only where a chain's targets differ in loader, Java, mapping or document mode. A catalog
edit builds the entries it adds or changes. Gradle files and other build logic build
every target, and an invalid catalog fails CI. [`scripts/ci-matrix.py`](scripts/ci-matrix.py)
holds these rules. To build all targets for a branch, run the Build workflow manually
(**Actions → Build → Run workflow**).

To publish a release, set `mod_version` in `gradle.properties` on `main`, then
tag a `main` commit `v<mod_version>` and push the tag. The tagged commit must
already contain this release workflow (a tag push runs the commit's own workflow),
for example
`git fetch origin && git tag v0.1.0 origin/main && git push origin v0.1.0`.
Do not move a pushed release tag. The Build workflow rejects a tag that does not
match `mod_version` or is not on `main` before building. It then builds every
target and creates a GitHub Release with one jar per target and loader (Forge
SRG-runtime targets ship `…-srg.jar`) and notes generated from the merged pull
requests. If a target fails, no release is created; re-run the failed jobs to
finish it. If the release job itself fails, check the repository's Releases first:
a release that was already created makes a re-run fail, so delete the incomplete
release (not the tag) before re-running. A manual Build run on a tag only builds.

Version sources: [Mojang manifest](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json),
[Forge 26.4.1 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_26.4.1.html),
[Fabric's 26.3 example](https://github.com/FabricMC/fabric-example-mod/tree/26.3).
Dependency versions are pinned; there is no automatic claim to support later
Minecraft releases.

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
