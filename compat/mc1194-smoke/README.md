# Minecraft 1.19.4 smoke boundary

Private preparation; exact compilation and client proof are pending. The overlay replaces only the PoseStack screen, actual draw observer and initial-reload readiness mixin. The shared harness, native vertex collector, per-instance SmokeStartup interface and independent overlay/error/natural-title guards remain unchanged.

The initial LoadingOverlay consumer is wrapped only at its constructor call inside Minecraft.<init>. The original consumer runs exactly once first with the same argument; exceptions propagate. Only normal completion with Optional.empty marks that Minecraft instance ready. Later resource-reload construction sites are outside the injection selector. Actual bytecode call-site/count, AP/refmap, callback probe and chat draw routing must pass before clients.
