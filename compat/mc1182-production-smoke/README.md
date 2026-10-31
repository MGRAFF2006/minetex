# Minecraft 1.18.2 installed Forge production proof

The official checksum-verified 1.18.2-40.3.12 installer created the isolated profile.
The genuine production launcher loaded the shipping MineTeX JAR and a separate
ordinary Forge fixture mod with its own exact mods.toml, MixinConfigs and SRG/AP
refmap. No early --mixin.config/classes directory substitutes production.

The actual ModFile was a physical JAR; FMLLoader reported production=true and
naming=srg, exact game/Forge metadata matched, and independently computed loaded
SHA256 was 8826ad35a470fb0233cea1af409c9623e1b8599d123cdf28fad8ca81c54e248a.
Natural TitleScreen and every unchanged rendering/source/style/native metadata,
page/option/viewport/cleanup assertion passed. The final full verifier bound that
genuine runtime report to the unchanged final artifact again. The client-only
Bootstrap export changes named development launching only, so production was not
rerun merely for that flag. No expected artifact hash is accepted as probe input.

This runtime proof has separate independent-review and CI/merge gates; see the
[verification record](../evidence/1.18.2-verification.json). GUI-attached
signature/tag preservation is not proved because native GuiMessage stores only
component/ID/time. No claim about other transport APIs is made.

## Reproduce the exact three-mode proof

Use the [bounded runner profile](../README.md) with Gradle25 and client Java17.
The installer may fetch official files; the recorded run reused checksum-verified
caches and the existing isolated installation. The production launcher takes
its module arguments from the exact installed profile.

```sh
./gradlew build -Pminecraft_version=1.18.2 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar -PproductionSmoke -Pminecraft_version=1.18.2 --no-daemon --max-workers=1
python3 scripts/check-forge-preparation.py 1.18.2
python3 scripts/check-forge-srg.py 1.18.2
python3 scripts/check-forge-srg-fixture.py 1.18.2
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.18.2
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.18.2 \
  --client-root "$CLIENT_ROOT" --profile 1.18.2-forge-40.3.12 --java "$JAVA17" \
  --artifact forge/build/1.18.2/libs/minetex-forge-1.18.2-0.1.0-srg.jar \
  --fixture forge/build/1.18.2/proof-fixtures/minetex-production-smoke-forge-1.18.2-0.1.0-srg.jar \
  --evidence build/smoke/1.18.2
bash scripts/verify-version.sh 1.18.2
```

The named Forge run alone appends the exact Bootstrap package export; no global
JVM flag or production game/dependency change is needed. Actual launcher probes
reproduced missing-export failure and passed with the narrow export while JDK
private lookup stayed inaccessible. Smoke and normal final argument captures
retain all 13 inherited vendor arguments and add exactly one export; the warm
1.19 control adds none. See the [launcher proof](../evidence/1.18.2-launcher.json).

Full proof contains 144 checksummed payload files plus its manifest (145 regular
files), including three own mod/fixture JARs and no game/tool binaries. The final
executed source inventory is retained and matches the 64 unique runtime inputs.
Seven fresh client captures cover this target in all three modes, 1.19 in all
three modes and 1.19.3 Fabric; all required images were individually inspected.
The export also retains older 1.19.3 Forge/combined reports as historical data;
they are not fresh Forge regression evidence. The initial task-selection RED,
audit-count RED and actual named-launch access RED remain preserved.

## Bytecode evidence stages

The ten broad audits cover five native vanilla inputs and five **prepared named
Forge** inputs. They are not ten installed-SRG audits. The original separate
installed-height check retained opcodes/branches but stripped constant-pool
references and therefore proved shape rather than selected member identity.
That original report and its archive remain unchanged.

The [read-only follow-up](../evidence/1.18.2-height-parity.json) uses the actual
generated mapping to resolve field/method owner, name and descriptor. All 21
instructions, operands/constants and branch targets match between the official
installed SRG input and prepared named getter, including 11 member occurrences
(seven unique identities). The record pins both input JAR/class hashes, mapping
hash and selected mapping rows. This is not a post-Mixin runtime class dump or a
new client run; genuine installed-client proof is recorded separately above.

## Accepted-main integration

The layer normally merged accepted main `d7a6718` after the sign and 1.19 PRs
landed. [Source bindings](../evidence/1.18.2-integration.json) recheck every
selected Java/resource input and the complete frozen input inventory. Only the
Fabric/Forge build files differ from the tested input bytes: latest26.3-only
sign fixture branches and exclusions were added; the 1.18.2 branches remain
unchanged. Current main's sign/book/common/core/document/helper trees are
retained exactly. This static integration check is separate from the recorded
client runs; no merged-head build or game run is claimed.
