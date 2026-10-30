# Minecraft 1.20 production fixture

Verified on 2026-10-30 for exact Minecraft 1.20 / Forge 46.0.14 on Java 17. Both development clients and the genuine installed production/SRG Forge client passed natural startup and the unchanged rendering, source, wrapping/rescale and cache checks. Their captures are byte-identical. See the [capture](../evidence/1.20-chat.png), [loaded-artifact report](../evidence/1.20-runtime.json) and [readiness implementation](../mc1201-smoke/README.md).

Apply this directory after mc1201-production-smoke. It replaces only exact dependency metadata and the embedded expected-target JSON. Production Java adapters, per-instance readiness callback, production fixture config/refmap, Java 17 and Mixin 0.8.5 remain inherited. The probe independently checks the running game, Forge version, production/SRG mode and actual loaded physical MineTeX JAR hash; it accepts no expected artifact hash or path.

The [official download page](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.html) publishes latest 46.0.14 and installer SHA-1 `3b16dc21ecf3bff67c64ebb20157b5384434d877`; no recommended release is listed. Exact [userdev metadata](https://maven.minecraftforge.net/net/minecraftforge/forge/1.20-46.0.14/forge-1.20-46.0.14-userdev.jar) and [loader sources](https://maven.minecraftforge.net/net/minecraftforge/fmlloader/1.20-46.0.14/fmlloader-1.20-46.0.14-sources.jar) confirm the older MOD_CLASSES game-module discovery contract. Only the two existing composite-binding predicates were extended to this exact target. Before any client, actual ForgeGradle inheritance confirmed that the composite overrides the vendor's `{source_roots}` value: five paths expose all 317 core/math/font entries byte-identically to the known passing production binary. The old main-only group misses those entries.

Run Gradle on JDK 25 with Java 17 available and the [bounded heap profile](../README.md). `CLIENT_ROOT` is an isolated installation directory and `JAVA17` its absolute Java 17 executable:

```sh
./gradlew build -Pminecraft_version=1.20 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar \
  -PproductionSmoke -Pminecraft_version=1.20 --no-daemon --max-workers=1
python3 scripts/check-forge-preparation.py 1.20
python3 scripts/check-forge-srg.py 1.20
python3 scripts/check-forge-srg-fixture.py 1.20
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.20
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.20 \
  --client-root "$CLIENT_ROOT" --profile 1.20-forge-46.0.14 --java "$JAVA17" \
  --artifact forge/build/1.20/libs/minetex-forge-1.20-0.1.0-srg.jar \
  --fixture forge/build/1.20/proof-fixtures/minetex-production-smoke-forge-1.20-0.1.0-srg.jar \
  --evidence build/smoke/1.20
bash scripts/verify-version.sh 1.20
```

The cold build, main/fixture SRG checks and complete recipe passed. The exact internal preparation log was present and contained zero actual OOM/failed-method entries. The fixture AP mapped `onGameLoadFinished()V` to `Lnet/minecraft/client/Minecraft;m_286052_()V`; named and genuine production clients then verified the callback at runtime. Packaged resources match the exact selected game, production artifacts exclude fixtures, and the loaded production artifact hash matches the exported SRG JAR. No shared helper or production Java change was needed, so this layer did not repeat unrelated newer-version client runs. Signs/books, online signed-chat transport, third-party renderers and older targets remain outside this proof.
