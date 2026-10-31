# 26.3 sign implementation evidence

This checkpoint records local implementation verification. Main source
integration is now complete; independent final review and CI remain pending.
The [static integration record](integration/README.md) binds unchanged selected
inputs to the earlier runtime proofs without claiming another client run.
This makes no released
support or backport claim. [Display/lifetime contracts and recipes](../../../sign-smoke/README.md)
describe the exact scope. The original post-reload visual gap below was closed
by a separate [targeted fixture follow-up](reload-visual/README.md); the original
checkpoint, captures and 771-entry checksum inventory remain unchanged.

Production is frozen at `952bfd88d2381da65765ff81675ee655a06e1500`, above the
accepted book base `73fe2122d8a90eb35fbe5580b5c69a8698c06325`. Later commits change
only fixtures/reports. Final runtime source is
`5c7725caaa22284cf9c83d5dd41738c5f9046c04`; its 410 input files were hash-verified.
The enclosing evidence commit changes documentation and evidence only.

Both loaders passed 64 base world captures, 88 detail captures, 28 actual
interaction captures, and a separate lifetime process. Positive math cases
require custom glyphs, native bounds and visible ink; raw cases compare actual
native sequences and row positions. Lifetime gates include actual queued late
preparation, entry/byte exhaustion, 129 retirement cycles using 128 native texture
IDs, resource reload, native panorama success/failure, permanent poison across
world replacement, and final native renderer shutdown cleanup. See the per-loader
JSON files and [checkpoint.json](checkpoint.json).

Visual review covered all 64 + 88 + 28 states per loader through contact sheets,
with selected full-size originals checked. **The normal healthy-reload screenshots
miss the sign.** Native post-reload preparation, alternate-font bounds/no overlap
and same live texture view assertions passed, but a clear image showing math
after that reload was unverified in this first checkpoint. Panorama images
exercise the direct render and retirement path; they did not close that gap.
The follow-up now rejects the original sky/ground images and supplies clear
positive post-reload math captures on both loaders, without rewriting this proof.

Selected originals, unmodified from the full export:

| Capture | What it shows |
| --- | --- |
| [Fabric standing, 2 m](fabric-standing-fit-front-2m.png) | Fraction and native prose inside the face |
| [Forge ceiling hanging, 2 m](forge-hanging-fit-front-2m.png) | Integral in the smaller face |
| [Forge wall hanging back, 2 m](forge-wall-hanging-fit-back-2m.png) | Server-supplied matrix; no editor-authoring claim |
| [Fabric overwide A beside valid B](fabric-standing-refused-with-valid-front-2m.png) | Whole-face original vanilla fallback |
| [Fabric hanging back editor](fabric-interaction-hanging-back-width-checked.png) | Native raw source selection and unchanged width validation |
| [Forge red glowing text](forge-standing-fit-red-front-2m.png) | Native color/outline policy; matching `.rows.txt` records actual bounds and light |

Both clients used software **Vulkan**, device `llvmpipe (LLVM 20.1.2, 256 bits)`,
driver `1.4.318 llvmpipe Mesa 25.2.8-0ubuntu0.24.04.4 (LLVM 20.1.2)`.
There is no OpenGL claim. Captures use FOV 70, 1/2/4 m and 35-degree views;
distant/third-person outline states do not establish readability. Unlit night
text is dim. Supported fonts were default and forced Unicode; arbitrary font
packs or alternate rendering mods were not tested. Filtering uses a fixture-only
native branch override with server propagation, not an account-settings test.
Support-free wall backs isolate rendering rather than block placement/survival.

Affected regressions passed on both loaders: 128-session book texture stress,
28-state actual book/lectern flows, 26.3 chat/package, and unchanged original
12 pt/booktabs reader/compiler UI flows using existing cached TeX assets. The
8 core and 17 document test XMLs are green; unchanged tasks were UP-TO-DATE.
All 22 document classes and the bundled worker are byte-identical to the
previous accepted compiler artifacts. Both final shipping JARs exclude fixtures
and match the initial sign-world build exactly:

| Loader | SHA-256 |
| --- | --- |
| Fabric | `ee3ad7a3c1f034558ade42e4e7cdaf175f9ae3664b4992bd761ce7e9b4dde488` |
| Forge | `053eaf7634221c609c3a18212879e15cfce9923ab56a77428bbed57f94cce4eb` |

Two rejected fixture diagnostics remain in the full export. The first saved
world reopen timed out at the native experimental confirmation; the fixture now
matches that exact native class/title and clicks its real continuation button,
retaining all earlier assertions and adding a 28th capture. A detail report then
duplicated screenshot filename prefixes after all 88 game assertions passed;
the script now checks the exact full filename set and fresh log entries. No
production change or weaker assertion was used for either repair.

The original full export contains 771 checksummed entries, including logs,
all raw captures, source inventories, unit XMLs and both JARs.
[export-checksums.json](export-checksums.json) preserves its complete inventory;
[export-manifest.json](export-manifest.json) is the unchanged original manifest
with SHA-256 `871f7b5dde8d85363d8e9dc79ee921423908b678dd88bf75e7ee06d362f7d78f`.
All 771 hashes were reverified after host export. `checkpoint.json` adds the
later visual finding and confirmed sandbox stop without altering the original
evidence. Selected originals here have their export paths and hashes recorded
there. The full export remains with the parent handoff; this Git subset is small.

This first checkpoint used one authorized 4 GiB window. The sandbox stopped at
2026-10-31 02:10:26.990 Europe/Berlin, before its 02:16:30.464 expiry, with its
snapshot retained. No additional window, cold game/toolchain preparation,
dependency installation or network TeX warming was used for that checkpoint.
The separately authorized targeted reload window is recorded in its follow-up.
