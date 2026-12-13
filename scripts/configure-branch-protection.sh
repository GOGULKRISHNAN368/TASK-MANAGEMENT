#!/usr/bin/env bash
set -euo pipefail

REPO="${1:-}"
BRANCH="${2:-main}"

if [ -z "$REPO" ]; then
  echo "Usage: $0 <owner/repo> [branch]"
  exit 1
fi

echo "Applying branch protection to ${REPO} (${BRANCH})..."
gh api \
  --method PUT \
  -H "Accept: application/vnd.github+json" \
  "/repos/${REPO}/branches/${BRANCH}/protection" \
  --input .github/branch-protection.json

echo "Branch protection configured for ${REPO}:${BRANCH}."
