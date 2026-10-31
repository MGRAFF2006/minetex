# Targeted post-reload visual correction

Both real 26.3 clients now visibly show fitting sign math after the native
forced-Unicode/`de_de` resource reload. The two old sky/ground images remain
rejected controls with their original hashes. Parent integration, independent
final review and CI were still pending at this runtime checkpoint; no
release/backport claim is added. The later [source-only main integration](../integration/README.md)
preserves the tested inputs and is recorded separately.

Runtime source: `cdca08557a02d4dacad499614f0b8ed6b030503e`, a normal descendant
of preserved `e7d4735e493b271d79109169852e94aaf25c2714`. Changes are confined to
the fixture camera/capture flow, its completed-frame observation and the targeted
runner. Production remains byte-for-byte at source
`952bfd88d2381da65765ff81675ee655a06e1500`. Default fixture paths and assertions
were retained; the earlier broad suites were not repeated.

The targeted mode reuses the existing glowing-white FIT fraction at 2 m. After
native font/language reload completes, it restages server and client eye
positions, waits for the native camera to match, and requires completed world
frames observed after `LevelRenderer.endFrame()`. The existing world oracle
requires actual custom glyphs, native prepared bounds, uploaded raster ink and
positive screenshot ink in the actual projected formula rectangle.

| Loader | Completed world frames after reload | Old image ink | New image ink | Positive capture |
| --- | ---: | ---: | ---: | --- |
| Fabric | 25 | 0 — rejected | 43 | [Post-reload fraction](fabric-reload-visual.png) |
| Forge | 25 | 0 — rejected | 43 | [Post-reload fraction](forge-reload-visual.png) |

Both use the fresh native projected box `(629, 335)` through `(649, 379)` in a
1280 × 720 image. The **same** oracle and box reject each actual old image before
accepting the new one; no separate weak negative path is used. Both new
original-size PNGs were visually inspected: native prose and the fraction are
visible inside the face without overlap or clipping. The `.rows.txt` files
record actual native coordinates/bounds; per-loader JSON records positive and
negative PNG hashes. `REJECTED-*.png` are unmodified copies of the old images,
not replacements or successful math evidence.

Run with an existing baseline directory containing the two original
`{fabric,forge}-lifetime-healthy-reload.png` files:

```sh
MINETEX_SIGN_RELOAD_BASELINES=/absolute/preserved/sign-runtime \
    bash scripts/verify-sign-reload.sh
```

Both fixtures compiled against warm cached 26.3 game sources before clients ran
serially. Backend remains software Vulkan llvmpipe with the same recorded
LLVM 20.1.2 / Mesa 25.2.8 driver; there is no OpenGL claim. Existing limits about
17 m outline selection, dim unlit text, fixture-selected filtering and
server-provided matrices remain unchanged. This correction proves the established
glowing FIT case after reload, not arbitrary fonts or universal readability.

All original 771 export hashes were reverified and preserved. This separate
export has 19 checksummed entries, totaling 1,886,796 bytes including its checksum
inventory. Its original [manifest](manifest.json) SHA-256 is
`72261edfc7336b7457365b341b3b0c9c15afed4c504ad705f1977c243507ca15`;
[checksums.json](checksums.json) covers logs, native row traces, reports, positive
and rejected PNGs, window metadata and the exact 431-file source inventory.
[closure.json](closure.json) adds the later visual inspection and confirmed stop
without changing those exported files. Existing shipping JAR hashes still match
the original sign-world build; no normal release rebuild was needed.

One additional authorized 4 GiB / 900-second window was used on the same sandbox.
Job PID 15974 exited successfully. The box was confirmed **stopped** at
2026-10-31 02:27:35.709 Europe/Berlin, before its 02:38:40.834 expiry, with its
snapshot retained. No second loop, extension, new machine, cold preparation or
dependency download/install was used.
