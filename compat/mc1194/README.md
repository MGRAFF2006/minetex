# Minecraft 1.19.4 chat overlay

Verified for exact Minecraft 1.19.4 on Java 17, on Fabric and Forge 45.4.5. This late overlay replaces only FormulaTexture and ChatComponentMixin. It uses the three-RenderType BakedGlyph constructor and the PoseStack chat render signature. The shared registry, formula text conversion, CPU metrics, pixel conversion, texture lifecycle and parser restrictions are unchanged.

The existing vertical bearings passed actual native vertex centering and row-overlap checks. Both named clients and a genuine installed Forge production/SRG client passed the complete chat fixture. See the [production recipe](../mc1194-production-smoke/README.md) and [capture](../evidence/1.19.4-chat.png). This establishes no other Minecraft target or text surface.
