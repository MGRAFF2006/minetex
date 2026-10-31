# Minecraft 1.19 production adapter candidate

Private preparation. This exact target predates ChatComponent.getLineHeight and GUI signature/tag attachment. The display conversion targets the native private `(Component,int,int,boolean)` insertion; it does not change stored components or native message IDs.

The spacing adapter limits alternate option reads to chat rendering and style hit testing, with a separate page-height correction. It never writes the saved option. The native height getter remains untouched: pagination scales its original count by the saved-to-effective row-height ratio. Exact vanilla/Forge call-site counts, geometry and clear/reset behavior remain pre-client gates. The classic font already implements both generations of glyph-info getter; no shared renderer rewrite is needed.

This target intentionally corrects vanilla's nonzero-ID refresh behavior: rescale forwards each original ID with refresh=true, but vanilla first deletes that ID from raw history and then skips reinsertion. The exact single removal redirect skips that deletion only during refresh. Fresh insertion still calls the original private removal once, preserving normal same-ID replacement and exception propagation. Native wrapping, trimmed-line creation/order, timestamps and raw-insert guards remain intact. No shipping code depends on the smoke accessor.
