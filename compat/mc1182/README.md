# Private Minecraft 1.18.2 adapter preparation

This target is unverified and unpublished. The exact source audit is in ../audits/1.18.2.
The late adapters use TextComponent and CPU-only GlyphInfo metrics. Spacing field reads
are restricted to the two native draw/style methods and never write player Options.
Both exact native variants positively verified focused/unfocused height division and
the same nonzero-ID refresh deletion bug as1.19. Pagination scales the native page
budget by saved/effective spacing. The intentional refresh-only correction skips
only the prior deletion during reflow; fresh insertion still calls native removal
once, preserving original exception behavior. Client proof remains pending.
No GUI signature/tag attachment preservation is claimed for the old native ID record.
