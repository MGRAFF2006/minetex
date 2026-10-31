# Minecraft 1.19 / Forge 41.1.0 verified client fixture

Both named clients and the genuine installed Forge production/SRG client passed
on 2026-10-31 at executed source `a85a7ec3e4dc1bcffc77748b25a1f342013676ec`.
All three reached the natural title screen and passed unchanged rendering,
source/style, wrapping/rescale, viewport, cleanup and raw-history assertions.
Native focused style lookup and plain/formula/clear pagination passed at saved
spacing 0, 0.5 and 1. The three [captures](../evidence/1.19-chat.png) are
byte-identical and visually inspected. The [runtime report](../evidence/1.19-runtime.json)
binds the physical production mod JAR; the [verification report](../evidence/1.19-verification.json)
records artifacts, development-game provenance and shared-fixture regressions.

The exact [official release](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.19.html)
is latest/recommended Forge 41.1.0, installer SHA-1
`2ec08e34a53788e55036e9bb45f0b995f20a3554`. The fixture retains independent
production/SRG, exact game/loader and loaded physical ModFile hash checks.

## Development-game boundary

The [historical failed checkpoint](named-height-boundary.json) remains unchanged.
Its plain focused case at saved spacing 0.5 returned 20 instead of 14 pages.
Localization proved that ForgeFlower 1.5.605.4 first lost parentheses during
MCP decompilation; downstream stages retained the wrong ternary. This occurred
before MineTeX, and getter counts alone had missed the control-flow difference.

The [build-only repair and executed contract](../../gradle/forge-native-chat-parity.md)
derive a separate named game copy from checksum-verified official client input.
Only the native getHeight method body changes; other methods, fields and archive
entries are preserved. Both run collections replace exactly the original game
entry. A concrete JVM class-load URI and file hash bind the accepted named run
to that derived copy. Original game caches, shipping mod JARs and production
height logic are unchanged. Normal builds need no prepared client input.

## Reproduce

Use the existing bounded runner profile from the [compatibility guide](../README.md).
Prepare the exact official installation, then package and run the genuine
production fixture before the full verifier:

```sh
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.19
./gradlew -Pminecraft_version=1.19 -PproductionSmoke :forge:renameJar :forge:renameProductionSmokeJar --max-workers=1 --no-daemon
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.19 \
  --client-root "$CLIENT_ROOT" --profile 1.19-forge-41.1.0 --java "$JAVA17" \
  --artifact forge/build/1.19/libs/minetex-forge-1.19-0.1.0-srg.jar \
  --fixture forge/build/1.19/proof-fixtures/minetex-production-smoke-forge-1.19-0.1.0-srg.jar \
  --evidence build/smoke/1.19
MINETEX_FORGE_NATIVE_CLIENT_ROOT="$CLIENT_ROOT" bash scripts/verify-version.sh 1.19
```

The installer may download official files; the development repair reads only the
prepared version JSON/client JAR and never downloads. Verification here reused
existing checksum-verified installation/caches with Gradle offline and Mavenizer
offline/cache-only. Missing/stale prepared input fails the affected named run.
Keep this installation disjoint from the generated native-chat-parity directory. See the repair guide for dry-run, producer, mapping and preservation checks, including the final input-cleanup safety correction.

## Scope and retained evidence

Minecraft 1.19 GUI records do not store signature/tag attachments. This fixture
checks the actual nonzero ID, native component and independent source literal;
it does not claim GUI-attached signature preservation or online signed-chat
transport. The newer signature identity/byte/tag checks remain enabled, and
fresh 1.19.1 all-three-mode plus 1.19.3 Fabric regressions passed with unchanged
baseline captures. The target also intentionally fixes native nonzero-ID history
deletion during refresh; fresh same-ID replacement and raw record identity are
checked in every 1.19 mode. See the [adapter](../mc119/README.md).

The audited local proof archive contains 93 regular files: own reports/logs,
captures and three own mod/fixture JARs, with no game or dependency JARs.
Its archive hash and selected public reports are in the verification JSON.
Earlier compile/runtime and tooling REDs remain in the full export. The sandbox
stopped with its snapshot/cache preserved; temporary offline init policy was
removed. Final independent source review and CI are separate acceptance gates. A later fail-closed input-overlap guard was checked with the real helper CLI and production Gradle closure locally; the seven game runs were not repeated for that safety-only correction.

The exported full source inventory describes the initial tooling mirror, not
the final tooling revision. The 60 selected production/fixture Java hashes were
independently checked against the executed revision, and final runtime/policy
reports identify that revision; the final remote full tooling inventory was not
exported. The initial inventory is not presented as final byte-level proof.
