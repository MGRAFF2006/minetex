# Forge 1.19 named-development chat parity

This build-only repair is limited to Minecraft1.19, Forge1.19-41.1.0,
ForgeGradle7.0.29 and Renamer1.0.14. **Verified privately on 2026-10-31** at
`a85a7ec3e4dc1bcffc77748b25a1f342013676ec`: the loaded-plugin, producer,
mapping, prepared-input and derived-game gates passed before client launch.
A fresh named client then passed every unchanged native assertion, followed by
the full1.19 three-mode recipe and the shared-bridge regressions below. This
does not establish any additional target or substitute for final review/CI.

The saved source localization identifies ForgeFlower1.5.605.4 in
MCP1.19-20220607.102129 as the first wrong producer. Upstream bytecode divides
the selected focused/unfocused chat height by spacing+1. The decompiled source
divides only the unfocused branch, and the recompiled named development game
inherits that error. The exact Forge/MCP producer has no ChatComponent patch.
MineTeX's shipping pagination, adapters and assertions remain unchanged.

## Prepared input and task boundary

Supply `-PforgeNativeClientRoot=<already verified official installation>` to the
affected named Gradle client run. Only these two installation files are read:

| File | Required content |
| --- | --- |
| `versions/1.19/1.19.json` | SHA1 `14bbfb25fb1c1c798e3c9b9482b081a78d1f3a9d` |
| `versions/1.19/1.19.jar` | SHA1 `c0898ec7c6a5a2eaa317770203a1554260699994`,21462385bytes |

