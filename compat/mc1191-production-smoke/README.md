# Minecraft 1.19.1 production fixture

Verified on 2026-10-30 for exact Minecraft 1.19.1 / Forge 42.0.9 on Java 17. The production fixture and both named clients passed natural startup, native layout and transformed viewport checks, source/header-signature retention, wrapping/rescale and cleanup. All three visible captures are byte-identical. See the [capture](../evidence/1.19.1-chat.png), [loaded-artifact report](../evidence/1.19.1-runtime.json) and [fixture implementation](../mc1192-smoke/README.md).

This overlay supplies only exact mods.toml and embedded expected-target JSON. It inherits the unchanged production probe, which independently checks actual production/SRG mode, exact game/Forge versions and the physical loaded MineTeX JAR hash. No expected artifact hash/path is accepted.

The [official release page](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.19.1.html) publishes latest 42.0.9 and installer SHA-1 `057c532e57ef6ca74890a2cc12cb2abec2a9c847`; no recommended entry is listed. Exact [userdev metadata](https://maven.minecraftforge.net/net/minecraftforge/forge/1.19.1-42.0.9/forge-1.19.1-42.0.9-userdev.jar) and [loader sources](https://maven.minecraftforge.net/net/minecraftforge/fmlloader/1.19.1-42.0.9/fmlloader-1.19.1-42.0.9-sources.jar) confirm grouped MOD_CLASSES discovery into GAME. Only the two existing Forge selectors were extended to exact 1.19.1. Actual ForgeGradle inheritance retained the five-path override of `{source_roots}` and all 317 core/math/font entries match the passing production oracle byte-for-byte; the old main-only group fails that boundary.

Run Gradle on JDK 25 with Java 17 available and the [bounded heap profile](../README.md). `CLIENT_ROOT` is an isolated installation directory, `JAVA17_HOME` its Java 17 JDK directory, and `JAVA17` the absolute `$JAVA17_HOME/bin/java` executable:

```sh
python3 compat/mc1194-smoke/tests/test-startup.py --repo . --java-home "$JAVA17_HOME"
./gradlew build -Pminecraft_version=1.19.1 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar \
  -PproductionSmoke -Pminecraft_version=1.19.1 --no-daemon --max-workers=1
python3 scripts/check-forge-preparation.py 1.19.1
python3 scripts/check-forge-srg.py 1.19.1
python3 scripts/check-forge-srg-fixture.py 1.19.1
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.19.1
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.19.1 \
  --client-root "$CLIENT_ROOT" --profile 1.19.1-forge-42.0.9 --java "$JAVA17" \
  --artifact forge/build/1.19.1/libs/minetex-forge-1.19.1-0.1.0-srg.jar \
  --fixture forge/build/1.19.1/proof-fixtures/minetex-production-smoke-forge-1.19.1-0.1.0-srg.jar \
  --evidence build/smoke/1.19.1
bash scripts/verify-version.sh 1.19.1
```

The initial build, clean positively found internal decompile log, actual-source callback probe, both vanilla/Forge-patched constructor/chat/font/matrix/header ABI audits, fixture AP/refmaps and main/fixture SRG checks passed. Actual renamed fixture references were checked against generated mappings, including matrix initialization, headerSignature and the audio setter. Packaged resources match the exact game; artifacts exclude fixtures and preserve Java 8 core, bundled library/font bytes and notices. Existing eight core tests remain green.

No Java or shared-fixture changes were needed: the eight selected production, fifteen named-fixture and seventeen production-fixture source files remain byte-identical to frozen 1.19.2 commit `b2f175617fbdf6ba0c07ee997238f41b9d98fe30`. Only exact catalog/fixture metadata and the two existing Forge binding selectors changed. The existing 13-case viewport probe rejected the untranslated caller and accepted the audited native placement; the actual constructor-consumer probe passed 35 checks, including error/throw/two-instance cases. All three fresh captures were individually inspected for visible chat and clipping. No unrelated newer-client rerun was required for unchanged Java sources.

The first GUI audit expected enum references, while Forge compiled equivalent integer blend factors. The retained diagnostic was corrected by resolving actual native enum bytecode and comparing all four factors (`770, 771, 1, 0`); no client, rendering source or assertion was changed. Signs/books, online signed-chat transport, third-party renderers and older targets remain unverified.
