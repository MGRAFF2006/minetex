# Minecraft 1.20 provisional production fixture

Private preparation only; exact builds and client proofs are still pending.

The candidate is Minecraft 1.20 / Forge 46.0.14 on Java 17. The [official downloads](https://files.minecraftforge.net/net/minecraftforge/forge/index_1.20.html) publish latest 46.0.14 and installer SHA-1 `3b16dc21ecf3bff67c64ebb20157b5384434d877`; no recommended release is listed.

The catalog reuses the existing production Java family and the named/production 1.20.1 readiness fixtures. This final overlay changes only exact dependency metadata and the embedded expected-target JSON. No new Java adapter or shared helper change is proposed.

Exact Forge 46 userdev metadata and loader sources confirm the MOD_CLASSES game-module discovery contract, so the two existing composite-binding predicates also select exact 1.20. Before any client, check effective environment inheritance, all core/math/font entries, and the actual compiled callback refmap. Compilation or source reuse alone does not establish compatibility.
