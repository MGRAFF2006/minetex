# Native bounds equivalence probe

SmokeBounds preserves the actual `ScreenRectangle.left/top/width/height/bottom` results used by the fixture. In all three verified geometry families, `bottom()` is exclusive (`y + height`); the separate direction-based getter subtracts one and is not the harness contract. The probe covers zero/unit extents and negative coordinates against the actual game class, rather than restating its arithmetic as expected constants.

With a JDK that can read the selected named game JARs (JDK 25 for the tested Java 17/21 games), an isolated output directory and the games' cached JOML dependency:

```sh
mkdir -p "$TEST_OUT"
"$JAVA25_HOME/bin/javac" --release 17 -d "$TEST_OUT" \
  compat/pre12111-smoke/src/main/java/dev/minetex/smoke/SmokeBounds.java \
  compat/pre12111-smoke/tests/SmokeBoundsNativeProbe.java
"$JAVA25_HOME/bin/java" -cp "$TEST_OUT:$JOML_JAR" \
  dev.minetex.smoke.SmokeBoundsNativeProbe "$NAMED_GAME_JAR"
```

Multiple named game JARs may be supplied. Direct comparisons passed 75 checks across exact 1.19.4, 1.21.5 and 1.21.10. This probe does not establish glyph rendering; the corresponding real-client regressions are recorded with the [1.19.3 fixture](../../mc1193-smoke/README.md).
