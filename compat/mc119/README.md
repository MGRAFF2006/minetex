# Minecraft 1.19 production adapter candidate

Private preparation. This exact target predates ChatComponent.getLineHeight and GUI signature/tag attachment. The display conversion targets the native private `(Component,int,int,boolean)` insertion; it does not change stored components or native message IDs.

The spacing adapter limits alternate option reads to chat rendering and style hit testing, with a separate page-height correction. It never writes the saved option. Exact vanilla/Forge call-site counts, geometry and clear/reset behavior remain pre-client gates. The classic font already implements both generations of glyph-info getter; no shared renderer rewrite is needed.
