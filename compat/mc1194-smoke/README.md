# Minecraft 1.19.4 smoke boundary

Private preparation; exact compilation and client proof are pending. The overlay replaces only the PoseStack screen, actual Font.drawShadow call observer and initial-reload readiness mixin. The shared harness, native vertex collector, per-instance SmokeStartup interface and independent overlay/error/natural-title guards remain unchanged.

The initial LoadingOverlay consumer is wrapped only at its constructor call inside Minecraft.<init>. The original consumer runs exactly once first with the same argument; exceptions propagate. Only normal completion with Optional.empty marks that Minecraft instance ready. Later resource-reload construction sites are outside the injection selector. Actual bytecode call-site/count, AP/refmap, callback probe and chat draw routing must pass before clients.

The offline probe compiles and executes the actual StartupMixin against tiny annotation/game stubs, checking success, error, thrown callbacks, argument/exception identity, original-first/exactly-once delivery and two-instance isolation. It does not establish weaving or game startup. Reproduce with `python3 compat/mc1194-smoke/tests/test-startup.py --repo . --java-home "$JAVA17_HOME"`.

Vanilla bytecode confirms one exact LoadingOverlay construction inside Minecraft.<init> and a distinct call in reloadResourcePacks(boolean). ChatComponent.render calls Font.drawShadow directly once for FormattedCharSequence rows, with x=0 and integer y converted to float; GuiComponent is bypassed. The observer records that exact call and delegates once, while the shared collector obtains actual native vertices through drawInBatch. Forge-patched bytecode, AP/refmap and clients remain required.
