# Minecraft 1.17 source audit

Private, source-only checkpoint from frozen1.17.1 PR34
`51ae263e52b2cc5c4db453e2ed75edb2d983969f`, tree
`0f5bb3de92d9a12ff42fcb66fa22fb6071a30938`, dated2026-11-01 Europe/Berlin.
This directory records facts and a **Fabric-only proposal**, not an implemented,
compiled or supported target. Only these three audit files change. No Boat call,
build, client, JDK probe, binary/tool download, catalog/root/shared Java edit,
push, PR or watch occurred. Existing prototypes, frozen refs, accepted images,
backing symlinks and the241-payload1.17.1 proof remain untouched.

## Exact release boundary

Exact Minecraft **1.17** has no Forge release in the inspected official indexes:

- The [exact release page](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.17.html)
  returns HTTP404; the site lists only1.17.1 under its1.17 family.
- [Official promotions](https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json)
  contain neither1.17-latest nor1.17-recommended.
- The complete [official Maven version index](https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml)
  has5096 versions: **zero** with exact Minecraft prefix1.17, versus114 with prefix
  1.17.1. Matching splits at the first hyphen; this is not a prefix search that
  confuses1.17 with1.17.1.

Consequently there is no exact Forge pin, installer checksum/independent sidecar,
userdev, MDK or FML runtime contract to invent or borrow from1.17.1. Parent confirmed
**Fabric-only** as the architecture, following existing1.21.2/1.20.5 catalog
precedent: future `loaders:['fabric']`, `forge:null`, Java16 and remap true. No
catalog entry is added here. Forge absence limits that loader, not Fabric.

