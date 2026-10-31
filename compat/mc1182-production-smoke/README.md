# Minecraft 1.18.2 installed Forge production proof

The official checksum-verified 1.18.2-40.3.12 installer created the isolated profile.
The genuine production launcher loaded the shipping MineTeX JAR and a separate
ordinary Forge fixture mod with its own exact mods.toml, MixinConfigs and SRG/AP
refmap. No early --mixin.config/classes directory substitutes production.

The actual ModFile was a physical JAR; FMLLoader reported production=true and
naming=srg, exact game/Forge metadata matched, and independently computed loaded
SHA256 was 8826ad35a470fb0233cea1af409c9623e1b8599d123cdf28fad8ca81c54e248a.
Natural TitleScreen and every unchanged rendering/source/style/native metadata,
page/option/viewport/cleanup assertion passed. The final full verifier bound that
genuine runtime report to the unchanged final artifact again. The client-only
Bootstrap export changes named development launching only, so production was not
rerun merely for that flag. No expected artifact hash is accepted as probe input.

This is a private verification checkpoint awaiting root acceptance and final
review/CI/publication; see ../evidence/1.18.2-verification.json. GUI-attached
signature/tag preservation is not proved because native GuiMessage stores only
component/ID/time. No claim about other transport APIs is made.
