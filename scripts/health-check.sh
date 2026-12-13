#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${1:-${BASE_URL:-http://localhost:8080}}"
MAX_ATTEMPTS="${MAX_ATTEMPTS:-24}"
SLEEP_SECONDS="${SLEEP_SECONDS:-10}"
HEALTH_URL="${BASE_URL%/}/actuator/health"

echo "Checking health at $HEALTH_URL (max ${MAX_ATTEMPTS} attempts)..."
for attempt in $(seq 1 "$MAX_ATTEMPTS"); do
  HTTP_CODE=$(curl -sS -o /tmp/health-response.json -w "%{http_code}" "$HEALTH_URL" || echo "000")
  if [ "$HTTP_CODE" = "200" ] && grep -q '"status":"UP"' /tmp/health-response.json; then
    echo "Health check passed on attempt ${attempt}: $(cat /tmp/health-response.json)"
    exit 0
  fi
  echo "Attempt ${attempt}/${MAX_ATTEMPTS}: HTTP ${HTTP_CODE}, waiting ${SLEEP_SECONDS}s..."
  sleep "$SLEEP_SECONDS"
done

echo "Health check failed after ${MAX_ATTEMPTS} attempts."
exit 1
