# Private Minecraft 1.18.2 adapter preparation

This target is unverified and unpublished. The exact source audit is in ../audits/1.18.2.
The late adapters use TextComponent and CPU-only GlyphInfo metrics. Spacing field reads
are restricted to the two native draw/style methods and never write player Options.
Pagination and any nonzero-ID refresh correction remain gated on positive dual-native
bytecode/control-flow evidence before implementation and before any client launch.
No GUI signature/tag attachment preservation is claimed for the old native ID record.
