#!/usr/bin/env bash
set -euo pipefail

IMAGE_URI="${1:-${IMAGE_URI:-}}"
AWS_REGION="${AWS_REGION:-ap-south-1}"
EC2_INSTANCE_ID="${EC2_INSTANCE_ID:-i-071e12299009d44d2}"
ECR_REGISTRY="${ECR_REGISTRY:-886594960575.dkr.ecr.ap-south-1.amazonaws.com}"
CONTAINER_NAME="${CONTAINER_NAME:-task-management-api}"
EXPECTED_COMMIT="${EXPECTED_COMMIT:-}"
ENV_FILE="${ENV_FILE:-/etc/task-management/prod.env}"
LOG_DRIVER="${LOG_DRIVER:-json-file}"
CONTAINER_MEMORY="${CONTAINER_MEMORY:-640m}"

if [ -z "$IMAGE_URI" ]; then
  echo "Usage: $0 <ecr-image-uri-or-digest>" >&2
  exit 1
fi

if [ -n "${GITHUB_OUTPUT:-}" ]; then
  echo "ssm_dispatched=false" >> "$GITHUB_OUTPUT"
fi

SHORT_REF="${IMAGE_URI##*@}"
SHORT_REF="${SHORT_REF##*:}"
SHORT_REF="${SHORT_REF:0:19}"
SSM_COMMENT="Deploy ${CONTAINER_NAME} (${SHORT_REF})"
SSM_COMMENT="${SSM_COMMENT:0:100}"

