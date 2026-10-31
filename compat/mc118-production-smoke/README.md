# Private Minecraft 1.18 chat proof

Exact Forge 38.0.17 / Java 17, Fabric named, Forge named and genuine installed
Forge production/SRG clients passed, including the full version verifier. All
three 1280×720 captures were individually inspected and are byte-identical.
The [capture](../evidence/1.18-chat.png), [verification record](../evidence/1.18-verification.json)
and [actual loaded-ModFile report](../evidence/1.18-runtime.json) describe this
private result. Parent acceptance, final independent review and CI remain pending.

Executed code: `d0217abb44179929f21816d0063b1c074addcc7e`, tree
`70c1a0fa03854610a6f2e9526973b9914d8dcd1d`. This documentation is a later
non-runtime change. Selected Java remains byte-for-byte equal to the verified
1.18.1/1.18.2 family: 8 production, 19 named-fixture and 21 production-fixture
files. Exact target metadata and the existing module selectors select 1.18;
the parent added only the proved development launcher flag and preparation guard.
No parser, shared fixture, geometry or production Java changed.

The real clients passed natural TitleScreen/loading-error guards, raw component,
list, ID 73 and timestamp identity, fresh ID replacement versus rescale behavior,
Options identity/values, page cases at saved spacing 0/0.5/1, focused style lookup,
actual glyph geometry/viewport, wrapping and clear/font cleanup. This old GUI
record has no stored signature/tag attachment; the proof makes no GUI-attached
signature preservation or network transport claim. Documents/signs are outside
this chat slice.

## Evidence limit: final inventory file was not exported

The immutable export has 190 payloads plus its manifest. Its bundle SHA256 is
`cb58f940aff6d5a4868126f45f463a72200d3e16fc93cd422d71942de48d53b7`.
The exporter included the `1.18-capacity-execution` monitor folder but omitted
`118-capacity-execution`, which held the exact final source inventory and some
helper receipts. The missing remote inventory's measured SHA256 is
`398f51bb3241ffcac612637b62c0c18e6c62d5aa8bf54ee99e9fc15382c255fa`.
Its bytes are **not** in the export.

Available actual bundle records are:

- `1.18-capacity-execution/input-inventory-before-build.json`: full 65-path/hash
  inventory at `1fc538b`, before the root development flag change.
- `reports/1.18-preclient-passed.json`: final `d0217ab` checks/hash summary.
- `reports/1.18-postexecution-input-attestation.json`: actual final 65-source and
  45-recipe checks passed; it records the missing inventory hash, not full lists.

The [local expected bindings](../evidence/1.18-local-expected-inputs.json) are
explicitly local reconstruction from staged inputs/current Git. They are not
presented as the missing remote inventory. Actual bridge 88/86 outputs and hook
34 output also remain in the omitted folder; the actual wrapper-35 output was
separately exported and reviewed. Runtime/preclient summaries record those gates.

One supported stopped-snapshot path extraction failed with HTTP 404 on chunk 1.
A local name-filter read of its cached partial layer reached tar EOF without
recovering the requested files. No recovery resume or network retry occurred.
This gap remains explicit for the parent's weighted evidence review.

## Native identity and launcher checks

Actual vanilla mapped by Loom, prepared/recompiled named Forge and genuine
installed SRG are distinct stages. Complete `getHeight` instructions, branch
structure and resolved owner/name/descriptor identities matched across them.
Other native drawing, matrix, GUI caller, spacing and ID-flow gates passed.

An initial base-first broad audit is retained as **SUPERSEDED**. The corrected
proof uses the actual production handler, SecureJar and UnionFS entry resolution:
Minecraft/Gui/Util come from the patched Forge client; ChatComponent uniquely
comes from the base SRG jar. The independent callback read cleared wiring but
identified two missing resolver bodies. The parent checked both supplements
before releasing the static gate. Actual clients subsequently passed weaving,
natural TitleScreen and loading-error checks. No native classes were rewritten.

The actual Bootstrap 0.1.17/Slime probe reproduced ordinary lookup failure and
success with only the narrow package export; private JDK lookup stayed
inaccessible. The probe never invoked Bootstrap main or the returned handle.
Final 1.18 smoke/normal captures retain ten vendor JVM tokens/seven modules and
exact vendor arguments; only the existing smoke fixture/window suffix differs.
1.18.1/1.18.2 positive and 1.19 negative captures passed. Real clients used no
capture-stop provider. No newer game suite was needed for unchanged Java.

## Recorded recipe and resources

Preparation first failed on 8 GiB: the kernel killed ForgeFlower with exit 137,
not a Java heap exception. The 512 MiB parent-heap proposal was never run. A
later 12 GiB available-memory gate was a parent error, preserved as a historical
hold rather than a capacity failure. The corrected fixed workload gate was 8 GiB.

The single corrective preparation passed on the same 16 GiB runner using the
original profile below, explicit MCP `--decompile-memory 4G`, CPU 2 and one worker.
Actual JVM flags were measured. The 92 scoped samples recorded a kernel job-scope
peak of 5,794,603,008 bytes, minimum sampled VM availability 8,548,110,336 bytes and
zero memory events. These observations are not a memory guarantee for other targets.
The failed exact cache subtree was moved intact to owned quarantine, not deleted.

Commands below record the recipe; cloud execution requires a separate checkpoint.
Use existing JDK 25 for Gradle and JDK 17 for clients.

```sh
export JAVA_TOOL_OPTIONS=-Xmx1G
export _JAVA_OPTIONS='-Xms32m -XX:ActiveProcessorCount=2'
export GRADLE_OPTS=-Dorg.gradle.jvmargs=-Xmx900m
./gradlew build -Pminecraft_version=1.18 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar -PproductionSmoke \
  -Pminecraft_version=1.18 --no-daemon --max-workers=1
python3 scripts/check-forge-preparation.py 1.18
python3 scripts/check-forge-srg.py 1.18
python3 scripts/check-forge-srg-fixture.py 1.18
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.18
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.18 \
  --client-root "$CLIENT_ROOT" --profile 1.18-forge-38.0.17 --java "$JAVA17" \
  --artifact forge/build/1.18/libs/minetex-forge-1.18-0.1.0-srg.jar \
  --fixture forge/build/1.18/proof-fixtures/minetex-production-smoke-forge-1.18-0.1.0-srg.jar \
  --evidence build/smoke/1.18
bash scripts/verify-version.sh 1.18
```

The original guard did not reject the kernel-kill footer. An intermediate root
fix used the wrong sibling archive path and was blocked by independent review;
only corrected `1fc538b` was activated. Its seven tests cover the actual nested
output path and interrupted/missing/invalid/no-Java output.

A successful normal producer, fresh clean internal log, valid nested
`decompile/decompile.jar`, native parity and runtime checks support preparation
acceptance. The guard alone does not prove archive completeness or producer
cache metadata. The same sandbox was explicitly stopped at
`2026-10-31T05:00:41.994Z`, still configured LARGE 16 GiB/8 vCPU, with snapshot
verified and no owned Java/Xvfb jobs remaining. No push, PR or support promotion
was performed by this implementation child.
