# Minecraft 1.20.2 provisional production fixture

Private source preparation only. No build or client proof has been performed for this target; it is not yet a verified compatibility claim.

The exact candidate is Minecraft 1.20.2 / Forge 48.1.0 on Java 17. The [official Forge download page](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.2.html) lists 48.1.0 as latest/recommended and publishes installer SHA-1 `e15577724cc665f8f7691333c3deb73f317103d8`.

The provisional catalog reuses the existing 1.20.4 production/chat Java sources and named fixture. This resource overlay follows `compat/mc1204-production-smoke`, supplying only exact game/Forge dependencies and the embedded expected-target JSON. The inherited probe must still independently identify the running versions, genuine production/SRG mode and actual loaded artifact hash.

Promotion requires an exact build with clean internal Forge preparation, both selected real development clients, exact packaged metadata, and a genuine installed SRG production client passing natural title startup and unchanged geometry/source/cache checks. Shared source and validated metadata alone do not establish support.