REMOTE_SCRIPT=$(cat <<EOF
set -euo pipefail
mkdir -p /var/lib/task-management
exec 9>/var/lib/task-management/deploy.lock
if ! flock -n 9; then
  echo "Another deployment or rollback is already in progress on this host." >&2
  exit 1
fi

if [ ! -f "$ENV_FILE" ]; then
  echo "Missing runtime env file: $ENV_FILE" >&2
  exit 1
fi

ENV_OWNER=\$(stat -c '%u' "$ENV_FILE")
ENV_PERMS=\$(stat -c '%a' "$ENV_FILE")
if [ "\$ENV_OWNER" != "0" ] || [ "\$ENV_PERMS" != "600" ]; then
  echo "Unsafe ownership or permissions on $ENV_FILE (expected uid=0 mode=600, got uid=\$ENV_OWNER mode=\$ENV_PERMS)." >&2
  exit 1
fi

aws ecr get-login-password --region "$AWS_REGION" | docker login --username AWS --password-stdin "$ECR_REGISTRY"
docker pull "$IMAGE_URI"

PRIOR_IMAGE=""
if [ -f /var/lib/task-management/current-image ]; then
  PRIOR_IMAGE=\$(cat /var/lib/task-management/current-image)
else
  PRIOR_IMAGE=\$(docker inspect --format='{{.Config.Image}}' "$CONTAINER_NAME" 2>/dev/null || true)
fi

if [ -n "\$PRIOR_IMAGE" ] && [ "\$PRIOR_IMAGE" != "$IMAGE_URI" ]; then
  printf '%s\n' "\$PRIOR_IMAGE" > /var/lib/task-management/previous-image
fi
if [ -f /var/lib/task-management/current-digest ]; then
  CURRENT_DIGEST=\$(cat /var/lib/task-management/current-digest)
  if [ -n "\$CURRENT_DIGEST" ] && [ "\$CURRENT_DIGEST" != "$IMAGE_URI" ]; then
    printf '%s\n' "\$CURRENT_DIGEST" > /var/lib/task-management/previous-digest
  fi
fi

docker rm -f "$CONTAINER_NAME" >/dev/null 2>&1 || true

LOG_OPTS="--log-driver=json-file --log-opt max-size=10m --log-opt max-file=3"
if [ "$LOG_DRIVER" = "awslogs" ]; then
  LOG_OPTS="--log-driver=awslogs --log-opt awslogs-region=$AWS_REGION --log-opt awslogs-group=/task-management/prod/app --log-opt awslogs-create-group=true"
elif [ "$LOG_DRIVER" != "json-file" ]; then
  echo "Unsupported LOG_DRIVER: $LOG_DRIVER (expected json-file or awslogs)" >&2
  exit 1
fi

# shellcheck disable=SC2086
docker run -d \
  --name "$CONTAINER_NAME" \
  --restart unless-stopped \
  --memory="$CONTAINER_MEMORY" \
  --memory-swap="$CONTAINER_MEMORY" \
  -p 127.0.0.1:8080:8080 \
  --env-file "$ENV_FILE" \
  -e SPRING_PROFILES_ACTIVE=prod \
  \$LOG_OPTS \
  "$IMAGE_URI" >/dev/null

for attempt in \$(seq 1 36); do
  if health=\$(curl -fsS http://127.0.0.1:8080/actuator/health 2>/dev/null) && grep -q '"status":"UP"' <<< "\$health"; then
    echo "EC2 container healthy on attempt \${attempt}: \$health"
    break
  fi
  if [ "\$attempt" -eq 36 ]; then
    docker logs --tail 50 "$CONTAINER_NAME" || true
    echo "EC2 health check timed out after 180s." >&2
    exit 1
  fi
  sleep 5
done

info=\$(curl -fsS http://127.0.0.1:8080/actuator/info)
grep -q '"task-management-api"' <<< "\$info"
if [ -n "$EXPECTED_COMMIT" ]; then
  grep -q "\"commit\":\"$EXPECTED_COMMIT\"" <<< "\$info"
fi

unauth_code=\$(curl -sS -o /dev/null -w "%{http_code}" http://127.0.0.1:8080/api/users)
if [ "\$unauth_code" != "401" ]; then
  echo "Expected 401 from /api/users without auth, got \$unauth_code" >&2
  exit 1
fi

csrf_body=\$(curl -fsS http://127.0.0.1:8080/api/auth/csrf)
grep -q '"token"' <<< "\$csrf_body"

RESOLVED_DIGEST=\$(docker inspect --format='{{index .RepoDigests 0}}' "$IMAGE_URI" 2>/dev/null || echo "$IMAGE_URI")
printf '%s\n' "$IMAGE_URI" > /var/lib/task-management/current-image
printf '%s\n' "\$RESOLVED_DIGEST" > /var/lib/task-management/current-digest
echo "Verified immutable image digest: \$RESOLVED_DIGEST"
echo "AWS EC2 deployment and loopback smoke verification succeeded."
EOF
)

PARAMS_JSON=$(node -e '
  const script = process.argv[1];
  process.stdout.write(JSON.stringify({ commands: [script] }));
' "$REMOTE_SCRIPT")

echo "Sending SSM deployment command to ${EC2_INSTANCE_ID} (${AWS_REGION})..."
echo "Deploying immutable ECR image: ${IMAGE_URI}"
COMMAND_ID=$(aws ssm send-command \
  --region "$AWS_REGION" \
  --instance-ids "$EC2_INSTANCE_ID" \
  --document-name "AWS-RunShellScript" \
  --comment "$SSM_COMMENT" \
  --parameters "$PARAMS_JSON" \
  --query "Command.CommandId" \
  --output text)

if [ -n "${GITHUB_OUTPUT:-}" ]; then
  echo "ssm_dispatched=true" >> "$GITHUB_OUTPUT"
fi

echo "SSM CommandId: ${COMMAND_ID}"
for _ in $(seq 1 72); do
  STATUS=$(aws ssm get-command-invocation \
    --region "$AWS_REGION" \
    --command-id "$COMMAND_ID" \
    --instance-id "$EC2_INSTANCE_ID" \
    --query "Status" \
    --output text 2>/dev/null || echo "Pending")
  case "$STATUS" in
    Success)
      RESPONSE_CODE=$(aws ssm get-command-invocation \
        --region "$AWS_REGION" \
        --command-id "$COMMAND_ID" \
        --instance-id "$EC2_INSTANCE_ID" \
        --query "ResponseCode" \
        --output text)
      aws ssm get-command-invocation \
        --region "$AWS_REGION" \
        --command-id "$COMMAND_ID" \
        --instance-id "$EC2_INSTANCE_ID" \
        --query "StandardOutputContent" \
        --output text
      if [ "$RESPONSE_CODE" != "0" ]; then
        echo "SSM command returned non-zero response code: ${RESPONSE_CODE}" >&2
        exit 1
      fi
      exit 0
      ;;
    Cancelled|Failed|TimedOut|Undeliverable|Terminated)
      echo "SSM command failed with status: ${STATUS}" >&2
      aws ssm get-command-invocation \
        --region "$AWS_REGION" \
        --command-id "$COMMAND_ID" \
        --instance-id "$EC2_INSTANCE_ID" \
        --query "[ResponseCode,StandardOutputContent,StandardErrorContent]" \
        --output text >&2 || true
      exit 1
      ;;
  esac
  sleep 5
done

echo "Timed out waiting for SSM command ${COMMAND_ID}." >&2
exit 1
