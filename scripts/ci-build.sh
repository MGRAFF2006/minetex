#!/usr/bin/env bash
set -euo pipefail

log=$(mktemp)
trap 'rm -f "$log"' EXIT

for attempt in 1 2 3; do
  set +e
  ./gradlew "$@" 2>&1 | tee "$log"
  statuses=("${PIPESTATUS[@]}")
  set -e
  status=${statuses[0]}
  if [ "${statuses[1]}" -ne 0 ]; then exit "${statuses[1]}"; fi
  if [ "$status" -eq 0 ]; then exit 0; fi

  # Retry only the Forge preparation download failures seen in CI. Build,
  # compilation and test failures retain their original exit status.
  if [ "$attempt" -eq 3 ] ||
    ! grep -Eq 'net\.minecraftforge\.mcmaven\.impl\.util\.Task\$DependencyException: Failed to execute task `(download\[|listLibraries`|extractServer`)' "$log" ||
    ! grep -Eq 'Caused by: (java\.net\.http\.HttpTimeoutException: request timed out|java\.(io\.IOException|net\.SocketException): (Connection reset|Received RST_STREAM: Protocol error))' "$log"; then
    exit "$status"
  fi
  echo "Transient Forge download failure; retrying build ($attempt/2) in 5 seconds."
  sleep 5
done
