#!/usr/bin/env bash
set -euo pipefail

BASE_REF="${1:-HEAD~1}"
HEAD_REF="${2:-HEAD}"
PATTERN='^(feat|fix|docs|style|refactor|perf|test|build|ci|chore|revert)(\([a-z0-9._-]+\))?!?: .{1,100}$'

if ! git rev-parse --verify "$BASE_REF" >/dev/null 2>&1; then
  echo "Base ref '$BASE_REF' not found; checking HEAD commit only."
  COMMITS=$(git log -1 --pretty=format:%s "$HEAD_REF")
else
  COMMITS=$(git log --pretty=format:%s "${BASE_REF}..${HEAD_REF}")
fi

if [ -z "$COMMITS" ]; then
  echo "No commits found to validate."
  exit 0
fi

FAILED=0
while IFS= read -r subject; do
  if [[ "$subject" =~ ^Merge\  ]]; then
    continue
  fi
  if [[ ! "$subject" =~ $PATTERN ]]; then
    echo "INVALID commit message: $subject"
    FAILED=1
  else
    echo "OK: $subject"
  fi
done <<< "$COMMITS"

if [ "$FAILED" -ne 0 ]; then
  echo "Expected Conventional Commits format, e.g. 'feat(tasks): add due date filter'"
  exit 1
fi
