# Minecraft 1.20.3 production fixture metadata

Source-only resource overlay for exact Minecraft 1.20.3 / Forge 49.0.2. No build or client proof has been performed for this target.

Apply this directory after `compat/mc1204-production-smoke` when selecting production-fixture resources. It replaces only META-INF/mods.toml and the strict embedded minetex-production-target.json expected-target resource. Java sources, Mixin config/refmap, artifact-hash checks and production launch contract remain inherited from the 1.20.4 fixture. Parent-owned build wiring must read the embedded target resource; the original hardcoded 1.20.4 probe cannot verify this target.

Forge loader major remains 49; Minecraft and Forge dependencies are exact. The official [Forge 1.20.3 download page](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.3.html) publishes latest Forge 49.0.2 and installer SHA-1 652287f19aed44ad920631c6a62a9a3ffe62fb87.

Required proof remains a real production SRG client launch, full inherited rendering/startup checks, and comparison of the actual loaded artifact hash with the built SRG JAR. Neither resource validation nor compilation establishes support.
