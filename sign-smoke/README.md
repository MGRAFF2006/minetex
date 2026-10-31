# Latest sign source checkpoint

This is development verification for Minecraft 26.3 only. The source and offline
contracts do not establish game support or world readability. The game-dependent
implementation and fixture still require compilation and real Fabric/Forge runs.
No Boat window has been started for this sign work.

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
are cached-font measurements, not yet real-editor proof. Matrix examples require
server-supplied components and imply no matrix-authoring capability.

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

## Current acceptance list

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

The dedicated fixture is being implemented in `sign-smoke`; lifecycle/failure
and editor/command stages must be present and executed before those items can be
claimed. `-PsignSmoke` is latest-only and uses `run/sign-smoke-26.3`. Its package
and mixin configuration must be absent from release JARs and manifests.