These are pinned to Mojang's [public version metadata](https://piston-meta.mojang.com/v1/packages/14bbfb25fb1c1c798e3c9b9482b081a78d1f3a9d/1.19.json),
selected from its [version manifest](https://piston-meta.mojang.com/mc/game/version_manifest_v2.json).
Keep the prepared installation outside the generated `forge/build/1.19/native-chat-parity/` namespace. Canonical ancestor/alias checks run before contract reports or cleanup; inputs nested beneath generated outputs are rejected.

The helper performs no network, installation, Mavenizer CLI, recursive cache
lookup or writes to the installation/global caches. Absent/stale input rejects
the affected run. `compileJava`, `build`, `assemble` and publication do not
depend on this installation, helper or derived game. Other targets do not apply
the script or resolve its ASM tool configuration.

The original named game is selected by a public component-filtered artifact
view before mapping its provider, then checked by component/variant identity
and pinned to SHA256
`a62732c43d515068b973e3544cd6281e8cde9d26ca223d2a10405b3d845a8a09`.
Its ChatComponent entry must have SHA256
`9f3fe47bae180b7b672763df538574f9e0c88dc38e74244615db93b23013e7ba`.
An already fixed or changed artifact fails closed and needs fresh inspection.
The filtered view has no task producers; the unfiltered runtime view carries
`:core:jar`. The actual client dry-run confirms the game-only provider can be
queried during consumer dependency discovery without forcing that project task.

## Transformation and preservation

The main Minecraft dependency's actual public `toObf` provider supplies the
mapping. Public Renamer1.0.14 converts it to classic SRG for selecting the one
native donor class, then public `RenameJar.reverse=true` remaps that thin class
archive. No second MinecraftDependency is registered. The original native
method is also normalized independently with public ASM against that same
forward map; Renamer's method must retain identical normalized instructions,
references and branch targets.

The public `RenameJar` task is registered directly with the pinned Renamer
extension as its constructor argument. The extension's `classes(...)` factory
automatically attaches its task to `assemble`, which would wrongly make normal
builds require the prepared installation. In the exact published implementation,
`from(TaskProvider)` sets the single input property and `mappings(Provider)`
uses `getMap().setFrom(...)`, replacing the constructor's main.toSrg convention.
The executable pinned contract positively requires only the actual main.toObf
file, reverse=true and the selected thin donor input. It checks that
`compileJava`/`assemble`/`build`/`check` have no parity producer dependencies.
Registration and `provider.configure(...)` are separate calls: a trailing
closure on the varargs registration is otherwise a second constructor argument.
Applied scripts also need each loaded plugin's public classloader to obtain
its exact task/interface type; direct imports are not visible to that script.

The helper requires both focus paths to read spacing and divide before return,
the known narrow instruction/member set, and compatible member accessibility,
owners and static/instance invocation kinds in the existing named Forge game.
Only `getHeight()I` Code is grafted. The destination annotations, access and
other non-Code method attributes remain exact. Fields and every other method
are checked as raw classfile member bytes. Every other archive entry, including
manifest/module descriptors/resources, is copied and checked byte-for-byte.
Signed or duplicate-entry archives are rejected. Frames come from the mapped
native method; no guessed hierarchy/frame recomputation is used.

The explicit helper configuration uses public ASM9.10.1 (`asm`, `asm-tree`,
`asm-commons`), [BSD3 licensed](https://asm.ow2.io/license.html), only to compile
and run this build tool. These dependencies and helper classes are absent from
MineTeX's source sets and distributions.

## Pinned internal run integration

This integration deliberately uses a pinned internal-contract exception for the public
`getMinecraftClasspath()` and `getRuntimeClasspath()` collections on
`net.minecraftforge.gradle.internal.SlimeLauncherRunTask`. This package is
**not a documented stable API**. The script checks the resolved FG7.0.29
component, concrete decorated SlimeLauncherExec task, public zero-argument
getter types and returned ConfigurableFileCollections. A different contract
fails without private-field reflection or a fallback route.

For `:forge:runClient`, capture the original provider roots and replace exactly
one proven game artifact in both collections at the same position. The derived
copy keeps the original basename, manifest/module descriptors and all other
paths/order; launcher ignore-list properties and bootstrap classpath are not
rewritten. A second game root is rejected. Compile/distributable configurations
remain unchanged. The real client and concrete class-load URI confirmed this
binding; no second game root or global cache replacement was used.

The producer graph is `validate prepared input → convert actual mapping →
extract donor → donor Jar → reverse RenameJar → derive game → verify run
binding → runClient`; the helper compiler feeds the validation/extraction/
derivation tasks. The pinned task contract precedes the earliest parity
producers, before Gradle finalizes their input-provider metadata. Provider
snapshots refer to the original collections' roots, preventing self-reference.
The snapshots/replacement are configured in an `afterEvaluate` callback after
FG's earlier finish callback, using `tasks.named('runClient').configure`.
Actual diagnostics showed an earlier `configureEach` captured two empty
collections, then FG's registration action overwrote their replacement. After
the correction, the original collections had101/106paths with exactly one
ChatComponent owner each, and only that entry changed in both collections.
The executable contract traverses the producer dependencies and checks
the unchanged `runClient` identity without `runClientFor...` aliases. In the
pinned FG implementation the latter are introduced when a second Minecraft
dependency is registered; this avoids adding another internal registry getter.
The parity contract is run-only/explicit and is not attached to `check`.

## Tested offline contract

Run with an existing JDK17 and cached ASM artifacts:

```sh
python3 scripts/test-forge-native-chat-parity.py \
  --java-home "$HOME/.local/share/mise/installs/java/temurin-17.0.20+101" \
  --gradle-home /path/to/existing/gradle-9.8.2 \
  --forgegradle-sources /path/to/cached/forgegradle-7.0.29-sources.jar
```

The optional final two arguments compile the actual published interface against
the installed Gradle API, reflect its two getter signatures, and parse the
production Gradle script. The source JAR must match the inspected SHA256
`c301b85ddee99fc11c223047531dba2352eaaf7686163503c0691b4c957fdbc4`.
This is a static published-API contract, not a loaded real-plugin task test.

The real helper's synthetic contract reproduces focused height60 instead of40
at spacing.5, then compares96 focused/unfocused/height/spacing cases with its
native donor. Four other methods stay byte-identical, destination annotations
survive, and only the selected archive entry changes. It rejects the old bad
native flow, an unknown opcode, missing method, inaccessible referenced member
and signed archive. Production CLI pins reject synthetic archives; absent or
invalid installation/named input clears stale helper outputs. No game files or
downloads are used by this test.
Before cleanup, both generated paths are checked against every read input,
including filesystem aliases. Four additional CLI cases cover an output-parent
symlink, a direct input path, a hardlink and a report-parent alias; input bytes
must remain unchanged. The old guard deleted the temporary sentinel through
the parent symlink; the corrected helper rejects all four cases before deletion.

## Validation recipe

With the exact target source and prepared installation, first run the pinned
task contract and producer graph without a client:

```sh
./gradlew --no-daemon --max-workers=1 -Pminecraft_version=1.19 \
  -PforgeNativeClientRoot=/verified/official/installation \
  :forge:verifyForgeNativeChatContract :forge:verifyForgeNativeChatRunBinding
./gradlew --no-daemon --max-workers=1 -Pminecraft_version=1.19 -Psmoke \
  -PforgeNativeClientRoot=/verified/official/installation \
  :forge:runClient --dry-run
```

Use the existing runner's authorized JDK/memory profile. The validation used
cached JDKs/ASM, Gradle offline and public Mavenizer offline/cache-only flags;
no game, JDK or decompiler downloads were needed. Missing/stale inputs were
rejected. Injecting the main.toSrg mapping or a parity dependency into normal
check was rejected; the latter was caught through its enclosing build root.
The no-root-property contract and normal build/check dry-run passed. The actual
smoke client consumer dry-run and binding also passed before the JVM launch.

The full verifier's internal Gradle calls used a uniquely owned temporary init,
inert unless `MINETEX_VALIDATION_OFFLINE=1`, to apply the same public offline/
cache-only policy. A public client JVM option enabled class-load logging only
for the affected run. Its exact content/hash and activation are in the exported
own reports. Exit handling removed the init; removal and no active Java/Xvfb
jobs were checked before the same8GiB box stopped at2026-10-31T01:12:17.554Z.

For the complete three-mode verifier, set
`MINETEX_FORGE_NATIVE_CLIENT_ROOT=/verified/official/installation` when calling
`bash scripts/verify-version.sh 1.19`. Only that target's named Forge invocation
receives one quoted `-PforgeNativeClientRoot=...` argument. Builds, Fabric and
other targets receive none. An absent/empty value preserves the affected-run
failure. `python3 scripts/test-native-client-routing.py` captures the real
verifier's commands with a spaced path, missing/empty input and unaffected
targets, without running Gradle, Xvfb or games; all five cases passed.

Build-owned reports are in `forge/build/1.19/native-chat-parity/`:
`prepared-input.json`, `native-input.json`, `derived-game.json`, `task-contract.json`,
`run-binding.json`.
They record input/mapping/donor/original/derived hashes and both run collections.
Export only own reports/logs/captures, never game/Forge/helper dependency JARs.

## Exact runtime result

The comparison retains the frozen1b named RED at saved spacing.5 (expected14,
actual20) with original game/class fingerprints above. No baseline source file
was swapped. All60 selected production/fixture Java files matched frozen runtime
`2c4bc93cbe5d53b1eaaa29d872e503d60a671fdc` and checkpoint
`1b919998341ba5b037ad45824f145a48a054a788`. Tooling/verifier changes left the
shipping1.19 Forge artifact SHA256
`6f441df4eb6238b0d02827db756123f2b83586510e55b0ec24b18904bafadd5a`
unchanged, as well as the other five recorded baseline shipping artifacts.

The fresh named GREEN passed plain/formula pagination and clear0/.5/1,
original option identity/value restoration, native raw-ID identity/replacement,
source/style/geometry/viewport/wrapping/rescale and font cleanup assertions.
The JVM reported one concrete ChatComponent source:
`union:/home/user/minetex/forge/build/1.19/native-chat-parity/game/forge-1.19-41.1.0.jar%23176!/`.
The decoded UnionPath root resolved to the exact owned derived file, whose
SHA256 was
`86a9602f05fe303d97a0ebf1bd41b0c01db1f70b62d975c1ddfb3a44304493a6`.
The full verifier independently bound its fresh class-load record to that file
and hash again. The UnionPath.toUri contract was inspected from the exact
cached SecureJarHandler2.1.4; no absent/concealed source was inferred.

After the standalone GREEN, seven fresh pipeline clients passed and matched
their frozen capture hashes:

| Target | Fresh modes | PNG SHA256 |
| --- | --- | --- |
| 1.19 | Fabric, named Forge, official installed SRG | `9abf3efc0d592f0787603dc3e0c43666f79af638d5b7f82601bc5d268f01eeff` |
| 1.19.1 | Fabric, named Forge, official installed SRG | `3b69bdfea52ecbe9d1dfba437797959177cd75c76a664d07f4bf0404113add83` |
| 1.19.3 | Fabric | `fd945794f46cfe1e4afb53b4fd8dd2813cd11ab7a6346c05c8b9254d2469f5a9` |

Both full three-mode verifiers completed their artifact/metadata/runtime-hash
checks. The93-file evidence bundle `forge119-parity-proof-a85a7ec.tar.gz` has
SHA256 `88fdaabc69ee015f99222572283483a354662a3421a7815a9fc711e1ff4bd6a8`.
It contains own reports/logs/captures and exactly three own1.19 mod/fixture
JARs, audited after export. It contains no game, Forge installer/library,
derived game or helper-dependency binaries. Final independent review and CI
remain outside this private execution checkpoint.

## API research

The [published FG7.0.29 sources](https://maven.minecraftforge.net/net/minecraftforge/forgegradle/7.0.29/forgegradle-7.0.29-sources.jar)
and [Renamer1.0.14 sources](https://plugins.gradle.org/m2/net/minecraftforge/renamer-gradle/1.0.14/renamer-gradle-1.0.14-sources.jar)
provide the pinned APIs. Mavenizer0.5.14 is tied to source commit
`62fc4f19c52ccd045f6608b9c4dc9591a681646f` by its
[published changelog](https://maven.minecraftforge.net/net/minecraftforge/minecraft-mavenizer/0.5.14/minecraft-mavenizer-0.5.14-changelog.txt)
and [official publication](https://github.com/MinecraftForge/MinecraftMavenizer/actions/runs/27775488767).
Its [mapping parser](https://github.com/MinecraftForge/MinecraftMavenizer/blob/62fc4f19c52ccd045f6608b9c4dc9591a681646f/src/main/java/net/minecraftforge/mcmaven/impl/mappings/Mappings.java)
has no usable raw vanilla GAV channel. Official/default vanilla generation
decompiles/recompiles; merely selecting a classifier does not avoid it.
The public [minecraft-files CLI](https://github.com/MinecraftForge/MinecraftMavenizer/blob/62fc4f19c52ccd045f6608b9c4dc9591a681646f/src/main/java/net/minecraftforge/mcmaven/cli/MinecraftFilesTask.java)
can export native files, but eagerly prepares server/libraries and does not
parse `--offline`/`--cache-only`. The prepared installation is the narrower
read-only provider. Adding another FG MinecraftDependency also changes existing
run task names through dependency-count logic, so this repair avoids it.

## Final safety correction after the runtime checkpoint

Independent review of `ed873365919f50c8c5e5b99f2e8c85f995af7575` reproduced
prepared-input deletion when the installation was nested in the recursively
cleared donor class directory. The root correction adds canonical/ancestor and
filesystem-identity checks before validate/extract/derive cleanup, and a Gradle
installation/output namespace guard before the earliest contract report or
stale-report cleanup. It rejects input aliases inside the generated tree too.

The real helper CLI now preserves every input across twelve additional extract/
validate overlap cases. Six cases execute the actual production Gradle guard
closure, including nested roots, symlinks and a hardlinked report; disjoint
roots pass. Existing stale-output cleanup, 96 vectors, preservation, four
derive alias cases and the published getter/syntax checks pass unchanged.
These are fresh local JDK17/cache-only checks. The seven game runs above were
not repeated after this fail-closed safety guard; production/fixture Java and
method-graft behavior are unchanged. Independent final review and CI must cover
the descendant that contains this correction.

A follow-up review reproduced a symlink-plus-`..` bypass in the initial guard.
The helper now resolves the existing original path before interpreting parent
segments; an unresolved tail containing `..` fails before cleanup. CLI and
Gradle guard cases explicitly retain both prepared inputs across this path.
