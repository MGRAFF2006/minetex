# Controlled viewport regression

The probe invokes the actual target SmokeViewport helper from the named fixture JAR against the real legacy Matrix4f implementation. Its 13 cases reject the old identity/untranslated caller, clipping on each edge, NaN/infinity and a zero homogeneous coordinate; they accept verified native placement, GUI rescale and exact viewport boundaries. The production and named clients then run this helper on actual glyph bounds and incoming chat poses.

After the production fixture build, with `NAMED_GAME_JAR` set to the exact named 1.19.2 game dependency and an isolated output directory:

```sh
FIXTURE=forge/build/1.19.2/proof-fixtures/minetex-production-smoke-forge-1.19.2-0.1.0-dev.jar
mkdir -p "$TEST_OUT"
"$JAVA25_HOME/bin/javac" --release 17 -cp "$FIXTURE:$NAMED_GAME_JAR" -d "$TEST_OUT" \
  compat/mc1192-smoke/tests/SmokeViewportProbe.java
"$JAVA25_HOME/bin/java" -cp "$TEST_OUT:$FIXTURE:$NAMED_GAME_JAR" \
  dev.minetex.smoke.SmokeViewportProbe
```

This targets the controlled smoke fixture's visible rows in GUI-scaled units. It does not assert that arbitrary vanilla chat content is never partially clipped.
