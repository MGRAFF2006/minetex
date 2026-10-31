# Source-only integration onto accepted main

The sign branch normally merged authoritative main
`430b4bcd525f03703d167652b1f8f39473a6a0cf`, after book PR28 merged. It now bases
directly on main. Frozen sign checkpoints `0746899`, `e7d4735` and `952bfd8`, and
book base `73fe212`, remain ancestors with recoverable references. No history
was rewritten. Independent final review, CI and publication remain parent-owned.

The first merge `660631d8109acc9c2e17041f0315bb909bf6dce3` brought in legacy
main `e23398a`. Its only loader edits expand two literal Forge legacy version
lists; neither includes 26.3. The subsequent normal merge of main `430b4bc`
produced `ef6d77b2bd3d6346aad7e155c219943ecb595a08` with **the same complete tree**,
`b82605b06aac7a34d2f6cdd515858a0e2dc8dad0`. The main tree
`ad7f114734e3c9ccf08d09daa5038983fb9fe2b4` exactly matches the independently
computed book73-plus-legacy-main combined baseline. The enclosing evidence
commit changes documentation/evidence only.

[source-binding.json](source-binding.json) records per-file SHA-256 values and
the inspected diffs. Of 109 audited pre-merge source/build inputs, only
`forge/build.gradle` changed. Replacing its two expanded legacy-only lists with
the original lists reproduces the frozen file byte for byte. The entire
compatibility subtree is identical to authoritative main, including all 23
legacy catalog entries. Only 26.3 selects `inline/mc263`.

Selected latest Java/resources, all core/common/document helper/document-client
and loader entry/resource files are byte-identical to the production runtime
source `952bfd88d2381da65765ff81675ee655a06e1500`. All 47 audited fixture inputs
are byte-identical to frozen `0746899`, including the targeted reload fixture
from `cdca085`. Latest loader branches, metadata/fixture exclusions, book APIs,
document entry points and the native mixin configuration are retained. Existing
shipping JARs were inspected again for fixture exclusion and matching selected
mixins; their hashes remain the earlier runtime artifact hashes. **No new
merged-head JAR, build or client run is claimed.**

The tiny Java17/128 MiB row/lifetime probe ran successfully on `660631d`:
52 geometry cases and normal/no-op/nested/direct/exception/throwable-identity/
world-replacement/shutdown contracts. The later main merge has the identical
tree. This source audit is not an independent final feature/bug review.

Actual client evidence remains at its original source revisions: production
`952bfd8`, broad fixture checkpoints through `5c7725c`, and targeted post-reload
visual proof `cdca085`. The reload image gap is closed on both loaders: the same
projected ink oracle rejects old sky/ground images with 0 pixels and accepts the
new visibly bounded fraction with 43, after 25 completed world frames. See the
[full scope and original inventory](../README.md) and [reload correction](../reload-visual/README.md).
The original 771 export hashes and all 19 new export hashes were reverified;
their inventories and original manifests remain unchanged. The full original
raw export is retained for reviewer access; selected evidence and the complete
new tiny export are committed.

All material runtime limits remain: software Vulkan llvmpipe only; no OpenGL or
arbitrary font/mod/readability claim; 17 m/third-person states verify outline
selection; unlit night text is dim; filtering uses a fixture-only native branch
selection; matrices are server-provided and native editor limits remain intact.
SIGN admits 128 entries / 8 MiB with finite texture IDs and no eviction, counting
live plus retired entries. A caught world-render failure retains bounded lookup
and textures, blocks new admission and can leave sign math raw until restart.

No sandbox, Gradle build, game/toolchain download, push, PR or watch was used for
this integration. Both sandboxes remain stopped. Full large proofs remain on
their separate filesystem; this integration record is small.
