#!/usr/bin/env bash
set -euo pipefail

IMAGE_TAG="${1:-}"
MODE="${2:-}"
AWS_REGION="${AWS_REGION:-ap-south-1}"
ECR_REGISTRY="${ECR_REGISTRY:-886594960575.dkr.ecr.ap-south-1.amazonaws.com}"
ECR_REPOSITORY="${ECR_REPOSITORY:-task-management-api}"

if [ -z "$IMAGE_TAG" ]; then
  echo "Usage: $0 <image-tag> [--require-exists]" >&2
  exit 1
fi

ERR_FILE=$(mktemp)
trap 'rm -f "$ERR_FILE"' EXIT

set +e
DIGEST=$(aws ecr describe-images \
  --region "$AWS_REGION" \
  --repository-name "$ECR_REPOSITORY" \
  --image-ids "imageTag=${IMAGE_TAG}" \
  --query "imageDetails[0].imageDigest" \
  --output text 2>"$ERR_FILE")
RC=$?
set -e

emit_output() {
  local key="$1"
  local value="$2"
  if [ -n "${GITHUB_OUTPUT:-}" ]; then
    echo "${key}=${value}" >> "$GITHUB_OUTPUT"
  fi
}

if [ "$RC" -eq 0 ]; then
  if [ -z "$DIGEST" ] || [ "$DIGEST" = "None" ] || [[ ! "$DIGEST" =~ ^sha256:[0-9a-f]{64}$ ]]; then
    echo "::error::ECR returned unexpected digest for tag ${IMAGE_TAG}: '${DIGEST}'" >&2
    exit 1
  fi
  DIGEST_URI="${ECR_REGISTRY}/${ECR_REPOSITORY}@${DIGEST}"
  emit_output "exists" "true"
  emit_output "digest" "$DIGEST"
  emit_output "digest_uri" "$DIGEST_URI"
  emit_output "image_ref" "$DIGEST_URI"
  echo "Found existing immutable ECR image for tag ${IMAGE_TAG}: ${DIGEST_URI}"
  exit 0
fi

ERR_TEXT=$(cat "$ERR_FILE")
if [ "$MODE" != "--require-exists" ] && grep -q "ImageNotFoundException" <<< "$ERR_TEXT"; then
  TARGET_TAG_URI="${ECR_REGISTRY}/${ECR_REPOSITORY}:${IMAGE_TAG}"
  emit_output "exists" "false"
  emit_output "digest" ""
  emit_output "digest_uri" ""
  emit_output "image_ref" "$TARGET_TAG_URI"
  echo "Immutable tag ${IMAGE_TAG} not found in ECR; build, Trivy scan, and push required."
  exit 0
fi

echo "::error::Failed to query ECR image ${ECR_REPOSITORY}:${IMAGE_TAG} (exit=${RC}): ${ERR_TEXT}" >&2
exit 1
