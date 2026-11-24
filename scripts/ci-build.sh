#!/usr/bin/env bash
set -euo pipefail

log=$(mktemp)
trap 'rm -f "$log"' EXIT

# Forge's preparation process can need the network in any of its tasks
# (download, listLibraries, extractServer, merge, ...), so require a network
# cause inside the same exception chain as the task failure. JDK provisioning
# failures are excluded: Disco keeps a rejected archive cached, so a rerun
# cannot recover (CI provides JDK 8 instead, PR #37). A chain is the
# exception line followed by indented frames/message lines and "Caused by:".
forge_network_failure() {
  awk '
    index($0, "net.minecraftforge.mcmaven.impl.util.Task$DependencyException: Failed to execute task `") { chain = 1; next }
    chain && /^Caused by: / {
      if ($0 ~ /^Caused by: (java\.net\.http\.HttpTimeoutException: request timed out|java\.net\.http\.HttpConnectTimeoutException|java\.net\.ConnectException|java\.(io\.IOException|net\.SocketException): (Connection reset|Received RST_STREAM: Protocol error))/) found = 1
      next
    }
    chain && /^[[:space:]]/ { next }
    { chain = 0 }
    END { exit !found }
  ' "$log"
}

# Fabric Loom reports "after N attempts: <root cause>" once its own retries
# ran out (it never retries HTTP 404). The same wording also wraps local
# file-system and certificate errors, so allow only network root causes, HTTP
# 5xx, and the progress-state error observed in CI run 43202821833.
loom_download_failure() {
  local network='java\.net\.http\.Http(Connect)?TimeoutException|java\.net\.(ConnectException|SocketException|SocketTimeoutException|UnknownHostException)|java\.io\.IOException: (Connection reset|Received RST_STREAM)'
  local status='net\.fabricmc\.loom\.util\.download\.DownloadException: HTTP request.* unsuccessful status ?\(5[0-9]{2}\)'
  local progress='java\.lang\.IllegalStateException: This operation \(Download .*\) has not been started'
  grep -Eq "net\.fabricmc\.loom\.util\.download\.DownloadException: Failed to download [^ ]+ after [0-9]+ attempts: ($network|$status|$progress)" "$log"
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
