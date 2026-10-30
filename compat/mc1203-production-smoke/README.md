# Minecraft 1.20.3 production fixture metadata

Verified on 2026-10-30 for exact Minecraft 1.20.3 / Forge 49.0.2 on Java 17. Both development clients and a genuine installed Forge production client passed natural title startup, native glyph geometry, wrapping/rescaling, source preservation and font/cache cleanup. Their captures are byte-identical. See the [production capture](../evidence/1.20.3-chat.png) and [actual loaded-artifact report](../evidence/1.20.3-runtime.json).

Apply this directory after `compat/mc1204-production-smoke` when selecting production-fixture resources. It replaces only META-INF/mods.toml and the strict embedded minetex-production-target.json expected-target resource. Java sources, Mixin config/refmap, artifact-hash checks and production launch contract remain inherited from the 1.20.4 fixture. The shared probe reads the embedded expected target and independently identifies the running game, Forge version, production/SRG mode and actual loaded MineTeX JAR hash.

Forge loader major remains 49; Minecraft and Forge dependencies are exact. The official [Forge 1.20.3 download page](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.3.html) publishes latest Forge 49.0.2 and installer SHA-1 652287f19aed44ad920631c6a62a9a3ffe62fb87.

Run Gradle on JDK 25 with a Java 17 toolchain, using the bounded heap profile in the [shared fixture recipe](../mc1204-production-smoke/README.md#reproduce-the-verified-production-client). Use an isolated installation directory for this exact target:

```sh
./gradlew build -Pminecraft_version=1.20.3 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar \
  -PproductionSmoke -Pminecraft_version=1.20.3 --no-daemon --max-workers=1
python3 scripts/check-forge-preparation.py 1.20.3
python3 scripts/check-forge-srg.py 1.20.3
python3 scripts/check-forge-srg-fixture.py 1.20.3
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.20.3
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.20.3 \
  --client-root "$CLIENT_ROOT" --profile 1.20.3-forge49.0.2 --java "$JAVA17" \
  --artifact forge/build/1.20.3/libs/minetex-forge-1.20.3-0.1.0-srg.jar \
  --fixture forge/build/1.20.3/proof-fixtures/minetex-production-smoke-forge-1.20.3-0.1.0-srg.jar \
  --evidence build/smoke/1.20.3
bash scripts/verify-version.sh 1.20.3
```

The helpers retain their original 1.20.4 default invocation. They require an exact catalog Forge pin and lowercase 40-hex installer SHA-1 before installation, and validate the installed profile's game, ID and Forge runtime coordinate. Forge has shipped both `forge-VERSION` and `forgeVERSION` profile IDs. Forge 49.0.2 also omits `libraryDirectory` from its profile; the launcher supplies the verified installation's absolute library directory while preserving the profile's expanded arguments. The 1.20.4 default installer invocation/production launch and full three-client regression passed after these changes, with its production artifact hash unchanged.

The cold 1.20.3 build and internal preparation guard passed. Main and fixture SRG checks passed, including mapped game references, untouched core/library bytes and notices, Java 17 fixture classes, separate refmaps and exact resource metadata. No other target is established by this proof; signs/books, online signed-message transport and third-party renderers remain untested.
