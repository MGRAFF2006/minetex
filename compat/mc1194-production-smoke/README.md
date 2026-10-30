# Minecraft 1.19.4 production fixture

Verified on 2026-10-30 for exact Minecraft 1.19.4 / Forge 45.4.5 on Java 17. Fabric named, Forge named and genuine installed Forge production/SRG clients passed the complete unchanged chat assertions. All three captures are byte-identical. See the [capture](../evidence/1.19.4-chat.png), [loaded-artifact report](../evidence/1.19.4-runtime.json) and [lifecycle/draw fixture](../mc1194-smoke/README.md).

Apply after the existing production fixture configuration and the mc1194-smoke Java overlay. Only exact mods.toml and expected-target JSON differ here. The unchanged shared probe independently identifies production/SRG mode and hashes the actual loaded MineTeX mod file; it accepts no expected artifact hash or path.

The [official release page](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.19.4.html) publishes latest 45.4.5 and installer SHA-1 `39220c86d601f0f783546628a6c3db73cb74a7fe`; recommended 45.4.0 is separate. Exact [userdev metadata](https://maven.minecraftforge.net/net/minecraftforge/forge/1.19.4-45.4.5/forge-1.19.4-45.4.5-userdev.jar) and [loader sources](https://maven.minecraftforge.net/net/minecraftforge/fmlloader/1.19.4-45.4.5/fmlloader-1.19.4-45.4.5-sources.jar) confirm grouped MOD_CLASSES discovery into the GAME layer. Only the two existing legacy Forge binding predicates were extended to exact 1.19.4. Before clients, actual ForgeGradle inheritance preserved the composite override of `{source_roots}`, exposing all 317 core/math/font entries byte-identically to the passing production oracle; the old main-only group misses them.

Run Gradle on JDK 25 with Java 17 available and the [bounded heap profile](../README.md). `CLIENT_ROOT` is an isolated installation directory, `JAVA17_HOME` its Java 17 JDK directory, and `JAVA17` the absolute `$JAVA17_HOME/bin/java` executable:

```sh
python3 compat/mc1194-smoke/tests/test-startup.py --repo . --java-home "$JAVA17_HOME"
./gradlew build -Pminecraft_version=1.19.4 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar \
  -PproductionSmoke -Pminecraft_version=1.19.4 --no-daemon --max-workers=1
python3 scripts/check-forge-preparation.py 1.19.4
python3 scripts/check-forge-srg.py 1.19.4
python3 scripts/check-forge-srg-fixture.py 1.19.4
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.19.4
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.19.4 \
  --client-root "$CLIENT_ROOT" --profile 1.19.4-forge-45.4.5 --java "$JAVA17" \
  --artifact forge/build/1.19.4/libs/minetex-forge-1.19.4-0.1.0-srg.jar \
  --fixture forge/build/1.19.4/proof-fixtures/minetex-production-smoke-forge-1.19.4-0.1.0-srg.jar \
  --evidence build/smoke/1.19.4
bash scripts/verify-version.sh 1.19.4
```

Cold preparation/build, actual-source callback probe, both vanilla/Forge-patched bytecode audits, fixture AP, main/fixture SRG checks and full recipe passed. The exact internal decompile log was present with zero actual OOM/failed-method entries. Resource metadata matches the selected game; production JARs exclude fixtures, retain core/library bytes and notices, and the actual loaded SRG hash matches the exported artifact. Existing eight core tests remain green. No shared helper or harness behavior changed, so unrelated newer clients were not repeated. Signs/books, online signed-chat transport, third-party renderers and older targets remain unverified.
