# Development

Install a JDK 25 and set `JAVA_HOME` to it for the Gradle/Loom runtime. The
selected target determines the client and adapter Java version: Java 25 for
26.x and Java 21 for the verified 1.21.x targets. The checked-in Gradle wrapper
downloads Gradle 9.8.2. Run from the repository root:

```sh
./gradlew build
./gradlew :core:test
./gradlew :fabric:runClient
./gradlew :forge:runClient
```

Select an exact Minecraft target with `-Pminecraft_version=26.2`, for example:

```sh
./gradlew build -Pminecraft_version=26.2
./gradlew :fabric:runClient -Pminecraft_version=26.2
```

The build reads [`versions.json`](../versions.json) and the legacy catalog
[`compat/versions.json`](../compat/versions.json). After changing
targets, loader requirements or the mod version, regenerate the table with
`python3 scripts/verify-loader-matrix.py --write`. Omit `--write` to check it offline.

Each loader compiles separately for the selected game version and embeds that
exact version in its metadata.
Distributable jars are in `fabric/build/<minecraft>/libs/` and
`forge/build/<minecraft>/libs/`, with both loader and game version in each filename.
Use the jar matching your Minecraft version and loader.
A catalog entry can select `"loaders": ["fabric"]` with `"forge": null`
when that Minecraft release has no Forge artifact. `"loaders": ["forge"]`
selects a Forge-only target; omitting the field selects both loaders. Unavailable
loader projects are excluded before dependency resolution.
The initial Forge build downloads and prepares game development sources.
The toolchain resolver can also download the Java 8 helper used by Forge’s
development launcher; this helper does not determine the selected client’s Java version.

The development-only [client smoke fixture](../smoke/README.md) exercises actual
chat layout/rendering in an isolated client; it is excluded from both jars.

`core/` owns delimiter parsing and bounded headless rasterization without
Minecraft dependencies. `common/` converts display text to formula glyphs and
integrates with vanilla fonts/chat. The two loader projects compile the same
common sources. Ordered `source_set` overlays replace only files changed by an
older API family; they do not widen compatibility metadata without a build. New text surfaces can call `FormulaText.render` at their display
boundary without changing saved data or adding another math engine.

CI builds every catalog target on pushes to `main`, except when a push changes
only documentation, evidence or development-only fixtures. A pull request that changes
compiled sources or resources builds one target per source-overlay chain, plus
another only where a chain's targets differ in loader, Java, mapping or document mode. A catalog
edit builds the entries it adds or changes. Gradle files and other build logic build
every target, and an invalid catalog fails CI. [`scripts/ci-matrix.py`](../scripts/ci-matrix.py)
holds these rules. To build all targets for a branch, run the Build workflow manually
(**Actions → Build → Run workflow**).

To publish a release, set `mod_version` in `gradle.properties` on `main`, then
tag a `main` commit `v<mod_version>` and push the tag. The tagged commit must
already contain this release workflow (a tag push runs the commit's own workflow),
for example
`git fetch origin && git tag v0.1.0 origin/main && git push origin v0.1.0`.
Do not move a pushed release tag. The Build workflow rejects a tag that does not
match `mod_version` or is not on `main` before building. It then builds every
target and creates a GitHub Release with one jar per target and loader (Forge
SRG-runtime targets ship `…-srg.jar`) and notes generated from the merged pull
requests. If a target fails, no release is created; re-run the failed jobs to
finish it. If the release job itself fails, check the repository's Releases first:
a release that was already created makes a re-run fail, so delete the incomplete
release (not the tag) before re-running. A manual Build run on a tag only builds.

Version sources: [Mojang manifest](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json),
[Forge 26.4.1 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_26.4.1.html),
[Fabric's 26.3 example](https://github.com/FabricMC/fabric-example-mod/tree/26.3).
Dependency versions are pinned; there is no automatic claim to support later
Minecraft releases.
