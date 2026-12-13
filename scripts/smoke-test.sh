#!/usr/bin/env bash
set -euo pipefail

BASE_URL="${1:-${BASE_URL:-http://localhost:8080}}"
BASE_URL="${BASE_URL%/}"
EXPECTED_COMMIT="${EXPECTED_COMMIT:-}"

echo "Running non-destructive smoke and version checks against $BASE_URL..."

health_body=$(curl -fsS "${BASE_URL}/actuator/health")
grep -q '"status":"UP"' <<< "$health_body"

info_body=$(curl -fsS "${BASE_URL}/actuator/info")
grep -q '"task-management-api"' <<< "$info_body"
if [ -n "$EXPECTED_COMMIT" ]; then
  grep -q "\"commit\":\"${EXPECTED_COMMIT}\"" <<< "$info_body"
  echo "Verified deployed commit: ${EXPECTED_COMMIT}"
fi

login_body=$(curl -fsS "${BASE_URL}/login.html")
grep -q "TaskFlow" <<< "$login_body"

unauth_code=$(curl -sS -o /dev/null -w "%{http_code}" "${BASE_URL}/api/users")
if [ "$unauth_code" != "401" ]; then
  echo "Expected 401 for unauthenticated /api/users, got $unauth_code"
  exit 1
fi

csrf_body=$(curl -fsS "${BASE_URL}/api/auth/csrf")
grep -q '"token"' <<< "$csrf_body"

echo "All smoke and version checks passed."
