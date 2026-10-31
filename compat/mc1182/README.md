# Minecraft 1.18.2 chat adapter

Exact Forge 40.3.12/Fabric builds, both named clients and an official installed
Forge production/SRG client passed at runtime source
`35ae9f0d087f974778bdb34eb68826f432023a6f`. Required fresh 1.19 all three modes and
1.19.3 Fabric matched their frozen image hashes. Independent final review, CI and merge remain separate gates.
[Verification record](../evidence/1.18.2-verification.json) contains exact hashes
and the owned evidence bundle; [primary audit](../audits/1.18.2/README.md)
records the earlier source-only decision input.

Late overlays replace Component.literal with TextComponent and supply CPU-only
GlyphInfo advance. Registry, text semantics, FontSet selection, geometry/Bounds,
collector and core stay shared. Three native render spacing reads and one style
hit-test read are redirected only in those two methods; saved player Options
and native getHeight remain untouched. The five vanilla and five prepared-named Forge audits are distinct from the
genuine installed SRG input. A separate read-only comparison now proves the
installed and named height getter's complete resolved-member/control-flow parity.
Pagination preserves native pixel budget and adequate saved spacing 1; actual
plain/formula/clear at 0/.5/1 cases, source/styles, focused hit testing, viewport,
wrapping/rescale and cleanup all passed.

This target intentionally corrects the same native nonzero-ID refresh deletion
bug as 1.19, positively verified in vanilla and prepared-named Forge bytecode: native insertion
removes an ID before refresh skips raw reinsertion. The single removal redirect
skips only refresh deletion. Fresh insertion still calls the original private
removal once with original receiver/ID and unchanged exception behavior. Actual
plain/math fresh replacement and SAME raw record/component/ID/time through
rescale passed. No production code depends on fixture accessors.

The old GUI record stores real component/ID/time, with no stored signature/tag
attachment. This fixture proves no GUI-attached signature preservation and makes
no statement about unrelated transport APIs. No fake attachment or equality is used.

The only additional root fix is a coordinated exact 1.18.2 Forge client-run export
for BootstrapLauncher 1.0.0's public main in its unexported boot-layer package.
Actual cached Slime 0.2.1 ordinary lookup reproduced RED then narrow-export GREEN
while private IMPL_LOOKUP remained inaccessible. Final smoke/normal captures keep
all 13 vendor JVM arguments in order, add exactly one export; warm 1.19 adds none.
Production and Fabric launchers/dependencies/game classes are unchanged. This is
separate from the exact 1.19 named-game repair, which is not applied to1.18.2.

The accepted [capture](../evidence/1.18.2-chat.png),
[loaded-artifact report](../evidence/1.18.2-runtime.json) and
[launcher contract](../evidence/1.18.2-launcher.json) are retained with this layer.

[Height comparison stages and exact member mappings](../evidence/1.18.2-height-parity.json)
clarify the original shape-only comparison; the original reports remain unchanged.
No runtime code or artifact changed for this follow-up.
