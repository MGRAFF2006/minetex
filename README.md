<img src="assets/icon.svg" width="64" height="64" alt="">

# MineTeX

Client-side LaTeX math for Minecraft Java. The first version renders equations
inline in chat, with **Fabric and Forge builds for Minecraft 26.3, 26.2 and 26.1.x**
(Java 25 for these releases).

Install the matching loader and put its MineTeX jar in your client's `mods`
folder. JLaTeXMath and its fonts are bundled; Fabric API is not required.
Servers and other players do not need the mod: the original text is sent and
stored normally. Players without MineTeX see the LaTeX source.

## Write math

Use explicit delimiters in ordinary chat:

```text
Euler: \(e^{i\pi}+1=0\)
A fraction: $$\frac{1}{\sqrt{2}}$$
Basel: \(\sum_{n=1}^{\infty}\frac{1}{n^2}=\frac{\pi^2}{6}\)
```

Both delimiters produce inline math. Single dollar signs stay ordinary text,
so `$5` remains a price. Hover an equation to read its source (existing server
hover text takes precedence). Normal text, colours and click actions are kept.
Invalid, unsupported or oversized formulas display their original source.
No TeX installation, web service or shell process is used.

![MineTeX rendering math in the Minecraft 26.3 Forge client smoke fixture](assets/chat-preview.png)

The supported math dialect includes fractions, roots, scripts, Greek letters,
sums, integrals, common operators, accents and fixed matrix/cases environments.
It deliberately excludes macro definitions, file inclusion, arbitrary dimensions,
array column expansion and document preambles. The command allowlist is in
[`FormulaRenderer`](core/src/main/java/dev/minetex/core/FormulaRenderer.java).

## Verified game versions

Each exact target below passed both distribution builds, the shared eight core
tests, both isolated vanilla client smoke flows and packaged-metadata checks.
Both screenshots per target matched byte-for-byte and were visually inspected.

| Minecraft | Java | Fabric Loader | Forge | Client capture |
| --- | --- | --- | --- | --- |
| 26.3 | 25 | 0.20.1 | 66.1.2 | [Verified](assets/chat-preview.png) |
| 26.2 | 25 | 0.20.1 | 65.1.5 | [Verified](assets/backports/26.2-chat.png) |
| 26.1.2 | 25 | 0.20.1 | 64.1.5 | [Verified](assets/backports/26.1.2-chat.png) |
| 26.1.1 | 25 | 0.20.1 | 63.0.2 | [Verified](assets/backports/26.1.1-chat.png) |
| 26.1 | 25 | 0.20.1 | 62.0.9 | [Verified](assets/backports/26.1-chat.png) |

Older verified targets and their client captures are listed in the
[legacy compatibility table](compat/README.md). A target is added only after its
own build and client verification; sharing source does not establish support.

## Current scope and limits

- **Implemented:** received player, server and local system chat, including chat
  history rewrapping. Original message components and signatures remain intact.
- **Next:** signs/hanging signs and book reading, including lectern screens.
  Editing fields keep source text. Tooltips, item names/lore, scoreboards,
  subtitles, titles and entity labels are later candidates.
- Compatibility is declared only for exact catalog targets. Snapshots,
  NeoForge, Bedrock, shader mods and alternate chat renderers are not claimed.
- Equations fit a 16-pixel text area. Chat uses at least 18-pixel rows once
  equations are present, preserving larger configured spacing; clearing chat
  restores vanilla spacing. Tall matrices can still be small, and there is no
  display-math layout yet. A formula is an indivisible wrapping unit, so very
  narrow chat can overflow.
- Delimiters must occur within one styled text run. A server splitting an
  equation across differently styled components leaves it as source text.
- Rendering is bounded to 512 source characters, 16 brace levels, 64 commands
  and a 1024 × 256 raster. Up to 256 distinct equations / 16 MiB of raster data
  are retained per chat session, with a separate 128-entry / 8 MiB renderer cache.
  At capacity, new equations stay as source; clearing chat with **F3+D** frees
  textures and resets the budget. Resource reloads do not discard chat equations.

## Develop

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

The version catalog is [`versions.json`](versions.json); older API-family ports
can add targets in `compat/versions.json`. Each loader compiles separately for
the selected game version and embeds that exact version in its metadata.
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

The development-only [client smoke fixture](smoke/README.md) exercises actual
chat layout/rendering in an isolated client; it is excluded from both jars.

`core/` owns delimiter parsing and bounded headless rasterization without
Minecraft dependencies. `common/` converts display text to formula glyphs and
integrates with vanilla fonts/chat. The two loader projects compile the same
common sources. Ordered `source_set` overlays replace only files changed by an
older API family; they do not widen compatibility metadata without a build. New text surfaces can call `FormulaText.render` at their display
boundary without changing saved data or adding another math engine.

Version sources: [Mojang manifest](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json),
[Forge 26.3 downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_26.3.html),
[Fabric's 26.3 example](https://github.com/FabricMC/fabric-example-mod/tree/26.3).
Dependency versions are pinned; there is no automatic claim to support later
Minecraft releases.

## Licenses

MineTeX's own code is MIT licensed. Bundled JLaTeXMath 1.0.7 and its Greek/Cyrillic
font modules retain their upstream GPL and font licenses and notices. The core
library's license includes an independent-module linking exception. Original
notices remain inside the nested Fabric jars and under `META-INF/licenses/` in
the Forge jar. [Upstream source for these exact dependencies](https://github.com/opencollab/jlatexmath/tree/1.0.7)
is available; source jars are also published on Maven Central.
