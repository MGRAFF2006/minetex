# Minecraft 1.20.1 production fixture

Verified on 2026-10-30 for exact Minecraft 1.20.1 / Forge 47.4.28 on Java 17. Both development clients and the genuine installed production/SRG Forge client passed natural startup and the unchanged rendering/source/cache checks. Their captures are byte-identical. See the [capture](../evidence/1.20.1-chat.png), [loaded-artifact report](../evidence/1.20.1-runtime.json) and [readiness implementation](../mc1201-smoke/README.md).

Apply after mc1204-production-smoke while including mc1201-smoke Java sources earlier in the production overlay list. This adds the per-instance StartupMixin to the production config and preserves its dedicated refmap, Java 17, Mixin 0.8.5 and the existing three smoke mixins. The probe checks actual production/SRG mode, game/Forge versions and the loaded physical MineTeX JAR hash without accepting an expected artifact hash or path.

The [official Forge download page](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.1.html) supplies latest/recommended 47.4.28 and installer SHA-1 `585dd6071897becaed3b09bff4c3d9559e0cbc75`. Exact [userdev metadata](https://maven.minecraftforge.net/net/minecraftforge/forge/1.20.1-47.4.28/forge-1.20.1-47.4.28-userdev.jar) and [loader sources](https://maven.minecraftforge.net/net/minecraftforge/fmlloader/1.20.1-47.4.28/fmlloader-1.20.1-47.4.28-sources.jar) confirm the older MOD_CLASSES discovery contract. The existing composite binding is enabled for this exact target alongside 1.20.2. Before any client, the actual ForgeGradle inheritance method confirmed that the composite wins the vendor's `{source_roots}` environment value; its five paths expose all 317 core/math/font entries byte-identically to the known passing production binary.

Run Gradle on JDK 25 with Java 17 available and the [bounded heap profile](../README.md). `CLIENT_ROOT` is an isolated installation directory and `JAVA17` its absolute Java 17 executable:

```sh
./gradlew build -Pminecraft_version=1.20.1 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar \
  -PproductionSmoke -Pminecraft_version=1.20.1 --no-daemon --max-workers=1
python3 scripts/check-forge-preparation.py 1.20.1
python3 scripts/check-forge-srg.py 1.20.1
python3 scripts/check-forge-srg-fixture.py 1.20.1
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.20.1
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.20.1 \
  --client-root "$CLIENT_ROOT" --profile 1.20.1-forge-47.4.28 --java "$JAVA17" \
  --artifact forge/build/1.20.1/libs/minetex-forge-1.20.1-0.1.0-srg.jar \
  --fixture forge/build/1.20.1/proof-fixtures/minetex-production-smoke-forge-1.20.1-0.1.0-srg.jar \
  --evidence build/smoke/1.20.1
bash scripts/verify-version.sh 1.20.1
```

The cold build, exact internal preparation log, main/fixture SRG checks and complete recipe passed. The preparation log had zero actual OOM/failed-method entries. Actual callback registration, natural title startup and loaded-artifact identity passed at runtime. A fresh full 1.20.2 regression also passed after rebuilding its fixture for the shared helper change. No production Java adapter was added. Signs/books, online signed-chat transport, third-party renderers and older targets remain outside this proof.
