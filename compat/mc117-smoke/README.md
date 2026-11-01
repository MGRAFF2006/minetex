# Private Minecraft 1.17 source candidate

**Source prepared only; no project build, real Java16 execution, AP/weaving or
client verification is claimed.** This layer descends from frozen source audit
`0f16ef9a52641c35f4205bdaecdde8fc645081c7`; the audit files remain historical and
unchanged. A separate parent execution checkpoint is required before any cloud,
Gradle or game work. No push, PR, watch or next target follows this checkpoint.

Exact1.17 is Fabric-only: the [audit](../audits/1.17/README.md) records zero exact
Forge releases in official metadata. The private catalog selects Java16, remap,
`forge:null` and `loaders:['fabric']`; it omits Forge pins, installer/SRG fields and
production-smoke sources. No Forge module selector, Bootstrap export allowlist,
1.19 repair, root build, core or shared Java changes.

The8 production Java files and JAVA_16 resource are reused unchanged from1.17.1.
The named fixture remains19 Java plus2 resources; a late exact1.17 `SmokePlatform`
overlay changes only its capture expression and descriptive comment. Existing
event constructors, source/style/ID/Options/geometry assertions, native startup
wrapper, Harness, Bounds, collectors and shared Probe remain unchanged. Main
Fabric metadata is templated to exact1.17/Java>=16; the development fixture keeps
its existing Minecraft wildcard and Java>=16. That wildcard is not a support-range
claim. The local checker verifies a model expansion, not Gradle-processed output.

## Positive native dimension evidence

The one authorized official client retrieval was stored only under separate
`/tmp`. Its19,536,133 bytes match official SHA1
`1cf89c77ed5e72401b869f66410934804f3d6f52` and SHA256
`14122287d4e4256c2d65ec8c0ccfa3b56448495fa3ccabc87d0f0eeb4fa1c30f`.
Existing cached JDK17 javap inspected method bytes; no native class was initialized
or executed. [Owned provenance](native-screenshot.json) pins the JAR, class,
mapping, selected-method and recipe hashes. Full method-only text and the owned
report remain under `/tmp/minetex-117-prep`; no game class/JAR is committed.

Exact native `Screenshot.takeScreenshot(int,int,RenderTarget)` unconditionally
replaces both integer locals with public `target.width`/`height` at offsets0..9.
It allocates the NativeImage using those sizes, binds that target's color texture,
downloads, flips and returns the same image. It has no dimension branch, catch or
ON_OSX reference. Therefore the helper passes the authoritative physical texture
sizes directly: `Screenshot.takeScreenshot(target.width,target.height,target)`.
It calls capture once and the original consumer once with the returned image;
consumer ownership/closure and uncaught exception behavior are preserved.

The actual normal keyboard caller passes Window.getWidth/getHeight and the same
main target through grab/_grab. Those Window getters use framebuffer fields
populated by GLFW.glfwGetFramebufferSize, distinct from logical/window and GUI
sizes. The queued forwarding lambda is bound by the actual BootstrapMethods#0
entry, not inferred from its name. Minecraft resize passes GUI sizes only to the
Screen and physical framebuffer sizes plus ON_OSX to target resize; the base
RenderTarget forwards that flag to clear, not to a screenshot dimension branch.
Using actual target fields also preserves the capture's own authoritative extent.
No OSX machine, GL readback or visible capture has been tested here.

## Offline checks and local inventory

```sh
python3 compat/mc117-smoke/tests/test-screenshot-helper.py \
  --repo . --java-home /path/to/existing/jdk17 \
  --out /tmp/minetex-117-prep/helper-test.json
python3 compat/mc117-smoke/tests/check-source.py \
  --repo . --out /tmp/minetex-117-prep/local-input-inventory.json
```

The test compiles and executes the actual helper with recording external API
stubs, under cached Temurin17.0.20.1+1 with `--release16` (class major60). The
unmodified one-argument helper fails against the exact three-argument API shape.
Seven positive cases cover physical dimensions different from view/GUI extents,
image identity and consumer-only closure, capture and consumer RuntimeException/
Error identity with exactly-once counts, and original event construction/values.
These are helper-boundary tests, not actual JDK16, native ABI, graphics or weaving
proof. No actual game classes are on that test runtime classpath.

The source checker binds the whole Fabric-only catalog delta, exact helper clone,
unchanged production/named inputs, JAVA_16 configs and selected8/19 Java +1/2 resource
counts. Its full path/size/hash vector discovers the actual local input count,
including root/build/loader/core/verification files and owned tests/proof. The
output is local source preparation evidence, not an executed remote inventory.
No fixed110 count or copied1.17.1 runtime claim is used.

## Closed future Fabric-only execution recipe

Only after separate authorization, use the recorded Gradle runtime with an actual
Java16 compiler/client, validate the full selected mirror, then normal public
Fabric tasks:

```sh
./gradlew :fabric:build :fabric:smokeClasses -Psmoke \
  -Pminecraft_version=1.17 --max-workers=1 --no-daemon
# After all native/AP/resources/package/preclient gates:
bash scripts/verify-version.sh 1.17
```

Before the client: actual effective Loader/Mixin/Gson, metadata/derived pack7,
AP/refmaps/intermediary critical references, exact packaged core/math/fonts/notices
and no fixture leakage; native vanilla versus Loom-mapped origins and complete
resolved-member height/control flow; initial-versus-reload Consumer wiring,
original-first/once/noCatch/per-instance behavior; font/matrix/draw/GUI caller,
render/style/untouched-height reads, saved0/.5/1 page budgets and native fresh-ID
versus refresh flow. This checkpoint inspected screenshot-related native methods
only; it does not establish those other semantic gates or authorize hook changes.

Then exact Fabric client/full selected-loader verifier: natural Title/error
guards, actual raw list/Component/source/ID73/time/style/Options, replacement and
rescale, focused style, ordinary spacing, glyph geometry/viewport/wrapping/clear,
individual visible image inspection and real artifact hashes. No exact1.17 Forge,
installed SRG, module317, Slime or Bootstrap proof is applicable. Chat only; no
GUI-attached signature/tag, network transport or legacy book/sign/document claim.

No newer game regression is justified by this target-only helper. Any actual
shared repair needs a new scoped proposal and affected regression decision first.
Before eventual stop, require actual complete final remote inventory bytes, every
helper receipt and recipe/command, all original REDs, artifact/capture hashes and
host byte/hash readback. Never substitute this local vector for a missing remote
one. Preserve accepted assets/backings and keep large proof under separate `/tmp`.
