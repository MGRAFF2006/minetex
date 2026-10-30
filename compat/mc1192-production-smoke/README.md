# Minecraft 1.19.2 production fixture

Verified on 2026-10-30 for exact Minecraft 1.19.2 / Forge 43.5.2 on Java 17. The corrected production fixture and both named clients passed natural startup, native layout and transformed viewport checks, source/header-signature retention, wrapping/rescale and cleanup. All three visible captures are byte-identical. See the [capture](../evidence/1.19.2-chat.png), [loaded-artifact report](../evidence/1.19.2-runtime.json) and [fixture implementation](../mc1192-smoke/README.md).

This overlay supplies only exact mods.toml and embedded expected-target JSON. It inherits the unchanged production probe, which independently checks actual production/SRG mode, exact game/Forge versions and the physical loaded MineTeX JAR hash. No expected artifact hash/path is accepted.

The [official release page](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.19.2.html) publishes latest 43.5.2 and installer SHA-1 `d242b6786039d4acb9ea7579624772b6809bda91`; recommended 43.5.0 is separate. Exact [userdev metadata](https://maven.minecraftforge.net/net/minecraftforge/forge/1.19.2-43.5.2/forge-1.19.2-43.5.2-userdev.jar) and [loader sources](https://maven.minecraftforge.net/net/minecraftforge/fmlloader/1.19.2-43.5.2/fmlloader-1.19.2-43.5.2-sources.jar) confirm grouped MOD_CLASSES discovery into GAME. Only the two existing Forge selectors were extended to exact 1.19.2. Actual ForgeGradle inheritance retained the five-path override of `{source_roots}` and all 317 core/math/font entries match the passing production oracle byte-for-byte; the old main-only group fails that boundary.

Run Gradle on JDK 25 with Java 17 available and the [bounded heap profile](../README.md). `CLIENT_ROOT` is an isolated installation directory, `JAVA17_HOME` its Java 17 JDK directory, and `JAVA17` the absolute `$JAVA17_HOME/bin/java` executable:

```sh
python3 compat/mc1194-smoke/tests/test-startup.py --repo . --java-home "$JAVA17_HOME"
./gradlew build -Pminecraft_version=1.19.2 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar \
  -PproductionSmoke -Pminecraft_version=1.19.2 --no-daemon --max-workers=1
python3 scripts/check-forge-preparation.py 1.19.2
python3 scripts/check-forge-srg.py 1.19.2
python3 scripts/check-forge-srg-fixture.py 1.19.2
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.19.2
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.19.2 \
  --client-root "$CLIENT_ROOT" --profile 1.19.2-forge-43.5.2 --java "$JAVA17" \
  --artifact forge/build/1.19.2/libs/minetex-forge-1.19.2-0.1.0-srg.jar \
  --fixture forge/build/1.19.2/proof-fixtures/minetex-production-smoke-forge-1.19.2-0.1.0-srg.jar \
  --evidence build/smoke/1.19.2
bash scripts/verify-version.sh 1.19.2
```

The initial build, clean positively found internal decompile log, actual-source callback probe, both vanilla/Forge-patched constructor/chat/font/matrix/header ABI audits, fixture AP/refmaps and main/fixture SRG checks passed. Actual renamed fixture references were checked against generated mappings, including matrix initialization, headerSignature and the audio setter. Packaged resources match the exact game; artifacts exclude fixtures and preserve Java 8 core, bundled library/font bytes and notices. Existing eight core tests remain green.

The retained red compile log led to one warm audio API repair. Rejected offscreen fixture captures led to the target-only native GUI pose and viewport guard; the production mod JAR hash stayed unchanged. The [actual-helper probe](../mc1192-smoke/tests/README.md) passed before the corrected three-mode/full-verifier refresh and individual visual inspection. All red images, logs, command and markers were retained separately; only corrected captures are accepted. Fresh 1.19.3 production plus both named clients passed the [default-bridge regression](../evidence/1.19.2-regression.json) with frozen-image equality. Signs/books, online signed-chat transport, third-party renderers and older targets remain unverified.
