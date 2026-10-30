# Genuine Forge 1.20.4 production smoke fixture

Verified on 2026-10-30 for exact Minecraft 1.20.4 / Forge 49.2.13 on Java 17. A genuine installed production client loaded the separately renamed mod and fixture JARs and passed the full smoke checks. [Runtime identity](../evidence/1.20.4-runtime.json) and [production capture](../evidence/1.20.4-chat.png) record that result.

## Source and compile contract

Use a dedicated Java 17 fixture source set with these ordered overlays, replacing equal relative paths rather than compiling duplicates:

```json
["compat/pre12111-smoke", "compat/mc1215-smoke", "compat/mc1214-smoke", "compat/mc1206-smoke", "compat/mc1204-smoke", "compat/mc1204-production-smoke"]
```

This last overlay replaces only SmokeClientMixin. Keep the inherited SmokeHarness, SmokeScreen, SmokeFont, SmokeGeometry, SmokePlatform, ChatAccessor and DrawObserverMixin. The inherited harness keeps its readiness, empty-overlay, LoadingErrorScreen and natural TitleScreen checks. ProductionProbe runs after native readiness and overlay dismissal, before the shared harness.

Compile against the selected named game/Forge dependencies and MineTeX main output, but keep main output off the fixture JAR and production launch classpath. Gson and Forge are supplied by the selected game/loader dependencies; add no bundled dependency. The fixture has a genuine @Mod("minetex_production_smoke") entry and its own mods.toml, so Forge must discover and construct it through normal mod loading.

Use the dedicated source set's Mixin annotation processor with named->SRG mappings and its own `outTsrgFile` and `outRefMapFile`. Publish the refmap as exactly `minetex-production-smoke.refmap.json`; the fixture config names that file. Merge the AP's extra TSRG mappings with the selected named->SRG base mappings when renaming the fixture JAR, just as for the production MineTeX JAR. Do not reuse the main/dev fixture refmap. The `-PproductionSmoke` source set and `renameProductionSmokeJar` task supply that wiring.

## Fixture JAR and launch contract

