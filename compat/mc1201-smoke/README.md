# Minecraft 1.20.1 readiness fixture slice

Verified on 2026-10-30 for exact Minecraft 1.20.1: both named clients and a genuine installed Forge 47.4.28 production/SRG client passed natural title startup and the unchanged geometry, source, wrapping/rescale and cache checks. All three captures are byte-identical. See the [capture](../evidence/1.20.1-chat.png), [loaded-artifact report](../evidence/1.20.1-runtime.json) and [executed production recipe](../mc1201-production-smoke/README.md).

The shared SmokeStartup public helper delegates to Minecraft.isGameLoadFinished() on existing targets. Both shared SmokeHarness and the genuine-production ProductionProbe call it. Minecraft 1.20.1 replaces only the helper with an interface implemented per Minecraft instance by StartupMixin: false initially, true only at normal onGameLoadFinished()V RETURN. No static readiness state, fallback predicate, reflection or new direct missing-getter call is used on 1.20.1.

All existing readiness/overlay/error-screen/natural-TitleScreen guard ordering remains. Production registration, version, naming, physical-JAR and artifact-hash checks are unchanged. SmokeStartup must remain public because ProductionProbe lives in a different package.

Named fixture overlay order:

```json
["compat/pre12111-smoke", "compat/mc1215-smoke", "compat/mc1214-smoke", "compat/mc1206-smoke", "compat/mc1204-smoke", "compat/mc1201-smoke"]
```

Genuine production fixture overlay order:

```json
["compat/pre12111-smoke", "compat/mc1215-smoke", "compat/mc1214-smoke", "compat/mc1206-smoke", "compat/mc1204-smoke", "compat/mc1201-smoke", "compat/mc1204-production-smoke", "compat/mc1201-production-smoke"]
```

The final production overlay adds StartupMixin to the production-only config and keeps its dedicated refmap name. The existing backend excludes the named fixture config from the production JAR. The production resource overlay supplies exact-target mods.toml and the embedded expected-target JSON; the catalog selects the full list above.

Retained primary evidence: exact official Mojang 1.20.1 mappings map Minecraft to enn and onGameLoadFinished()V to aZ (lines679-682), with no readiness getter or backing field. Official MCPConfig maps enn.aZ()V to m_286052_. Forge's 1.20.1 lifecycle patch calls this after finishReload and before completeModLoading; errors return without replacing the error screen, otherwise the normal initial screen opens. A completed callback therefore cannot replace the independent overlay/error/TitleScreen guards.

- [Official Mojang mappings](https://piston-data.mojang.com/v1/objects/6c48521eed01fe2e8ecdadbd5ae348415f3c47da/client.txt)
- [Official MCPConfig mapping](https://github.com/MinecraftForge/MCPConfig/blob/master/versions/release/1.20.1/joined.tsrg)
- [Official Forge lifecycle patch](https://github.com/MinecraftForge/MinecraftForge/blob/1.20.1/patches/minecraft/net/minecraft/client/Minecraft.java.patch)

The actual Java 17 fixture build generated `onGameLoadFinished()V` to `Lnet/minecraft/client/Minecraft;m_286052_()V` in its SRG refmap. The registered callback then passed both named clients and genuine production. A fresh complete 1.20.2 regression passed with the shared default helper, including both named clients and its rebuilt production fixture. That newer fixture retains the native getter and excludes StartupMixin. Overlay/error/TitleScreen checks were retained; deliberately broken-loader startup was not separately injected for this slice.
