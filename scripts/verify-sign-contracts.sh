#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
output=build/sign-contracts
mkdir -p "$output"
java_bin="${JAVA_HOME:+$JAVA_HOME/bin/}java"
javac_bin="${JAVA_HOME:+$JAVA_HOME/bin/}javac"
"$javac_bin" -J-Xmx128m --release 17 -d "$output" \
    inline/mc263/src/main/java/dev/minetex/client/SignFrameState.java \
    inline/mc263/src/main/java/dev/minetex/client/SignRowLayout.java \
    sign-smoke/src/test/java/dev/minetex/signsmoke/SignFrameStateProbe.java \
    sign-smoke/src/test/java/dev/minetex/signsmoke/SignRowLayoutProbe.java
"$java_bin" -Xmx128m -cp "$output" dev.minetex.signsmoke.SignFrameStateProbe
"$java_bin" -Xmx128m -cp "$output" dev.minetex.signsmoke.SignRowLayoutProbe