[Exact Mojang metadata](https://piston-meta.mojang.com/v1/packages/0d9ace8a2ecfd1f4c782786f4b985a499240ff12/1.17.json)
is independently SHA1-verified and specifies `java-runtime-alpha`, **Java16**.
The official client mappings are6,431,705B, SHA1
`227d16f520848747a59bef6f490ae19dc290a804`, SHA256
`191b957aaa40b294402feef29651ae7a9f1263ec22c5382f3b8fa0a4918b0471`.
The [1.17-family Java documentation](https://docs.minecraftforge.net/en/1.17.x/gettingstarted/)
also specifies Java16; this does not create an exact Forge release.
Gradle's Java25 runtime and core Java8 bytecode remain separate from any future
actual Java16 compiler/client proof.

Standalone MCP configurations do exist. A bounded read of `config.json` from
`1.17-20210610.141446` declares Java16, ForgeFlower1.5.498.12/4GiB and
Vignette0.2.0.9, versus1.17.1's Vignette0.2.0.10; decompile configuration is equal.
This is a source/config fact, **not** a userdev pin, exact Forge release, executed
toolchain or proposed Fabric requirement. The Fabric Loom route uses official
mappings and does not require MCP/ForgeFlower, SRG, Slime or Bootstrap preparation.

[Evidence](evidence.json) pins URLs, metadata/mapping hashes, archive-entry hashes,
the selected source vector and the read-only leaf's report. All scratch is under
`/tmp/minetex-117-{audit,lifecycle}`. Only selected text/config/source entries were
fetched; no game, JDK, plugin or executable tool binary was downloaded.

## One real fixture API gap

The frozen1.17.1 selection has8 production,19 named-fixture and21 production-fixture
Java files, with resources1/2/5. Production-fixture files were inspected only as a
baseline: exact1.17 does not propose a Forge production fixture. The accepted
Java16/Gson-compatible shared Probe remains unchanged and needs no duplicate fix.

Of38 imported native mapping blocks,36 normalized named-declaration blocks match
1.17.1. One difference is an unused Minecraft.reserve field. The other is used:
`Screenshot.takeScreenshot(RenderTarget)` does **not** exist in1.17; its native
signature is `takeScreenshot(int,int,RenderTarget)`. The existing selected
`mc1214-smoke/SmokePlatform` therefore cannot compile unchanged against exact1.17.

Propose only a **late target-only SmokePlatform overlay**, retaining the existing
ClickEvent/HoverEvent constructors and consumer-owned/closed NativeImage contract.
Determine both integer arguments from the actual native Screenshot body and caller
before implementation/client acceptance; mappings expose window and render-target
dimensions but do not establish which dimensions the method uses. Do not guess
GUI-scaled dimensions, change capture extent or weaken visibility checks. No shared
caller, Harness, geometry abstraction or production Java change is justified.

Font/Glyph/FontSet, direct Options fields/mute, old matrices, Components, chat/native
message ID/time, initial LoadingOverlay descriptors, Screen/Gui and style/page
accessors show no other used declaration gap. Both official manifests pin the same
javabridge1.1.23 artifact; its official source exposes `GameVersion.getId()`, so the
existing version-check calls need no proposed source bridge. Both declare Gson2.8.0.
Existing Fabric Loader0.20.1 source declares Mixin0.8.7; the accepted JAVA_16/min0.8.4
resources express a minimum, not a claim that Fabric uses Forge's Mixin0.8.4.

[Mapped excerpts](mapped-symbols.txt) are declarations, not access flags, ABI/body
parity, call counts or weaving proof. Identical declarations do not authorize
native spacing/page/refresh-ID semantics by similarity. Preserve raw native-list
comparison, original Component/source/style/ID73/time, Options values and all
assertions. There is no GUI signature/tag attachment in the mapped native record;
this is not a claim about unrelated transport APIs. Chat only: no legacy
book/sign/document claim.

## Conditional implementation and closed proof proposal

Future source authorization would reuse the selected8 production Java and existing
JAVA_16 resources unchanged, and override just the named screenshot helper. The
named19 Java/resource2 counts would remain; no Forge fields, production-smoke set,
composite-module selector, Bootstrap allowlist or1.19 repair is needed. Existing
optional-loader settings/build/verifier plumbing already selects Fabric alone.
**No implementation or compute is authorized by this audit.**

A later separately authorized proof must close:

1. Actual Java16 compiler/client, effective Loader/Mixin/Gson versions, exact main
   Minecraft1.17/Java16 metadata and accepted development Java>=16 metadata;
   real Fabric compile/AP/refmaps/intermediary critical references, packaged
   core/math/fonts/notices, derived pack metadata and fixture exclusion.
2. Exact native vanilla and Loom-mapped per-class origins/hashes, mapping-resolved
   complete height instructions/members/constants/branches; actual wrap/private
   access, initial-vs-reload constructors/Consumer binding, original-first/once/
   unchanged Optional and exception behavior, later reload exclusion. No invented
   Forge prepared/installed stage or1.19 development repair.
3. Positive native draw/font/matrix/GUI caller, render/style/untouched-height read
   counts, saved0/.5/1 page budgets and fresh-ID versus refresh deletion/control
   flow before reusing the intentional refresh-only correction. Prove physical
   screenshot dimensions and capture ownership from the actual native body.
4. Actual Fabric client/full selected-loader verifier, natural Title/error guards,
   raw list/source/Component/ID/time/style/Options identity, replacement/rescale,
   focused style, ordinary spacing, native glyph centering/viewport, wrapping and
   clear/font cleanup. Individually inspect the visible capture and bind artifact
   hashes. There is no exact1.17 Forge/SRG/module317/Slime/Bootstrap client gate.
5. Export the actual full final remote input vectors, every helper output/recipe/
   command, original REDs, artifact hashes and capture bytes before stop. Required
   files must exist and be independently hash-read back on the host; no summary
   substituted for missing inventory bytes.

With only a target-local helper, propose **exact1.17 Fabric proof only**, without a
newer game suite. If native evidence reveals a real shared Java/caller change,
route its normalized design and affected regression first;1.17.1 Fabric is the
immediate same-family regression, not a nonexistent exact1.17 Forge production run.

Owner `minetex-legacy-backport`, T3 Code/Codex/OpenAI gpt-6.1-sol high; native leaf
`/root/audit117_lifecycle` provided source/API facts, not independent final review.
Audit ends here, holding for parent architecture/source and separate execution
coordination. No next target, implementation, compute or publication follows.
