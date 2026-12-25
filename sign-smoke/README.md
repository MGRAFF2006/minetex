# Sign client fixture

The [26.4 record](../assets/26.4/README.md) lists the latest runs, on 26.3, 26.4 and
26.4.1. Everything below describes the original 26.3 checkpoint.

This was development verification for Minecraft 26.3 only. Both real Fabric and
Forge clients compiled and passed the local runtime assertions below. Main
source integration merged in PR #30 after independent final review and CI.
The [integration binding](../assets/signs/26.3/integration/README.md) distinguishes
static source identity from actual client execution. This checkpoint
does not establish released support or general world readability. The single
full compute window and the authorized narrow reload follow-up both ended with
their sandbox stopped.

## Display contract

The per-face hook is `AbstractSignRenderer.submitSignText`. Its caller supplies
the unchanged standing, wall, ceiling-hanging and wall-hanging front/back poses.
Plain faces and any whole-face fallback execute the original vanilla method.
Stored components, sign packets, editing and command execution remain raw.

Converted faces use 16 logical pixel math and the native 90×40 or 60×36 budget.
Each nonempty source row receives at least its native 10/9 pixel height and its
actual prepared glyph/effect/outline envelope. Only exactly empty strings in the
selected raw filtered/unfiltered view donate rows; spaces remain nonempty.
Remaining pixels are shared among the original empty rows, with remainder pixels
going to the earliest empty rows. Converted faces can move prose baselines;
prose size and source order remain unchanged.

Measurement uses current native prepared glyphs, effects and empty areas, plus
the actual eight-copy outline for glowing signs. Reserving the outline at all
distances prevents layout changes at the native 16 m outline threshold. Drawing
retains native integer advance-based centering, dye darkening, black-glow special
color, lighting/fullbright, polygon offset and native outline visibility.

Once any row converts, any row requiring multiple native split lines, a centered
overwide envelope or an overflowing face falls back as a whole. This includes a
raw-refused overwide formula or unchanged overwide prose beside valid math.
Faces with no conversion retain vanilla's first wrapped line exactly.
Unsupported/malformed/oversized tokens retain raw source. Residual
obfuscated prose on a converted face also causes whole-face fallback because
deferred random glyph selection can differ from the measured glyph. Plain
obfuscated faces retain vanilla behavior. `SignText.renderMessages` never stores
converted font IDs; every submission reads fresh `getMessages(filter)`.

The editor's existing raw-source width limit is unchanged. Default ASCII source
measurements were 57 px for `\(\frac1i\)` and 61 px for `\(\frac12\)`.
The first fits both native widths; the second fits standing signs only. These
were also checked through actual editor input on both loaders: 57 px was accepted
on both sign widths, while 61 px was accepted on standing signs and rejected on
hanging signs. Matrix examples require server-supplied components and imply no
matrix-authoring capability.

## Registry and retirement contract

SIGN has 128 entries and 8 MiB of registered raster data, finite
`minetex:sign-texture/0..127` texture IDs and fresh `minetex:sign-font/` IDs. It
reuses the existing Entry/GPU implementation. Chat and the 64-slot book pool keep
their existing APIs, limits and cleanup. Admitted attempts count even if the
containing face later falls back. Entries survive chunk unload; new formulas
fall back after the world-session budget is exhausted, with no eviction.

The separate renderer cache is limited to 128 entries/8 MiB. Additional retained
pixel storage is conservatively at most 24 MiB CPU (registry images, renderer
cache and native upload pixels) and 8 MiB GPU, excluding object/driver overhead.
Rasterization can temporarily produce at most one additional 1 MiB image under
the existing core dimension guard. Exhausted registration is rejected before
parsing; raster byte and width checks precede native/GPU allocation.

Both audited native calls to `GameRenderer.renderLevel()` are wrapped: the
normal call in `GameRenderer.render`, and the direct call in
`Minecraft.grabPanoramixScreenshot`. The original receiver runs exactly once.
An unsuccessful return permanently poisons SIGN admission in `finally`, while
the identical original throwable propagates. Queues are not reset.

