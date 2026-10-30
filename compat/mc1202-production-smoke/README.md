# Minecraft 1.20.2 production fixture and development bindings

Verified on 2026-10-30 for exact Minecraft 1.20.2 / Forge 48.1.0 on Java 17. Fabric, named Forge and a genuine installed production/SRG Forge client passed natural title startup, native glyph geometry, wrapping/rescaling, source preservation and font/cache cleanup. All three captures are byte-identical and were visually inspected. See the [production capture](../evidence/1.20.2-chat.png) and [actual loaded-artifact report](../evidence/1.20.2-runtime.json).

The [official Forge download page](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.2.html) publishes Forge 48.1.0 and installer SHA-1 `e15577724cc665f8f7691333c3deb73f317103d8`.

The catalog reuses the existing 1.20.4 production/chat Java sources and named fixture. This resource overlay follows `compat/mc1204-production-smoke`, supplying only exact game/Forge dependencies and the embedded expected-target JSON. The inherited probe independently identifies the running versions, genuine production/SRG mode and actual loaded artifact hash; it accepts no expected artifact hash or path.

Forge 48 development uses `MOD_CLASSES` to discover game-layer modules. Its metadata omitted that variable, so the first named client could read Mixin configs but could not load their accessor interface. Supplying main output restored mod discovery and natural title startup, then exposed missing core classes. The final exact-1.20.2 binding groups main output, core output and all three resolved bundled math/font JARs under `minetex`, matching the shipped fat JAR without copying classes or changing global classpaths. The client task also depends on core classes. A configuration-only check showed that JavaExec/runtime classpaths already contained the libraries while the Minecraft classpath did not. A separate byte oracle found all 317 core/math/font entries missing from the old main-only group and all 317 byte-identical in the final group, including 200 classes and 46 TTF files. The final named client and full verification recipe then passed.

The installed Bootstrap 1.2.0 filters classpath filenames by `ignoreList` prefixes. Its official profile excludes `${version_name}.jar`; the inherited vanilla file is named `1.20.2.jar`. The initial production launch therefore loaded duplicate Minecraft modules. After verifying the installer/profile/base client and inspecting that exact cached bootstrap bytecode, the launcher now stages a byte-identical client under the validated profile basename inside its temporary game directory when the original name is not already excluded. It preserves profile arguments and leaves newer profiles without this rule unchanged. The repaired production client passed; the default 1.20.4 production/helper regression also passed with its artifact hash unchanged.

Run Gradle on JDK 25 with Java 17 available and the [bounded heap profile](../README.md). Use an isolated installation directory for this exact target:

```sh
./gradlew build -Pminecraft_version=1.20.2 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar \
  -PproductionSmoke -Pminecraft_version=1.20.2 --no-daemon --max-workers=1
python3 scripts/check-forge-preparation.py 1.20.2
python3 scripts/check-forge-srg.py 1.20.2
python3 scripts/check-forge-srg-fixture.py 1.20.2
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17" --minecraft-version 1.20.2
python3 scripts/verify-forge-1204-client.py --minecraft-version 1.20.2 \
  --client-root "$CLIENT_ROOT" --profile 1.20.2-forge-48.1.0 --java "$JAVA17" \
  --artifact forge/build/1.20.2/libs/minetex-forge-1.20.2-0.1.0-srg.jar \
  --fixture forge/build/1.20.2/proof-fixtures/minetex-production-smoke-forge-1.20.2-0.1.0-srg.jar \
  --evidence build/smoke/1.20.2
bash scripts/verify-version.sh 1.20.2
```

`CLIENT_ROOT` is the isolated installation directory and `JAVA17` its absolute Java 17 executable. The helper names retain their 1.20.4 default behavior; select 1.20.2 explicitly as shown.

The cold build passed with zero actual OOM/failed-method entries in the selected decompile log. Main/fixture SRG checks, exact resource/mod metadata, loaded-artifact identity and the complete final recipe passed. No other target is established by this proof. Signs/books, online signed-chat transport and third-party renderers remain untested.

Primary contracts: [exact ForgeGradle 7.0.29 sources](https://maven.minecraftforge.net/net/minecraftforge/forgegradle/7.0.29/forgegradle-7.0.29-sources.jar), `SlimeLauncherRunHelper` and `SlimeLauncherExec`, define source roots and environment expansion; [exact Forge 48.1.0 loader sources](https://maven.minecraftforge.net/net/minecraftforge/fmlloader/1.20.2-48.1.0/fmlloader-1.20.2-48.1.0-sources.jar), `CommonDevLaunchHandler` and `ForgeUserdevLaunchHandler`, consume `MOD_CLASSES` for discovery. The [bootstrap contract](https://github.com/McModLauncher/bootstraplauncher/blob/main/README.md) describes filename-prefix exclusions, corroborated by the installed 1.2.0 bytecode.
