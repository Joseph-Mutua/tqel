#!/usr/bin/env bash
set -euo pipefail
BASE_URL="${BASE_URL:-http://localhost:8080}"
for attempt in {1..60}; do
  if curl --fail --silent "${BASE_URL}/actuator/health" | grep -q '"UP"'; then
    echo "Application ready: $BASE_URL"; exit 0
  fi
  sleep 3
done
echo "Timed out waiting for $BASE_URL" >&2
exit 1
