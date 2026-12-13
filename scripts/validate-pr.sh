#!/usr/bin/env bash
set -euo pipefail

PR_TITLE="${PR_TITLE:-}"
PR_BODY="${PR_BODY:-}"
BASE_REF="${1:-origin/main}"
PATTERN='^(feat|fix|docs|style|refactor|perf|test|build|ci|chore|revert)(\([a-z0-9._-]+\))?!?: .{1,100}$'

if [ -n "$PR_TITLE" ] && [[ ! "$PR_TITLE" =~ $PATTERN ]]; then
  echo "INVALID PR title: $PR_TITLE"
  exit 1
fi

if [ -n "$PR_BODY" ] && [ "${#PR_BODY}" -lt 15 ]; then
  echo "PR description is too short (minimum 15 characters)."
  exit 1
fi

if git rev-parse --verify "$BASE_REF" >/dev/null 2>&1; then
  CHANGED_FILES=$(git diff --name-only "${BASE_REF}...HEAD")
  while IFS= read -r file; do
    [ -z "$file" ] && continue
    case "$file" in
      .env|*.pem|*.key|credentials/*)
        echo "Forbidden sensitive file in diff: $file"
        exit 1
        ;;
    esac
  done <<< "$CHANGED_FILES"
fi

echo "PR validation passed."