Teardown retires at HEAD of `disconnect(Screen,boolean,boolean)` and
`clearClientLevel(Screen)`; replacement retires before `setLevel(ClientLevel)`
and activates only after successful return. Pending retirement blocks new-session
admission. Retired font lookup and textures remain available for late preparation.
Live plus retired entries share the same budget.

`Minecraft.renderFrame` HEAD/RETURN counters track nesting. Only the actual AFTER
`LevelRenderer.endFrame()` marker at outer depth one marks completion; no-op and
nested frames cannot do so. Retirement requires that successful outer RETURN,
both depths zero and no poison. A missing RETURN makes retirement fail closed;
it does not separately lock admission. The explicit world-exception poison is
the admission lock; native non-world frame failures escape the client loop. Successful
direct rendering waits for a later completed outer frame. A caught world-render
failure retains bounded resources through title frames, reload and world
replacement, so sign math can remain raw until restart. Final shutdown releases
even poisoned resources before TextureManager closes, after both renderers close.

## Offline checks

Run `bash scripts/verify-sign-contracts.sh` with an existing Java 17+ JDK. It uses
128 MiB compiler/runtime limits, compiles the actual pure production classes and
downloads nothing. The geometry probe tests negative bearings, source-order
spacing, exact hanging fits, overflow and deliberate prose reflow. The lifetime
probe tests no-op/nested/direct frames, original throwable identity, permanent
poison, pending world replacement and shutdown admission. These checks do not
exercise Minecraft font preparation, GPU views or world rendering.

## Local runtime acceptance

The single acceptance list below passed its executable assertions on both
loaders. The original reload image limitation and its targeted correction are
recorded separately below.

- Both real 26.3 loaders: natural Title startup, isolated integrated world,
  actual front/back text on all four sign variants, fixed FOV and 1/2/4 m plus
  oblique views; record software graphics backend and readability limits.
- Positive fraction/script/integral and server matrix cases must require custom
  glyphs, native main/effect/outline bounds and visible ink. Plain/raw/overflow
  cases compare native sequences and row positions; they must not accept an
  always-fallback implementation.
- Dye/glow, day/night, native outline threshold/spyglass, fonts/language/reload,
  filtered text, unsupported/oversized/overwide/crowded faces and domain exhaustion.
- Actual editor raw-width acceptance/rejection, edit/select/copy/save/reopen and
  benign server command behavior; no editor or packet redesign.
- Chunk reload, actual world replacement/disconnect, queued late font lookup,
  finite texture-slot reuse, successful direct rendering and caught world-render
  failure retaining resources through later frames until shutdown.
- After shared registry changes: both 128-session book texture tests, complete
  book/lectern, chat and original reader/compiler regressions. Keep software
  Vulkan evidence explicit; no OpenGL or universal readability claim.

Run these serially with the cached exact 26.3 game/toolchain and an isolated
software graphics session:

```sh
bash scripts/verify-inline-signs.sh 26.3
bash scripts/verify-sign-profiles.sh details
bash scripts/verify-sign-profiles.sh interaction
bash scripts/verify-sign-profiles.sh lifetime
```

Pass `26.4` or `26.4.1` as the last argument for those versions; the default is 26.3.
`-PsignSmoke` needs a document-mode target and uses `run/sign-smoke-<minecraft>`. Its package and mixin
configuration were absent from both final release JARs and their metadata.
The first recipe captured 64 world states per loader. Details captured another
88 per loader; actual editor, command, filtering, chunk and saved-world flows
captured 28. Positive world cases require custom glyphs, uploaded texture ink,
native bounds and screenshot ink, with blank negative controls. Raw cases compare
the native sequences and row positions, including refused-overwide A plus valid
math B and plain-overwide/no-conversion controls.

