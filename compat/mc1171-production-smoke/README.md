# Minecraft 1.17.1 chat proof

Exact Forge **37.1.1**, real compiler/client **Temurin16.0.2+7**, Gson **2.8.0**:
normal build, genuine installed production/SRG, Fabric named, Forge named and the
full version verifier passed. All three 1280×720 captures were individually
inspected and are byte-identical. Independent final review and CI remain separate merge gates.
The recorded runtime proof does not authorize another compute window.

See the [capture](../evidence/1.17.1-chat.png),
[verification record](../evidence/1.17.1-verification.json),
[actual loaded-ModFile report](../evidence/1.17.1-runtime.json),
[actual preclient inventory](../evidence/1.17.1-input-inventory.json) and
[actual postexecution inventory](../evidence/1.17.1-postexecution-inputs.json).

## Executed source and the metadata failure

Normal preparation used `41accfa2056ee880dff3ac95e9e3efd380d4161d`.
Genuine installed production passed at root launcher commit
`289b64c49d9389b8eeae696f67496b31500873e7`. The first Fabric loader then rejected
its development fixture's inherited Java>=17 requirement before Minecraft startup.
The production result and the entire loader RED, commands and processed metadata
were retained before the next attempt.

Parent-approved commit `1bd443d6d88ba9a63cc3d42bba87c73a6c5ae70e` adds a target-only
Fabric fixture metadata copy with **only depends.java >=17 changed to >=16**.
Minecraft remains the original wildcard; every other field is identical. The
source check verifies the complete clone and selected path. This fixture is not
shipped and its wildcard is not a Minecraft compatibility-range declaration.
One warm resource/AP refresh and one named/full-verifier attempt passed.
All three JAR hashes and completed MCP/FF hashes remained unchanged.

The earlier production PASS is reused by exact main/production-fixture byte hashes,
not presented as a post-fix production run. That Fabric resource is absent from the
production JAR. Named/full-verifier source is `1bd443d`, tree
`af36366d960d234db6e66fd7a98b1fce19e40911`. This README and evidence are a later
documentation-only change: no client run is claimed for the later documentation
HEAD. Of the 110 executed repository inputs, only this README changes afterward; the public compatibility overview and new
evidence are outside that executed input selection.

## Scope and actual gates

Production8 and named19 selected Java files remain byte-identical to the accepted
1.18 family. Production-fixture21 changes only the existing ProductionProbe:
replace Java17 HexFormat inside its streaming physical-file SHA256 method with
two lowercase nibbles per byte, and use the legacy public JsonParser.parse(Reader).
There is no renderer, parser, core, Harness, Bounds, collector or common API edit.
Exact target resources select JAVA_16/minVersion0.8.4 and real resolved pack format7;
selected resource counts remain1/2/5. Two existing grouped-module predicates and
the separately proved public client Bootstrap package export select exact1.17.1.
The native1.19 development repair remains exact1.19.

Actual JDK16/Gson2.8.0 tests exercised the whole changed Probe's private hash/parser
methods: five physical-file cases, two I/O errors and19 parser/resource cases.
External native calls are fail-on-call stubs in that focused test; the real
GameVersion.getId ABI, native compilation and installed production were separately
verified. Earlier host JDK17/Gson2.14 old/new comparisons are source-preparation
proof, not substituted for the old-runtime checks.

ONE cold normal build passed in7m30s, with clean complete FF1.5.498.12 internal log,
valid nested source ZIP, positive completion guard and seven guard tests. Main and
fixture AP/refmaps/SRG/critical references, metadata, exact core/math/fonts, notices
and fixture exclusion passed. Core tests were UP-TO-DATE, not freshly rerun.

Native vanilla, prepared named Forge and genuine installed SRG are distinct stages.
The retained height proof compares complete resolved owner/name/descriptor,
opcodes/non-CP operands/constants/canonical branches using actual selected mapping
rows. Genuine per-class origin follows the actual changed FML handler and pinned
SecureJar/UnionFS ordered path/filter resolution, not a base-first assumption.
Initial versus reload Consumer wiring, Util success/error branches, original-first
exactly-once/noCatch semantics and later reload exclusion passed static review.
The independent review had one missing BootstrapMethods filter binding; the parent
closed it with a separate actual class/JAR/hash supplement. Wrapper35 is an actual
source/stub probe, not proof of native weaving by itself.

