# Minecraft 1.20.1 production readiness config

Source-only readiness overlay. Apply after mc1204-production-smoke while including mc1201-smoke Java sources earlier in the production source overlay list. This config adds the per-instance StartupMixin and preserves minetex-production-smoke.refmap.json, Java17, Mixin0.8.5 and the existing three production smoke mixins.

See ../mc1201-smoke/README.md for exact overlay orders, primary lifecycle evidence and verification gaps. The private target supplies exact Forge 47.4.28 mods.toml and embedded minetex-production-target.json. Compilation, AP/refmap and actual client proof remain pending; this directory currently makes no target-support claim.
