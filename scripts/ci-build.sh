#!/usr/bin/env bash
set -euo pipefail

log=$(mktemp)
trap 'rm -f "$log"' EXIT

# Forge's preparation process can need the network in any of its tasks
# (download, listLibraries, extractServer, merge, ...), so require a network
# cause inside the same exception chain as the task failure (a failed JDK
# download, e.g. a corrupted archive, counts). A chain is the
# exception line followed by indented frames/message lines and "Caused by:".
forge_network_failure() {
  awk '
    index($0, "net.minecraftforge.mcmaven.impl.util.Task$DependencyException: Failed to execute task `") { chain = 1; next }
    chain && /^Caused by: / {
      if ($0 ~ /^Caused by: (java\.net\.http\.HttpTimeoutException: request timed out|java\.(io\.IOException|net\.SocketException): (Connection reset|Received RST_STREAM: Protocol error)|net\.minecraftforge\.java_provisioner\.api\.JavaProvisionerException: Failed to provision Disco download: )/) found = 1
      next
    }
    chain && /^[[:space:]]/ { next }
    { chain = 0 }
    END { exit !found }
  ' "$log"
}

# Fabric Loom reports "after N attempts" only once its own retries ran out.
# It never retries HTTP 404; certificate failures and other 4xx statuses are
# not transient either.
loom_download_failure() {
  grep -E 'net\.fabricmc\.loom\.util\.download\.DownloadException: Failed to download [^ ]+ after [0-9]+ attempts: ' "$log" |
    grep -Ev 'Check the trust certificates|unsuccessful status ?\(4[0-9]{2}\)' >/dev/null
}

# True when Gradle failed while downloading the Minecraft toolchain inputs,
# not while compiling or testing this project.
transient_download_failure() {
  forge_network_failure || loom_download_failure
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
