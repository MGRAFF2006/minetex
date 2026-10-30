# Legacy Minecraft chat adapters

| Exact target | Java | Fabric | Forge |
| --- | --- | --- | --- |
| 1.21.11 | 21 | Build and client verified | Build and client verified |

Verified on 2026-10-30 with eight passing core tests, both actual clients in
isolated Xvfb/software OpenGL, and exact-version metadata/bundled-jar checks.
Both captures were byte-identical; [client screenshot](evidence/1.21.11-chat.png).
The accepted Forge preparation had zero heap failures and failed methods.

Select one exact target from [`versions.json`](versions.json):

```sh
./gradlew build -Pminecraft_version=1.21.11
./gradlew :fabric:runClient -Psmoke -Pminecraft_version=1.21.11
./gradlew :forge:runClient -Psmoke -Pminecraft_version=1.21.11
```

Gradle and Loom run on JDK 25. Minecraft 1.21.11 and its adapter target Java 21;
the shared parser/rasterizer is compiled against the Java 8 API. JLaTeXMath
1.0.7 and the existing math restrictions are unchanged.

Each catalog entry selects ordered source overlays. A later directory replaces
an earlier file with the same relative path, so 1.21.11 reuses the current font
renderer and display converter while replacing its chat mixins. Its fixture is
separate because older clients use different chat and GUI entry points.

A jar declares only its exact target. Compilation, a client smoke run, and visual
inspection are separate checks; shared source does not prove another version.
The smoke fixture exercises vanilla chat, with no world/server or account login.
It covers original component/signature retention, invalid source and currency,
styles and links, wrapping/rescaling, actual drawn glyph bounds, texture upload,
and cache clearing with restoration of ordinary chat spacing. It does not cover
online signed-chat delivery, third-party renderers, signs or books.

For an isolated full check, use [`scripts/verify-version.sh`](../scripts/verify-version.sh)
with Xvfb and software OpenGL. On a memory-limited build runner, Forge's MCP
preparation requires special care: its decompiler requests a 4 GiB initial heap.
A 4 GiB runner failed both with that default and with a 1.8 GiB cap; the latter
continued after internal `OutOfMemoryError` failures and produced invalid source.
Use the smallest runner that can actually complete preparation, and inspect its
internal log as well as Gradle's exit code. For an 8 GiB runner, the bounded command is:

```sh
_JAVA_OPTIONS='-Xms128m -Xmx4G -XX:ActiveProcessorCount=2' \
  scripts/verify-version.sh 1.21.11
```

Fresh screenshots, pass markers, logs and packaged-jar checks are written under
`build/smoke/<minecraft>/`. Inspect both screenshots for clipping and readability.
