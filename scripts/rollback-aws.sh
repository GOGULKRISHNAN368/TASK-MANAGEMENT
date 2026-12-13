#!/usr/bin/env bash
set -euo pipefail

ROLLBACK_IMAGE="${1:-${ROLLBACK_IMAGE:-}}"
AWS_REGION="${AWS_REGION:-ap-south-1}"
EC2_INSTANCE_ID="${EC2_INSTANCE_ID:-i-071e12299009d44d2}"
ECR_REGISTRY="${ECR_REGISTRY:-886594960575.dkr.ecr.ap-south-1.amazonaws.com}"
CONTAINER_NAME="${CONTAINER_NAME:-task-management-api}"
ENV_FILE="${ENV_FILE:-/etc/task-management/prod.env}"
LOG_DRIVER="${LOG_DRIVER:-json-file}"
CONTAINER_MEMORY="${CONTAINER_MEMORY:-640m}"

REMOTE_SCRIPT=$(cat <<EOF
set -euo pipefail
mkdir -p /var/lib/task-management
exec 9>/var/lib/task-management/deploy.lock
if ! flock -n 9; then
  echo "Another deployment or rollback is already in progress on this host." >&2
  exit 1
fi

TARGET_IMAGE="$ROLLBACK_IMAGE"
if [ -z "\$TARGET_IMAGE" ] && [ -f /var/lib/task-management/previous-digest ]; then
  TARGET_IMAGE=\$(cat /var/lib/task-management/previous-digest)
fi
if [ -z "\$TARGET_IMAGE" ] && [ -f /var/lib/task-management/previous-image ]; then
  TARGET_IMAGE=\$(cat /var/lib/task-management/previous-image)
fi
if [ -z "\$TARGET_IMAGE" ]; then
  docker rm -f "$CONTAINER_NAME" >/dev/null 2>&1 || true
  echo "No previous successful ECR image recorded (first-time deployment). Stopped failed container cleanly; database migrations were not altered."
  exit 0
fi

RUNNING_IMAGE=\$(docker inspect --format='{{.Config.Image}}' "$CONTAINER_NAME" 2>/dev/null || true)
RUNNING_DIGEST=\$(docker inspect --format='{{index .RepoDigests 0}}' "$CONTAINER_NAME" 2>/dev/null || true)
if [ "\$RUNNING_IMAGE" = "\$TARGET_IMAGE" ] || [ "\$RUNNING_DIGEST" = "\$TARGET_IMAGE" ]; then
  if health=\$(curl -fsS http://127.0.0.1:8080/actuator/health 2>/dev/null) && grep -q '"status":"UP"' <<< "\$health"; then
    echo "Existing healthy container already matches rollback target (\$TARGET_IMAGE); skipping restart."
    exit 0
  fi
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

echo "Rolling back container to previous immutable image (database schema untouched): \$TARGET_IMAGE"
aws ecr get-login-password --region "$AWS_REGION" | docker login --username AWS --password-stdin "$ECR_REGISTRY"
docker pull "\$TARGET_IMAGE"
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
  "\$TARGET_IMAGE" >/dev/null

for attempt in \$(seq 1 36); do
  if health=\$(curl -fsS http://127.0.0.1:8080/actuator/health 2>/dev/null) && grep -q '"status":"UP"' <<< "\$health"; then
    unauth_code=\$(curl -sS -o /dev/null -w "%{http_code}" http://127.0.0.1:8080/api/users)
    if [ "\$unauth_code" = "401" ]; then
      printf '%s\n' "\$TARGET_IMAGE" > /var/lib/task-management/current-image
      printf '%s\n' "\$TARGET_IMAGE" > /var/lib/task-management/current-digest
      echo "Rollback healthy on attempt \${attempt}: \$health"
      exit 0
    fi
  fi
  sleep 5
done

docker logs --tail 50 "$CONTAINER_NAME" || true
echo "Rollback health check failed after 180s." >&2
exit 1
EOF
)

PARAMS_JSON=$(node -e '
  const script = process.argv[1];
  process.stdout.write(JSON.stringify({ commands: [script] }));
' "$REMOTE_SCRIPT")

echo "Triggering automated rollback via SSM on ${EC2_INSTANCE_ID} (${AWS_REGION})..."
SSM_COMMENT="Rollback ${CONTAINER_NAME}"
SSM_COMMENT="${SSM_COMMENT:0:100}"
COMMAND_ID=$(aws ssm send-command \
  --region "$AWS_REGION" \
  --instance-ids "$EC2_INSTANCE_ID" \
  --document-name "AWS-RunShellScript" \
  --comment "$SSM_COMMENT" \
  --parameters "$PARAMS_JSON" \
  --query "Command.CommandId" \
  --output text)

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
        echo "SSM rollback command returned non-zero response code: ${RESPONSE_CODE}" >&2
        exit 1
      fi
      exit 0
      ;;
    Cancelled|Failed|TimedOut|Undeliverable|Terminated)
      echo "SSM rollback failed with status: ${STATUS}" >&2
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

echo "Timed out waiting for rollback SSM command ${COMMAND_ID}." >&2
exit 1
