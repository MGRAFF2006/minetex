# Legacy Minecraft chat adapters

| Exact target | Java | Fabric | Forge |
| --- | --- | --- | --- |
| 1.21.11 | 21 | Build and client verified | Build and client verified |
| 1.21.10 | 21 | Build and client verified | Build and client verified |
| 1.21.9 | 21 | Build and client verified | Build and client verified |
| 1.21.8 | 21 | Build and client verified | Build and client verified |
| 1.21.7 | 21 | Build and client verified | Build and client verified |
| 1.21.6 | 21 | Build and client verified | Build and client verified |
| 1.21.5 | 21 | Build and client verified | Build and client verified |
| 1.21.4 | 21 | Build and client verified | Build and client verified |
| 1.21.3 | 21 | Build and client verified | Build and client verified |
| 1.21.2 | 21 | Build and client verified | No Forge release |
| 1.21.1 | 21 | Build and client verified | Build and client verified |
| 1.21 | 21 | Build and client verified | Build and client verified |
| 1.20.6 | 21 | Build and client verified | Build and client verified |
| 1.20.5 | 21 | Build and client verified | No Forge release |
| 1.20.4 | 17 | Build and client verified | Build, named client and packaged SRG client verified (49.2.13) |
| 1.20.3 | 17 | Build and client verified | Build, named client and packaged SRG client verified (49.0.2) |
| 1.20.2 | 17 | Build and client verified | Build, named client and packaged SRG client verified (48.1.0) |
| 1.20.1 | 17 | Build and client verified | Build, named client and packaged SRG client verified (47.4.28) |
| 1.20 | 17 | Build and client verified | Build, named client and packaged SRG client verified (46.0.14) |
| 1.19.4 | 17 | Build and client verified | Build, named client and packaged SRG client verified (45.4.5) |
| 1.19.3 | 17 | Build and client verified | Build, named client and packaged SRG client verified (44.1.23) |
| 1.19.2 | 17 | Build and client verified | Build, named client and packaged SRG client verified (43.5.2) |
| 1.19.1 | 17 | Build and client verified | Build, named client and packaged SRG client verified (42.0.9) |
| 1.19 | 17 | Build and client verified | Build, repaired named client and packaged SRG client verified (41.1.0) |
| 1.18.2 | 17 | Build and client verified | Build, named client and packaged SRG client verified (40.3.12) |
| 1.18.1 | 17 | Build and client verified | Build, named client and packaged SRG client verified (39.1.2) |
| 1.18 | 17 | Build and client verified | Build, named client and packaged SRG client verified (38.0.17) |
| 1.17.1 | 16 | Build and client verified | Build, named client and packaged SRG client verified (37.1.1) |
| 1.17 | 16 | Build and client verified | No Forge release |

Verified between 2026-10-30 and 2026-11-01 with eight passing core tests, a real client for every
declared loader in isolated Xvfb/software OpenGL, and exact-version metadata/
bundled-jar checks. Targets with both loaders produced byte-identical captures.
Verified client captures: [1.21.11](evidence/1.21.11-chat.png), [1.21.10](evidence/1.21.10-chat.png), [1.21.9](evidence/1.21.9-chat.png), [1.21.8](evidence/1.21.8-chat.png), [1.21.7](evidence/1.21.7-chat.png), [1.21.6](evidence/1.21.6-chat.png), [1.21.5](evidence/1.21.5-chat.png), [1.21.4](evidence/1.21.4-chat.png), [1.21.3](evidence/1.21.3-chat.png), [1.21.2](evidence/1.21.2-chat.png), [1.21.1](evidence/1.21.1-chat.png), [1.21](evidence/1.21-chat.png), [1.20.6](evidence/1.20.6-chat.png), [1.20.5](evidence/1.20.5-chat.png), [1.20.4 production Forge](evidence/1.20.4-chat.png).
The accepted Forge preparation had zero heap failures and failed methods.
Minecraft 1.21.2 and 1.20.5 are Fabric-only; their catalog entries exclude Forge.
Natural title-screen startup and generated resource metadata were separately
verified for every declared loader on 1.21.11, 1.21.10, 1.21.4, 1.21.1, 1.21, 1.20.6
and 1.20.5, plus both loaders and the installed Forge SRG client on 1.20.4, 1.20.3, 1.20.2, 1.20.1, 1.20, 1.19.4, 1.19.3, 1.19.2, 1.19.1 and 1.19.
The shared-fixture regression also refreshed Fabric 1.21.5 natural startup. The remaining
captures establish chat rendering; their natural-startup refresh is pending.

Select one exact target from [`versions.json`](versions.json):

