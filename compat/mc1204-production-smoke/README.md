# Genuine Forge 1.20.4 production smoke fixture

Source-only handoff for exact Minecraft 1.20.4 / Forge 49.2.13. No build, production launch or compatibility claim has been made. Root/backend/catalog files are untouched.

## Source and compile contract

Use a dedicated Java 17 fixture source set with these ordered overlays, replacing equal relative paths rather than compiling duplicates:

```json
["compat/pre12111-smoke", "compat/mc1215-smoke", "compat/mc1214-smoke", "compat/mc1206-smoke", "compat/mc1204-smoke", "compat/mc1204-production-smoke"]
```

This last overlay replaces only SmokeClientMixin. Keep the inherited SmokeHarness, SmokeScreen, SmokeFont, SmokeGeometry, SmokePlatform, ChatAccessor and DrawObserverMixin. The inherited harness keeps its readiness, empty-overlay, LoadingErrorScreen and natural TitleScreen checks. ProductionProbe runs after native readiness and overlay dismissal, before the shared harness.

Compile against the selected named game/Forge dependencies and MineTeX main output, but keep main output off the fixture JAR and production launch classpath. Gson and Forge are supplied by the selected game/loader dependencies; add no bundled dependency. The fixture has a genuine @Mod("minetex_production_smoke") entry and its own mods.toml, so Forge must discover and construct it through normal mod loading.

Use the dedicated source set's Mixin annotation processor with named->SRG mappings and its own `outTsrgFile` and `outRefMapFile`. Publish the refmap as exactly `minetex-production-smoke.refmap.json`; the fixture config names that file. Merge the AP's extra TSRG mappings with the selected named->SRG base mappings when renaming the fixture JAR, just as for the production MineTeX JAR. Do not reuse the main/dev fixture refmap. Backend owner supplies the exact tasks and build wiring.

## Fixture JAR and launch contract

The separate fixture JAR contains effective dev/minetex/smoke/** classes, this overlay's META-INF/mods.toml and minetex-production-smoke.mixins.json, and its generated minetex-production-smoke.refmap.json. Include game-matching pack.mcmeta from the existing resource-format generator so the fixture itself is a valid mod resource pack. Its manifest must contain:

```text
MixinConfigs: minetex-production-smoke.mixins.json
```

Exclude inherited fabric.mod.json, minetex-smoke.mixins.json, minetex.mixins.json and any other mods.toml or refmap. Do not bundle MineTeX production classes, its @Mod entry, core classes or JLaTeXMath into the fixture. The distributed MineTeX JAR must continue excluding every smoke class, config, refmap and fixture mod entry. The fixture must never enter ordinary development runs through a global config or classes-directory locator.

Launch the real Forge production client with the renamed MineTeX JAR and renamed fixture JAR in its normal mods directory. No early --mixin.config injection, development class directories, named game output or development refmap remapping properties. Supply only the evidence destination property `-Dminetex.smoke.screenshot=/absolute/path/forge-production.png`; artifact path/hash expectations are not accepted by the probe.

## Evidence and failure behavior

ProductionProbe requires FMLLoader.isProduction(), naming srg, actual SharedConstants game id 1.20.4, actual ForgeVersion 49.2.13 and matching FML version metadata. It checks that Forge instantiated this fixture's @Mod entry. It then obtains MineTeX's actual ModFile through ModList, resolves its primary path, rejects classes/virtual/nonregular/non-JAR sources, opens the JAR and checks its Forge metadata entry, and streams the physical file through SHA-256. Invalid mode, versions, registration, artifact or destination throw a strict error.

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

- [FMLLoader](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.4/fmlloader/src/main/java/net/minecraftforge/fml/loading/FMLLoader.java): isProduction, getNaming, versionInfo.
- [VersionInfo](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.4/fmlloader/src/main/java/net/minecraftforge/fml/loading/VersionInfo.java): mcAndForgeVersion.
- [ForgeVersion](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.4/src/main/java/net/minecraftforge/versions/forge/ForgeVersion.java): manifest-backed getVersion.
- [ModList](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.4/fmlcore/src/main/java/net/minecraftforge/fml/ModList.java): actual loaded mod object/container/file lookup.
- [ModFile](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.4/fmlloader/src/main/java/net/minecraftforge/fml/loading/moddiscovery/ModFile.java): getFilePath returns SecureJar's primary path.

Only source/resource checks were performed. Compilation/AP/refmap integration, actual production launch and artifact-hash comparison remain backend-owned verification gaps.
