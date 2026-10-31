# Private Minecraft 1.17.1 source candidate

**Preparation only; not built, client-tested or supported.** This private layer descends from audit `a8359aef593ce8fff3185631b796b1596816c0e5` / published1.18 base936c808. No published/frozen head, untracked prototype, backing symlink or accepted image is changed. Both cloud runners remain stopped; this layer authorizes no compute, push, PR or watch.

Exact provisional target is Minecraft **1.17.1**, Forge **1.17.1-37.1.1**, client/compiler **Java16**. Installer SHA1 **356db842e0f316d37f566dfa8e0742230c36b094** agrees between the official page and independent sidecar; [source audit](../audits/1.17.1/README.md) records provenance. Declared MCP1.17.1-20210706.113038 uses FF1.5.498.12 and Vignette0.2.0.10. No tools, installer, JDK or game binaries were downloaded here.

The fresh resource-only roots `mc1171-config`, `mc1171-smoke` and `mc1171-production-smoke` override only three Mixin JSONs (JAVA_16/minVersion0.8.4), exact fixture TOML and expected-target JSON. Every other Mixin value, client list, required/defaultRequire and refmap is preserved. The catalog is a private provisional entry. Only two existing Forge composite-module predicates append exact1.17.1. The Bootstrap export allowlist remains exact1.18.2/1.18.1/1.18; the native1.19 development repair remains exact1.19. Resource-pack format remains derived by the existing helper from the actual resolved target's version.json, not guessed here.

Production8 and named19 selected Java files are byte-identical to the audit base. Production-fixture21 differs in just the existing shared `ProductionProbe`: remove Java17 HexFormat and encode each actual SHA256 digest byte as two lowercase nibbles; replace static JsonParser.parseReader with the old public instance parse(Reader). Streaming, actual physical ModFile lookup/hash, expected schema/type checks, exceptions and all native assertions remain unchanged. No new Java overlay, copied Probe, helper framework, renderer/core/common/Harness/Bounds/collector edit, global classpath/dependency force or GameVersion workaround.

## Offline proof and reproducible recipes

Run only with an existing local JDK17 and cached Gson; all generated classes, stubs and files live under `/tmp`:

```sh
python3 compat/mc1171-production-smoke/tests/test-production-probe.py \
  --repo . --java-home /path/to/existing/jdk17 \
  --gson /path/to/cached/gson-2.14.0.jar \
  --out /tmp/minetex-1171-prep/production-probe.json
python3 compat/mc1171-production-smoke/tests/check-source.py \
  --repo . --out /tmp/minetex-1171-prep/source-inventory.json
```

The first test compiles and invokes the **actual whole old/new Probe's private methods**, with fail-on-call external game/Forge stubs. Old actual source rejects `--release16` because HexFormat is unavailable; old `--release17` and new `--release16` compile. Five physical-file hash cases include empty, abc, a leading-zero digest, all byte values and data across the8192-byte streaming boundary; missing-file and directory errors retain behavior. Nineteen parser/resource cases compare old/new results and exception classes/messages: valid/reordered input, missing/extra fields, wrong primitive/compound/null/root types, malformed/trailing JSON, absent resource, duplicate keys and schema-valid different/empty version strings. These last cases intentionally retain the existing parser/schema behavior; exact running target equality remains in the unchanged `verify` caller.

Observed **PASS** under Temurin17.0.20.1+1 and cached Gson2.14.0. New class major60 proves Java16 API targeting, **not actual JDK16 execution**. Gson2.8.0 runtime and real game/Forge ABI were not exercised; external stubs are not native API proof. No native clients, weaving, AP/SRG build, game execution or core tests ran. The normalized whole-Probe check permits only the two approved localized changes; the source test binds the exact catalog/resource/root diff and actual selected counts **8/19/21 Java +1/2/5 resources**.

`check-source.py` writes the complete current **actual local** path/size/SHA vector for selected source/resources, core/tests, both loaders, root/Gradle/scripts, inherited probes and these owned tests. Its count is discovered, never assumed65. This is local preparation evidence, not an executed remote/final inventory. Regenerate after final files change and retain the actual output bytes.

## Closed future gates and direct regression

A separate parent execution checkpoint is required. No current native API or semantic assumption is accepted from source similarity:

- Use actual JDK16 compiler/client and actual target Gson2.8.0 after recording declared/effective resolution; do not force Java17 or newer Gson. Verify external GameVersion.getId ABI. Actual Slime0.2.1 classfile minimum/Java16 execution is a gate, not assumed from its prior Java17 runs.
- Normal public preparation/build zero, complete clean actual FF.12 log/archive and strengthened completion guard; main/fixture AP/refmaps/SRG/private critical references; package metadata, exact generated resource format, core/library/font bytes, notices and no fixture leaks. Do not generalize1.19 repair or compensate shipping code for incorrect prepared game data.
- Positively establish genuine installed per-class JAR/class identity through actual path/filter/SecureJar/UnionFS resolution. Compare native vanilla, prepared named Forge and installed SRG complete getHeight owners/names/descriptors/opcodes/non-CP operands/constants/branches with actual mapping rows. No base-unique or constant-pool-shape shortcut.
- Both actual native variants must prove initial-vs-later constructor/Consumer wiring and original-first per-instance/noCatch behavior, drawShadow arguments/return, old font boolean mode/matrix identity and native GUI caller pose. Natural Title/no LoadingErrorScreen remain authoritative runtime gates.
- Positively match spacing3render+1style/untouchedheight, page0/.5/1 budgets and the same native nonzero-ID refresh deletion bug before reusing inherited correction. Preserve raw list equality, actual Component/ID73/time/source/style/fresh replacement/rescale, original Options values, focused style, viewport/wrapping/clear. GUI signature/tag attachment is absent from this fixture's native record; no transport claim or fabricated metadata.
- Actual inherited five-path main/core/three-library group and complete317-entry byte oracle, wrapper35/viewport13/options/hooks receipts. Capture actual Java16 smoke/normal topology and probe packaged Bootstrap0.1.17/Slime ordinary lookup without invoking Bootstrap.main/handle. Baseline success needs no flag; a real narrowly repaired export failure routes root for a separate public run-only commit. Preserve the target's ten vendor tokens/seven modules/program args/properties; no private-JDK opening.
- After every closed gate, exact1.17.1 genuine installed production/SRG plus both named/full verifier, actual loaded physical JAR hash and all unchanged visible/native assertions; individually inspect all three captures.
- **Approved direct regression is rebuilt1.18 genuine installed production only**, with known unchanged main SHA256 `7179e1a1eb7fdcac256a4111b8c54854e23a19251c4d60245518b08fb35bf2ed` and newly measured fixture hash. Do not substitute1.18.1 or rerun named/newer suites merely by ceremony. Any additional shared change needs a new scoped decision.

Future export must require the **actual complete final remote inventory file** and every helper receipt as existing nonempty files, plus final selected-source readback, commands/logs, stage identities, physical hashes and individual captures. Enumerate the actual owned recipe folder separately from monitor output, create/validate the complete manifest before stop, and verify host copies against it; do not silently omit a folder or reconstruct a missing file under an old hash. The accepted1.18 inventory gap remains explicit and unchanged. Export to separate host `/tmp` after root>=10GiB check; never overwrite accepted read-only PNGs or symlinks. Parent owns compute authorization, acceptance, final review, CI and publication. Hold after this source checkpoint; no next target.