Actual three-mode clients subsequently passed natural TitleScreen/loading-error
and native weaving guards; raw native-list equality, original Component/source/
style/ID73/time, fresh replacement and rescale; original Options identity/values;
plain/formula/clear pagination at0/.5/1; focused style lookup; native draw geometry,
viewport, wrapping/GUI rescale and clear/font cleanup. This GUI record has no stored
signature/tag attachment: there is no GUI-attachment or network transport claim.
Chat only; legacy books/signs/documents were not exercised.

The launcher probe used actual Java16/Slime0.2.1/Bootstrap0.1.17 topology. Ordinary
lookup failed for an unexported BOOT module and passed with only the narrow package
export while IMPL_LOOKUP stayed inaccessible. Bootstrap.main and the returned
handle were never invoked. Final smoke/normal captures retained the target's ten
vendor arguments/seven modules;1.18/1.18.1/1.18.2 positive and1.19 negative captures
also passed. The temporary capture provider was absent from real clients.

## Required affected regression

The shared Probe was rebuilt and run in **fresh1.18 genuine installed production
only**, on Java17 with default JAVA_17 resources. Main SHA256 remained
`7179e1a1eb7fdcac256a4111b8c54854e23a19251c4d60245518b08fb35bf2ed`;
new fixture SHA256 is
`f6dc9ad9e898000c688f11d67980dcec31c4da4536e69b9b9b577cc15959262a`.
Its individually inspected PNG matches the frozen1.18 baseline
`993e7b276e9146f1b96d9b05c5e762f6fd20fac2453903a5c0b14dd87f9f9854`.
No1.18 named or unrelated newer game suite was run.

## Recipes and complete export

The immutable owned bundle is
`/tmp/minetex-1171-execution/1171-final-export.tgz`, SHA256
`5581cacc24a7a7311c4496085c7d030f4f41691a51f8d5b528be44d87dcbde8a`.
Its241 payloads plus manifest were all retrieved and independently size/hash checked
before sandbox stop. Manifest SHA256:
`a76921f058f8190d54141f5faa65932ae87ec38660d6b692fab0f023d65d2358`.
Extracted owned files are under `/tmp/minetex-1171-execution/final-export/`.

This export includes the **actual full remote inventory bytes**, not local
reconstruction: `final-input-inventory.json` contains110 repository inputs and45
owned recipes; `postexecution-input-attestation.json` contains the same110 input
hashes and46 final recipes. All110 matched actual local executed source before
these docs edits. Postclient recipe changes are only exporter required-receipt
checks and a new artifact/guard/inventory collector; no runtime input changed.
All final recipe bytes, helper outputs and93 explicitly required nonempty files
are present. A successful completion guard emits no output, so its unchanged empty
log is accompanied by an actual exit/script-hash receipt. The old1.18 missing398f
inventory remains explicitly unresolved; this target does not reconstruct it.

Reproduction commands and their exact recipe bytes are in that bundle:

```sh
# Actual local scope/overlay check; this is not a remote execution claim.
python3 compat/mc1171-production-smoke/tests/check-source.py \
  --repo . --expect-bootstrap-export --out /tmp/minetex-1171-local-inputs.json
# On the authorized isolated target, with recorded JDK25 build / actual JDK16 toolchain:
./gradlew build -Pminecraft_version=1.17.1 --max-workers=1 --no-daemon
# Canonical retained recipes, executed serially after all closed gates:
bash /home/user/artifacts/1171-execution/client-proof.sh  # original prodPASS + retained Fabric metadataRED
bash /home/user/artifacts/1171-execution/metadata-warm-refresh.sh
bash /home/user/artifacts/1171-execution/named-retry.sh   # verify-version.sh1.17.1; reuses bound production
bash /home/user/artifacts/1171-execution/regression-118-production.sh
```

The original900MiB Gradle/1GiB Mavenizer/4GiB FF heaps, CPU2/worker1 profile was
measured from actual processes.227 samples retained scope/ancestor memory events,
with observed job-scope peak6,621,253,632B and three post-child-exit samples; all
observed scope events were zero. These measurements are not a capacity guarantee
for other targets. No retry of the cold preparation or heap tuning occurred.

The same LARGE16GiB sandbox was explicitly stopped at **06:16:39.171Z** after
zero owned Java/Xvfb processes and complete audited export. Snapshot/cache remained
available; no extension, new VM, push, PR, watch or next target was started.