```sh
./gradlew build -Pminecraft_version=1.21.11
./gradlew :fabric:runClient -Psmoke -Pminecraft_version=1.21.11
./gradlew :forge:runClient -Psmoke -Pminecraft_version=1.21.11
```

Gradle and Loom run on JDK 25. Required client and adapter Java versions are
listed per target in the table above.
The shared parser/rasterizer is compiled against the Java 8 API. JLaTeXMath
1.0.7 and the existing math restrictions are unchanged.

Each catalog entry selects ordered source overlays. A later directory replaces
an earlier file with the same relative path, so 1.21.11 reuses the current font
renderer and display converter while replacing its chat mixins. Its fixture is
separate because older clients use different chat and GUI entry points.
The 1.21.9/1.21.10 family uses ResourceLocation identifiers and wraps display text
in ChatComponent; its fixture records actual GUI draw calls and prepared glyph
bounds because the newer private chat extractor is unavailable.
Minecraft 1.21.8 uses the earlier FontSet API with a shared CPU registry and a
small texture adapter. Its client regression checks vertical centering against
vanilla capital letters as well as row bounds; the new GUI pipeline places glyph
bounds directly, so applying the older 3D baseline adjustment shifted equations
three pixels down. Minecraft 1.21.5 shares the registry but adapts the older
texture and glyph constructors. Its fixture measures native `Font.drawInBatch`
vertices because that version predates prepared-text geometry. The 1.21.4/1.21.3
overlay also uses the earlier texture constructor and source-hover event API.
Its smoke fixture adapts click/hover construction and synchronous screenshot
capture while retaining the same native vertex measurements. Minecraft 1.21.1
and 1.21 additionally convert ARGB raster pixels to the older raw ABGR setter.
The 1.20.6/1.20.5 family also uses the older ResourceLocation constructor and
nine-method vertex API. Forge 50 supplies Mixin 0.8.5, so this family declares
JAVA_17 Mixin compatibility while its actual client and adapter remain Java 21.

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
A global 4 GiB cap on every JVM also exhausted an 8 GiB runner on 1.21.9.
Keep the Gradle coordinator smaller while preserving decompiler headroom, and
inspect the internal log as well as Gradle's exit code. Forge forwards
`--decompile-memory 4G` explicitly, keeping Mavenizer at 1 GiB while the heavy
decompiler gets 4 GiB. The verified profile is:

```sh
JAVA_TOOL_OPTIONS='-Xmx1G' \
  _JAVA_OPTIONS='-Xms32m -XX:ActiveProcessorCount=2' \
  GRADLE_OPTS='-Dorg.gradle.jvmargs=-Xmx900m' \
  scripts/verify-version.sh 1.21.8
```

Fresh screenshots, pass markers, logs and packaged-jar checks are written under
`build/smoke/<minecraft>/`. Inspect both screenshots for clipping and readability.

For Forge catalog entries with `forge_srg: true`, the named development artifact is
`-dev.jar`, and normal consumers/CI select `-srg.jar`. Renamer 1.0.14 and the
Mixin 0.8.7 processor are applied only for that flag. Development uses a complete
refmap and reverse classic SRG mappings for Forge's Mixin 0.8.5. Packaging removes
smoke refmap entries from every context and preserves core/library class bytes
and license resources. The actual `-Psmoke` Forge artifact passed this check.
Forge targets without that flag use the normal production jar without the `-srg` suffix.

