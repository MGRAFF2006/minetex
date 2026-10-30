# Minecraft 1.19.4 provisional production fixture

Private exact-target metadata overlay for Minecraft 1.19.4 / Forge 45.4.5 on Java 17. The official latest installer SHA-1 is 39220c86d601f0f783546628a6c3db73cb74a7fe; recommended 45.4.0 is a separate release.

Apply after the existing production fixture configuration and the mc1194-smoke Java overlay. Only exact mods.toml and expected-target JSON differ here. The shared probe must independently identify production/SRG mode and hash the actual loaded MineTeX mod file. Builds, client startup/rendering, packaging and genuine installed production proof remain pending.
