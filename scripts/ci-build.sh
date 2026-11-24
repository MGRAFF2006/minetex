#!/usr/bin/env bash
set -euo pipefail

log=$(mktemp)
trap 'rm -f "$log"' EXIT

# True when Gradle failed while downloading the Minecraft toolchain inputs,
# not while compiling or testing this project.
transient_download_failure() {
  # Forge's preparation process can need the network in any of its tasks
  # (download, listLibraries, extractServer, merge, ...), so require the
  # observed network cause instead of a specific task name.
  # shellcheck disable=SC2016 # literal $ and backtick from the Java message
  if grep -Fq 'net.minecraftforge.mcmaven.impl.util.Task$DependencyException: Failed to execute task `' "$log" &&
    grep -Eq 'Caused by: (java\.net\.http\.HttpTimeoutException: request timed out|java\.(io\.IOException|net\.SocketException): (Connection reset|Received RST_STREAM: Protocol error))' "$log"; then
    return 0
  fi
  # Fabric Loom reports this only after its own download retries ran out.
  grep -Fq 'net.fabricmc.loom.util.download.DownloadException: Failed to download ' "$log"
}

for attempt in 1 2 3; do
  set +e
  ./gradlew "$@" 2>&1 | tee "$log"
  statuses=("${PIPESTATUS[@]}")
  set -e
  status=${statuses[0]}
  if [ "${statuses[1]}" -ne 0 ]; then exit "${statuses[1]}"; fi
  if [ "$status" -eq 0 ]; then exit 0; fi

  # Build, compilation and test failures retain their original exit status.
  if [ "$attempt" -eq 3 ] || ! transient_download_failure; then
    exit "$status"
  fi
  echo "Transient Minecraft toolchain download failure; retrying build ($attempt/2) in 5 seconds."
  sleep 5
done
