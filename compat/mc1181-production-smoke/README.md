# Minecraft 1.18.1 installed Forge production proof

Exact Forge 39.1.2 / Java 17 metadata overlays the verified 1.18.2 Java unchanged.
Genuine installed production/SRG and both named clients/full verifier passed.
All three visible captures are byte-identical and were individually inspected.
The [verification record](../evidence/1.18.1-verification.json) pins the executed
source, actual artifacts, evidence stages and owned exports. The [runtime report](../evidence/1.18.1-runtime.json)
independently hashes the physical loaded MineTeX ModFile, with production=true
and naming=srg. Temporary loaded paths were checked before the isolated game
directory was removed; no expected path/hash is supplied to the probe.

Complete three-way native/prepared height and resolved-member parity, exact native
routing, scoped spacing and the native-ID refresh behavior passed before clients.
Source/component/list/ID/time identity, native Options values, page/style/viewport
and clear checks remain intact. No GUI signature/tag attachment proof is made.
No shared Java/caller changed, so no newer client suite was run. Exact 1.18.2
positive and 1.19 negative launch captures cover the scoped flag change.

## Reproduce the three-mode proof

Use the [bounded runner profile](../README.md), Gradle JDK 25 and client JDK 17.
The recorded installer/production launcher used the checksum-verified official
profile and isolated installation. Installation can fetch official files; the
recorded preparation reused verified cache except for one declared Gradle runtime
library resolution. Mavenizer remained cache-only during that resolution.

```sh
./gradlew build -Pminecraft_version=1.18.1 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar -PproductionSmoke -Pminecraft_version=1.18.1 --no-daemon --max-workers=1
python3 scripts/check-forge-preparation.py 1.18.1
python3 scripts/check-forge-srg.py 1.18.1
python3 scripts/check-forge-srg-fixture.py 1.18.1
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.18.1
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.18.1 \
  --client-root "$CLIENT_ROOT" --profile 1.18.1-forge-39.1.2 --java "$JAVA17" \
  --artifact forge/build/1.18.1/libs/minetex-forge-1.18.1-0.1.0-srg.jar \
  --fixture forge/build/1.18.1/proof-fixtures/minetex-production-smoke-forge-1.18.1-0.1.0-srg.jar \
  --evidence build/smoke/1.18.1
bash scripts/verify-version.sh 1.18.1
```

The [development launcher proof](../evidence/1.18.1-launcher.json) reproduced
ordinary Slime lookup failure, then success with only the Bootstrap package
export. JDK private lookup remained inaccessible. Final smoke/normal captures
retain all ten vendor argument tokens, seven module artifacts and vendor
program/ignore/merge options; the 1.18.2 control retains its thirteen arguments,
and 1.19 adds no export. The probe never calls Bootstrap main or the returned
handle. Real game proof runs without the capture-stop provider.

The full local export contains 131 checksummed payloads plus its manifest,
including three own mod/fixture JARs and no game/tool binaries or whole class
dumps. Captures, real logs, preclient audits, selected-source inventory and failed
diagnostics are preserved. The exact full export/bundle hashes are recorded in
the verification JSON; selected public evidence is linked above.

## Integration with accepted main

The [static binding](../evidence/1.18.1-integration.json) preserves all selected
Java/resources and the tested client-export predicate. Only the loader files
change from the executed input bytes, adding exact 26.3 sign fixture wiring and
exclusions. The catalog is unchanged by integration; current main's book/sign,
core/document and helper trees are retained. This does not claim a new integrated
JAR build or game run. Independent final review and CI remain separate gates.