The separate fixture JAR contains effective dev/minetex/smoke/** classes, this overlay's META-INF/mods.toml and minetex-production-smoke.mixins.json, and its generated minetex-production-smoke.refmap.json. Include game-matching pack.mcmeta from the existing resource-format generator so the fixture itself is a valid mod resource pack. Its manifest must contain:

```text
MixinConfigs: minetex-production-smoke.mixins.json
```

Exclude inherited fabric.mod.json, minetex-smoke.mixins.json, minetex.mixins.json and any other mods.toml or refmap. Do not bundle MineTeX production classes, its @Mod entry, core classes or JLaTeXMath into the fixture. The distributed MineTeX JAR must continue excluding every smoke class, config, refmap and fixture mod entry. The fixture must never enter ordinary development runs through a global config or classes-directory locator.

Launch the real Forge production client with the renamed MineTeX JAR and renamed fixture JAR in its normal mods directory. No early --mixin.config injection, development class directories, named game output or development refmap remapping properties. Supply only the evidence destination property `-Dminetex.smoke.screenshot=/absolute/path/forge-production.png`; artifact path/hash expectations are not accepted by the probe.

## Evidence and failure behavior

ProductionProbe requires FMLLoader.isProduction(), naming srg, actual SharedConstants game id 1.20.4, actual ForgeVersion 49.2.13 and matching FML version metadata. It checks that Forge instantiated this fixture's @Mod entry. It then obtains MineTeX's actual ModFile through ModList, resolves its primary path, rejects classes/virtual/nonregular/non-JAR sources, opens the JAR and checks its Forge metadata entry, and streams the physical file through SHA-256. Invalid mode, versions, registration, artifact or destination throw a strict error.

The expected game and full Forge dependency pin come from the fixture's own
`minetex-production-target.json` resource, checked against the selected catalog
when packaging. The shared Java probe can therefore serve an exact target's
resource overlay without accepting an expected artifact hash or path.

It logs the actual path/hash and writes forge-srg-runtime.json next to the screenshot, with these fields:

```json
{
  "minecraft": "1.20.4",
  "forge": "1.20.4-49.2.13",
  "production": true,
  "naming": "srg",
  "artifact_sha256": "<SHA-256 read from actual loaded MineTeX physical file>",
  "artifact_path": "<actual loaded ModFile path>"
}
```

That report establishes runtime/artifact identity, not rendering success. Before each launch the backend must remove old report, screenshot and .passed marker. Require a successful process, fresh runtime log/report, the shared natural TitleScreen log, full MINETEX_SMOKE PASS log, screenshot and .passed marker; reject loader/mixin/resource errors. Independently hash the built MineTeX SRG JAR and compare it with report artifact_sha256. Neither an expected path/hash supplied to a client nor a named development client counts as production proof.

## Primary API evidence

- [Official FG7 Mixin example](https://github.com/MinecraftForge/MDKExamples/blob/master/mixins-obfuscation/fg7/build.gradle): ForgeGradle >=7.0.29, Renamer 1.0.14, Mixin 0.8.7 processor and generated mappings.
- [Renamer 1.0.14 public API source](https://github.com/MinecraftForge/renamer/blob/1b6ada31538691c2cfae8b787bfd78f165ac2cc2/renamer-gradle/src/main/java/net/minecraftforge/renamer/gradle/RenamerExtension.java): public mapping conversion and class remapping. The published source archive SHA-256 is `dab5958eb3520bff71af36b10334b5e1af3b2e2541519d0fb80d8e86b4be4327`.
- [Mixin 0.8.5 runtime refmap parser](https://github.com/SpongePowered/Mixin/blob/0.8.5/src/main/java/org/spongepowered/asm/mixin/refmap/RemappingReferenceMapper.java): development remapping requires reverse classic SRG records. The real-plugin contract exercises that conversion and AP task ordering.
- [Official exact Forge downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.4.html): the tested installer is 1.20.4-49.2.13, SHA-1 `425dfd59b887e2357c6d0b447e52b94d4b3953ac`.
- [FMLLoader](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.4/fmlloader/src/main/java/net/minecraftforge/fml/loading/FMLLoader.java): isProduction, getNaming, versionInfo.
- [VersionInfo](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.4/fmlloader/src/main/java/net/minecraftforge/fml/loading/VersionInfo.java): mcAndForgeVersion.
- [ForgeVersion](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.4/src/main/java/net/minecraftforge/versions/forge/ForgeVersion.java): manifest-backed getVersion.
- [ModList](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.4/fmlcore/src/main/java/net/minecraftforge/fml/ModList.java): actual loaded mod object/container/file lookup.
- [ModFile](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.4/fmlloader/src/main/java/net/minecraftforge/fml/loading/moddiscovery/ModFile.java): getFilePath returns SecureJar's primary path.

## Reproduce the verified production client

Run Gradle on JDK 25, with a Java 17 toolchain available. On the verified 8 GiB
runner use one worker, Gradle 900 MiB, Mavenizer 1 GiB, initial heaps 32 MiB and
two active CPUs; the build explicitly reserves 4 GiB for decompilation.
`CLIENT_ROOT` below is an isolated installation directory; `JAVA17` is the
absolute Java 17 executable path.

```sh
./gradlew build -Pminecraft_version=1.20.4 --no-daemon --max-workers=1
./gradlew :forge:renameJar :forge:renameProductionSmokeJar \
  -PproductionSmoke -Pminecraft_version=1.20.4 --no-daemon --max-workers=1
python3 scripts/check-forge-srg.py 1.20.4
python3 scripts/check-forge-srg-fixture.py 1.20.4
python3 scripts/install-forge-1204-client.py "$CLIENT_ROOT" "$JAVA17"
python3 scripts/verify-forge-1204-client.py \
  --client-root "$CLIENT_ROOT" --profile 1.20.4-forge-49.2.13 --java "$JAVA17" \
  --artifact forge/build/1.20.4/libs/minetex-forge-1.20.4-0.1.0-srg.jar \
  --fixture forge/build/1.20.4/proof-fixtures/minetex-production-smoke-forge-1.20.4-0.1.0-srg.jar \
  --evidence build/smoke/1.20.4
bash scripts/verify-version.sh 1.20.4
```

The installer helper checks the official pinned installer SHA-1, reuses cached
inputs only when their checksums match, and runs the real headless installer.
The launcher reads the installed profile and its parent, selecting its actual
bootstrap/JVM arguments and Linux libraries. It stages only the two built SRG
JARs in a fresh game directory and passes only the screenshot destination to
the probe. Neither game/Forge binaries nor fixture JARs belong in distributions.
The fixture outputs stay under `forge/build/1.20.4/proof-fixtures/`.

Both helpers accept `--minecraft-version`; omitting it retains this exact 1.20.4
recipe. Each selected SRG catalog target must provide its exact Forge dependency
and `forge_installer_sha1`. Use separate installation roots and the actual
installed profile ID. This default recipe, including both development clients
and the rebuilt production fixture, passed again after the
[1.20.3 parameterization](../mc1203-production-smoke/README.md).

The real-plugin consumer/AP contract, AP-output regeneration, default/override
source overlays, actual smoke artifact filtering, 22 real mapped game method
references, exact core bytecode/licenses, and the unflagged 1.20.6 consumer path
also passed. The initial real clients caught a three-pixel glyph bearing defect;
the adapter correction passed unchanged probes in all three client modes.
The first remapper contract also caught ART rewriting untouched core classes.
Only game-facing classes now pass through ART; the final SRG archive retains
the exact original core/library class bytes, resources and notices.
Signs/books, online signed-message transport and third-party renderers remain
outside these chat checks. No other Minecraft target is promoted by this proof.