The separate [production fixture](mc1204-production-smoke/README.md) passed in an
officially installed Forge 49.2.13 client on Java 17, with production/SRG mode,
loaded-JAR hash, natural title startup and the full rendering regression checks.
The [runtime report](evidence/1.20.4-runtime.json) identifies the tested binary;
its temporary loaded path was checked before the isolated game directory was
removed. This establishes exact 1.20.4 proof, not compatibility with other SRG
versions. The [fixture README](mc1204-production-smoke/README.md#reproduce-the-verified-production-client)
contains the executed installation, packaging and launch recipe.

Minecraft 1.20.3 reuses the 1.20.4 Java adapters and unchanged rendering checks.
Its [production fixture overlay](mc1203-production-smoke/README.md) supplies exact
game/Forge metadata. Both development clients and the installed Forge 49.0.2
production client passed; their captures are byte-identical. The
[production capture](evidence/1.20.3-chat.png) and
[loaded-artifact report](evidence/1.20.3-runtime.json) record this exact target.
The parameterized installer and launcher retain 1.20.4 as their default;
that invocation also passed a fresh complete 1.20.4 regression.

Minecraft 1.20.2 also reuses these Java adapters. Its
[exact fixture and executed recipe](mc1202-production-smoke/README.md),
[production capture](evidence/1.20.2-chat.png) and
[loaded-artifact report](evidence/1.20.2-runtime.json) record passing Fabric,
named Forge and installed Forge 48.1.0 clients. Forge 48's development loader
requires main/core output and the three bundled math/font JARs in one mod group;
the ordinary JVM classpath alone did not expose them to the game. This binding
is enabled only for exact 1.20.2, 1.20.1, 1.20, 1.19.4, 1.19.3, 1.19.2, 1.19.1 and 1.19. The production launcher also honors its profile's
client filename exclusion without changing client bytes or profile arguments.

Minecraft 1.20.1 reuses the production adapters and adds a
[readiness fixture](mc1201-smoke/README.md), since that client predates the native
readiness getter. A per-instance callback flag preserves the natural-title,
overlay and error-screen guards in both fixture modes. Both development clients
and the installed Forge 47.4.28 production client passed, with byte-identical
captures. See the [executed recipe](mc1201-production-smoke/README.md),
[capture](evidence/1.20.1-chat.png) and [runtime report](evidence/1.20.1-runtime.json).
The shared helper change also passed a fresh complete 1.20.2 regression,
including its rebuilt production fixture and both development clients.

Minecraft 1.20 reuses the same production adapters and callback readiness fixture.
Its [exact fixture and executed recipe](mc120-production-smoke/README.md),
[capture](evidence/1.20-chat.png) and [runtime report](evidence/1.20-runtime.json)
record passing Fabric, named Forge and installed Forge 46.0.14 clients. All three
captures are byte-identical. Before launch, actual ForgeGradle environment
inheritance and a complete core/math/font byte comparison verified the composite
development module. No shared helper or production Java change was needed.

Minecraft 1.19.4 adds a thin [PoseStack/RenderType overlay](mc1194/README.md)
while sharing the registry, text conversion and complete smoke harness. Its
[fixture](mc1194-smoke/README.md) observes the actual chat `Font.drawShadow` call
and wraps only the initial loading-overlay consumer for readiness. Both named
clients and installed Forge 45.4.5 passed, with byte-identical captures. See the
[production recipe](mc1194-production-smoke/README.md),
[capture](evidence/1.19.4-chat.png) and [runtime report](evidence/1.19.4-runtime.json).

Minecraft 1.19.3 shares those production adapters and the initial-loading wrapper.
Its [fixture](mc1193-smoke/README.md) adapts the earlier boolean font overload and
uses a shared game-independent bounds value because the navigation rectangle
type is absent. Actual coordinates, exclusive bottom edges, finite/no-vertices
guards and every geometry assertion are preserved. Both named clients and
installed Forge 44.1.23 passed; see the [recipe](mc1193-production-smoke/README.md),
[capture](evidence/1.19.3-chat.png) and [runtime report](evidence/1.19.3-runtime.json).
The [affected-fixture regressions](evidence/1.19.3-regressions.json) cover all
three geometry implementations: 1.19.4 in all three modes, Fabric 1.21.5, and
both named 1.21.10 clients. Their captures exactly match the frozen baselines.

Minecraft 1.19.2 adds target-only old-matrix and shorter chat-render adapters.
Small fixture bridges retain the raw header-signature accessor and muted audio;
the existing vertex collector, bounds and assertions remain intact. Its
[fixture](mc1192-smoke/README.md) mirrors the verified native GUI caller pose
and checks transformed glyph bounds against the controlled GUI viewport.
Both named clients and installed Forge 43.5.2 passed with identical visible
[captures](evidence/1.19.2-chat.png); see the
[runtime report](evidence/1.19.2-runtime.json) and
[executed recipe](mc1192-production-smoke/README.md).
The [fresh 1.19.3 regression](evidence/1.19.2-regression.json) covers both default
bridges in all three modes and matches the frozen images.

Minecraft 1.19.1 reuses the unchanged 1.19.2 production and fixture Java,
including its native caller pose and transformed viewport guard. Only exact
metadata and the two legacy Forge binding selectors changed. Both named clients
and installed Forge 42.0.9 passed with identical visible captures; see the
[executed recipe](mc1191-production-smoke/README.md),
[capture](evidence/1.19.1-chat.png) and [runtime report](evidence/1.19.1-runtime.json).
Exact vanilla/Forge bytecode audits, callback/viewport probes, environment
inheritance and the complete core/math/font byte oracle passed before clients.

Minecraft 1.19 adapts generic native GUI records and integer message IDs rather
than later GUI signature/tag attachments. Its [fixture recipe](mc119-production-smoke/README.md),
[capture](evidence/1.19-chat.png) and [verification](evidence/1.19-verification.json)
cover both named clients and installed Forge 41.1.0 production. A narrow target
fix preserves raw nonzero-ID records during native rescale while retaining fresh
same-ID replacement. The unchanged shared assertions also passed fresh 1.19.1
three-mode and 1.19.3 Fabric regressions. ForgeFlower's corrupt named height
branch needs a pinned [build-only development repair](../gradle/forge-native-chat-parity.md)
with checksum-verified prepared official input; normal builds and shipping mod
JARs are independent of it. No GUI-attached signature or online transport claim
is made for this exact target.

Minecraft 1.18.2 adapts TextComponent, CPU-only glyph metrics and direct Options
fields. Only rendering/hit-test spacing reads change; native height and saved
options remain intact. Both named clients and installed Forge 40.3.12 passed:
[capture](evidence/1.18.2-chat.png), [runtime hash](evidence/1.18.2-runtime.json),
[verification](evidence/1.18.2-verification.json), [recipe](mc1182-production-smoke/README.md).
The exact client-only [Bootstrap package export](evidence/1.18.2-launcher.json)
fixes development launch access while leaving production and Fabric launchers
unchanged. A separate [resolved-member/control-flow comparison](evidence/1.18.2-height-parity.json)
matches installed SRG and prepared named height code on this version;
the 1.19 development-game repair is not applied. Fresh 1.19 all-three-mode and
1.19.3 Fabric regressions cover the shared literal/options fixture delegates.
The older GUI record stores component/ID/time, with no signature/tag attachment.
Minecraft 1.18.1 reuses the exact 1.18.2 production and fixture Java. Only exact
metadata, the two composite Forge selectors and the client-export allowlist change.
Both named clients and installed Forge 39.1.2 passed with identical visible
[captures](evidence/1.18.1-chat.png); see the [runtime hash](evidence/1.18.1-runtime.json),
[verification](evidence/1.18.1-verification.json) and [recipe](mc1181-production-smoke/README.md).
Its own [launcher proof](evidence/1.18.1-launcher.json) preserves the older ten
vendor arguments and seven-module path. [Resolved height parity](evidence/1.18.1-height-parity.json)
passes without the 1.19 repair. The older native record/Options capability limits
are the same as 1.18.2. Main integration is [statically bound](evidence/1.18.1-integration.json)
to the tested inputs; it is not a fresh merged-head client run.

Minecraft 1.18 reuses the same selected Java and adds exact metadata. Both named
clients and installed Forge 38.0.17 passed with identical visible
[captures](evidence/1.18-chat.png); see the [runtime hash](evidence/1.18-runtime.json),
[verification](evidence/1.18-verification.json) and [recipe](mc118-production-smoke/README.md).
The exact client-only Bootstrap export is independently proved for its older
0.1.17 launcher. A corrected preparation guard rejects kernel-kill footers and
missing/invalid configured source archives. The single corrective preparation
passed on 16 GiB with the original JVM heaps after an 8 GiB kernel OOM.
The final full remote inventory file was not exported; actual prebuild hashes,
postexecution attestations and separately labeled local expected bindings remain
available. This evidence limit is retained explicitly for final review and CI.


Minecraft 1.17.1 reuses the selected rendering and named-fixture Java on an actual
Java 16 runtime. Exact resources declare Mixin 0.8.4/JAVA_16; its Fabric development
fixture also declares Java 16. The shared production fixture uses streaming SHA256
formatting and the older public Gson reader API supported by Gson 2.8.0.
Both named clients and installed Forge 37.1.1 passed with identical visible
[captures](evidence/1.17.1-chat.png); see the [runtime hash](evidence/1.17.1-runtime.json),
[verification](evidence/1.17.1-verification.json) and [recipe](mc1171-production-smoke/README.md).
The original production run is bound to unchanged main and fixture hashes after
the development-only metadata repair. A fresh rebuilt 1.18 production fixture
passed with the original main and capture hashes. Complete actual preclient and
postexecution input vectors are published with the evidence. The older GUI record
and chat-only capability limits remain unchanged; this establishes exact 1.17.1,
not an earlier Minecraft compatibility floor.


Minecraft 1.17 is Fabric-only: the official Forge indexes contain no exact release.
It reuses the 1.17.1 production Java and Java 16 resources, with one target-only
screenshot helper for the native three-argument capture method. Native bytecode
shows capture uses the render target's physical width and height; image ownership
and existing chat assertions remain unchanged. Its single actual Java 16 Fabric
client and full selected-loader verifier passed; see the [capture](evidence/1.17-chat.png),
[verification](evidence/1.17-verification.json), [source binding](evidence/1.17-source-attestation.json)
and [recipe](mc117-smoke/README.md). The shipping remapped artifact is checked
separately from the development-classpath client; no installed packaged-client,
Forge or newer-game regression claim is made. Complete actual preclient and
postexecution input vectors are published. Exact 1.17 does not establish support
for earlier versions, legacy books/signs or network transport.
