# Minecraft 1.19.3 production fixture

Verified on 2026-10-30 for exact Minecraft 1.19.3 / Forge 44.1.23 on Java 17. Both named clients and the genuine installed Forge production/SRG client passed natural startup and the complete chat assertions, with byte-identical captures. See the [capture](../evidence/1.19.3-chat.png), [actual loaded-artifact report](../evidence/1.19.3-runtime.json) and [fixture implementation](../mc1193-smoke/README.md).

This overlay supplies only exact mods.toml and embedded expected-target JSON. Production Java adapters, initial consumer wrapper and production probe remain inherited. The unchanged probe independently identifies the actual game, Forge version, production/SRG mode and physical loaded MineTeX JAR hash; no expected artifact path/hash is accepted.

The [official release page](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.19.3.html) publishes latest 44.1.23 with installer SHA-1 `3003448f3c814077cffebc01ddd08709b572cc3a`; recommended 44.1.0 is separate. Exact [userdev metadata](https://maven.minecraftforge.net/net/minecraftforge/forge/1.19.3-44.1.23/forge-1.19.3-44.1.23-userdev.jar) and [loader sources](https://maven.minecraftforge.net/net/minecraftforge/fmlloader/1.19.3-44.1.23/fmlloader-1.19.3-44.1.23-sources.jar) confirm grouped MOD_CLASSES discovery into GAME. Only the two existing Forge binding selectors were extended to exact 1.19.3. Actual ForgeGradle inheritance preserved the composite override of `{source_roots}`; all 317 core/math/font entries match the passing production oracle byte-for-byte, while the old main-only group fails that check.

Run Gradle on JDK 25 with Java 17 available and the [bounded heap profile](../README.md). `CLIENT_ROOT` is an isolated installation directory, `JAVA17_HOME` its Java 17 JDK directory, and `JAVA17` the absolute `$JAVA17_HOME/bin/java` executable:

```sh
python3 compat/mc1194-smoke/tests/test-startup.py --repo . --java-home "$JAVA17_HOME"
./gradlew build -Pminecraft_version=1.19.3 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar \
  -PproductionSmoke -Pminecraft_version=1.19.3 --no-daemon --max-workers=1
python3 scripts/check-forge-preparation.py 1.19.3
python3 scripts/check-forge-srg.py 1.19.3
python3 scripts/check-forge-srg-fixture.py 1.19.3
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.19.3
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.19.3 \
  --client-root "$CLIENT_ROOT" --profile 1.19.3-forge-44.1.23 --java "$JAVA17" \
  --artifact forge/build/1.19.3/libs/minetex-forge-1.19.3-0.1.0-srg.jar \
  --fixture forge/build/1.19.3/proof-fixtures/minetex-production-smoke-forge-1.19.3-0.1.0-srg.jar \
  --evidence build/smoke/1.19.3
bash scripts/verify-version.sh 1.19.3
```

The cold build, positively found exact internal preparation log, actual-source callback probe, both vanilla/Forge-patched bytecode audits, fixture AP/refmaps and main/fixture SRG checks passed. The preparation log contains zero actual OOM/failed-method entries. Packaged resources match the exact game, production artifacts exclude fixtures, Java 17 adapters preserve Java 8 core and bundled library/font bytes and notices, and the actual loaded hash matches the exported SRG JAR. Existing eight core tests remain green.

The shared bounds conversion also passed the [native-equivalence probe](../pre12111-smoke/tests/README.md) and fresh [affected-fixture regressions](../evidence/1.19.3-regressions.json): 1.19.4 in all three modes, Fabric 1.21.5 and both named 1.21.10 clients. Every regression capture exactly matches its frozen baseline. Signs/books, online signed-chat transport, third-party renderers and older targets remain unverified.
