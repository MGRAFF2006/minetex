# Books, lecterns and signs: behavior and evidence

## Inline book and lectern pages (26.3 and later)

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
The [texture-cache regression](../assets/inline/26.3/texture-cache/verification.json)
reproduced 128 distinct keys before the fix; both loaders now use 64 keys across
128 book reopenings, with 128 fresh font identities. The book/lectern, chat and
original reader/compiler flows also passed again after this correction.

The additional retained pixel storage is bounded by 16 MiB of Java raster images
(registry plus renderer cache), 8 MiB of native image pixels and 8 MiB of GPU
texture pixels. Shared images can reduce that total; object overhead and temporary
JLaTeXMath rendering allocations are additional. The separate
[inline fixture](../inline-smoke/README.md) passed on both isolated 26.3 development
clients; its [captures, source hashes and regression status](../assets/inline/26.3/checkpoint.json)
record the tested scope. These captures use llvmpipe software Vulkan and do not
establish OpenGL or older-target book support.
The fresh [original reader/compiler regression](../assets/inline/26.3/compiler-original/compilation-verified.json)
also passed on both loaders using the unchanged 12 pt/booktabs fixture and
existing cached public TeX assets. The earlier 11 pt attempt remains a rejected
diagnostic, separate from this accepted original-input proof.

Vanilla's fixed book controls can fall below the viewport at very large GUI
scales. The forced-Unicode/requested-scale-3 capture at 1280 × 720 demonstrates
this existing limit: page math stays bounded, but navigation controls are
offscreen. This slice retains those controls and does not promise navigation
at every GUI scale.

## Inline sign math (26.3 and later)

MineTeX renders bounded inline math on both faces of standing, wall,
ceiling-hanging and wall-hanging signs in 26.3, 26.4 and 26.4.1. The paragraph
below describes the original 26.3 evidence; the [26.4 record](../assets/26.4/README.md)
covers the reruns on all three versions.

PR #30 merged it after independent
final review and a passing CI build matrix. The client runs described here used
the pre-merge source revisions. The [integration record](../assets/signs/26.3/integration/README.md)
confirms that the audited 26.3 sources, resources and fixture inputs match those
revisions byte for byte; the Forge build file differed only in two legacy version
lists that exclude 26.3. Through `844f793`, later changes left the 26.3 source
selection and packaging rules unchanged. That evidence covers no merged head,
and this development evidence does not establish released support.
[The fixture contract and local evidence](../sign-smoke/README.md) describe the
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
claim follows from these runs. [Checkpoint and hashes](../assets/signs/26.3/README.md).