The lifetime process observed actual queued text and native late preparation,
128-entry and 8 MiB refusals, 129 render/retire cycles using 128 native texture
IDs, real resource reload, native direct panorama success and a caught native
panorama failure. Poison survived title frames, reload, disconnect and world
replacement. Its PASS marker was written only after both native renderers closed
and production shutdown released every tracked font/view.

Both clients used Vulkan on `llvmpipe (LLVM 20.1.2, 256 bits)`, driver
`1.4.318 llvmpipe Mesa 25.2.8-0ubuntu0.24.04.4 (LLVM 20.1.2)`. The 1/2/4 m and
35-degree captures use FOV 70. Very distant and unlit night text is small or dim;
17 m/third-person states prove native outline selection, not readability.
Wall variants have support-free backs to isolate rendering, so these fixtures
make no placement/survival claim. Filtering uses a fixture-only native branch
override and actual server propagation, not an account-settings test.

All 64 + 88 + 28 captures per loader were visually reviewed using contact sheets,
with selected original-size images checked separately. The healthy reload
screenshots show sky/ground rather than the sign, so they do **not** provide
visual math evidence. The reload assertions instead observe actual post-reload
native glyph preparation, alternate-font row bounds/no overlap, and the same
live DynamicTexture view. Subsequent six-face panorama captures exercise direct
rendering and queued retirement; they do not replace a clear post-reload math
image. These original captures remain rejected/limited evidence.

The fixture-only follow-up at `cdca08557a02d4dacad499614f0b8ed6b030503e`
closes that gap. It reuses the established glowing-white FIT fraction at 2 m,
performs the same actual forced-Unicode/`de_de` resource reload, then restages
server and client camera positions. A dedicated marker after native
`LevelRenderer.endFrame()` requires genuinely completed world frames, fresh
submitted custom glyphs and native bounds before screenshot capture. The exact
existing world ink oracle is applied both to the preserved old sky/ground image
and to the new image at the new native projected formula bounds.

Both loaders rejected their old image with zero white ink pixels and accepted
their new image with 43, after 25 completed world frames. Both new original-size
images were visually inspected: prose and fraction are visible inside the face
without overlap or clipping. [The follow-up proof](../assets/signs/26.3/reload-visual/README.md)
records positive and negative PNGs, native row traces, fresh logs and hashes.
Run only this targeted mode with:

```sh
MINETEX_SIGN_RELOAD_BASELINES=/absolute/preserved/sign-runtime \
    bash scripts/verify-sign-reload.sh
```

The baseline directory must contain the unmodified
`fabric-lifetime-healthy-reload.png` and `forge-lifetime-healthy-reload.png`.
The mode is selected only by `MINETEX_SIGN_RELOAD_VISUAL=1`; default world,
detail, interaction and lifetime modes keep their existing paths and assertions.
No production code changed, so the earlier broad runtime and regression results
remain tied to their original revisions; they were not rerun for this correction.

Both 128-session book texture tests, both complete 28-state book/lectern flows,
both 26.3 chat regressions and both unchanged original 12 pt/booktabs
reader/compiler UI regressions passed after the shared registry changes.
Passing XML for 8 core and 17 document tests was retained; those unchanged tasks
were UP-TO-DATE, not newly executed. Final shipping JAR hashes match the first
world checkpoint, and all 22 document classes plus the PDF worker match the
earlier accepted compiler artifacts byte for byte.

Runtime/source revisions, artifact hashes, selected captures, rejected fixture
diagnostics and the complete exported checksum inventory are recorded in
[`assets/signs/26.3`](../assets/signs/26.3/README.md). Production has not changed
since `952bfd88d2381da65765ff81675ee655a06e1500`; later runtime checkpoints contain
fixture/report fixes only. Broad runtime source is
`5c7725caaa22284cf9c83d5dd41738c5f9046c04`; the later targeted visual correction
is fixture-only and preserves those checkpoints and their original evidence.
