# Isolated Minecraft client smoke fixture

These sources are development-only and excluded from both distributable jars,
including a Forge jar built with `-Psmoke`. Fabric uses a separate source set;
Forge includes the fixture in its transformed development mod module.

With JDK 25 selected for Gradle, run from the repository root (the selected
Minecraft target supplies its own compiler/runtime toolchain):

```sh
./gradlew :fabric:runClient -Psmoke -Pminecraft_version=26.2
./gradlew :forge:runClient -Psmoke -Pminecraft_version=26.2
```

For unattended verification, use a separate Xvfb display and software OpenGL:

```sh
LIBGL_ALWAYS_SOFTWARE=1 ALSOFT_DRIVERS=null \
  xvfb-run -a -s '-screen 0 1280x720x24 -nolisten tcp' \
  ./gradlew :fabric:runClient -Psmoke -Pminecraft_version=26.2 --console=plain
```

Use `:forge:runClient` for the Forge variant. Before automated launch, ensure
master audio is disabled with `soundCategory_master:0.0` in the loader's
`run/smoke-<minecraft>/options.txt`; the fixture also mutes audio and narration once loaded. Do not
launch automation in another person's desktop session. No world, server or
Minecraft account is needed; this uses the loaders' offline development profile.

The fixture drives real `GuiMessage.splitLines`, chat extraction and font texture
upload. It checks original components/signatures, invalid fallback, currency,
style metadata, wrapping, GUI scale changes, clearing and repopulating chat.
It also invokes the actual private draw extractor to measure row positions and
prepared glyph bounds: adjacent rows must not overlap, and clearing equations
must restore plain-chat spacing. This guards the reproduced defect where
pagination used taller rows while drawing still used vanilla's 9-pixel rows.

After 100 frames it saves `build/smoke/<minecraft>/fabric.png` or
`build/smoke/<minecraft>/forge.png` and a sibling `.passed` marker, then stops its own
client. Success requires both a fresh marker and `MINETEX_SMOKE PASS` in that
run's log. Inspect the PNG for readable equations and clipping; metadata checks
alone do not establish visual quality. Failures raise `MINETEX_SMOKE FAIL`.

The check covers actual vanilla client rendering with fixture messages, not
network chat verification, third-party chat/shader mods, or other text surfaces.

For the complete build, both isolated clients and packaged-metadata checks, run
`scripts/verify-version.sh 26.2`. It uses dedicated smoke run directories,
pre-mutes audio, requires fresh success markers and rejects known partial
Forge decompilation failures. Screenshots still require visual inspection.
