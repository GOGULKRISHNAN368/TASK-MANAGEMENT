# AWS Deployment Guide (ECR + EC2 `t3.micro` + SSM Port Forwarding)

## Production AWS Infrastructure (`ap-south-1` / Mumbai)

| Component | Resource | Configuration |
|---|---|---|
| Container Registry | Amazon ECR | `886594960575.dkr.ecr.ap-south-1.amazonaws.com/task-management-api` (Private, Immutable tags, AES-256, Basic scan on push) |
| Application Host | Amazon EC2 | `task-management-server` (`i-071e12299009d44d2`), `t3.micro` (2 vCPU, 1 GiB RAM), Amazon Linux 2023, `linux/amd64`, Docker |
| IAM Instance Role | `task-management-ec2-role` | `AmazonSSMManagedInstanceCore`, `AmazonEC2ContainerRegistryReadOnly` |
| Network Security | Loopback Binding + SSM | Container bound strictly to `127.0.0.1:8080:8080`; no inbound port `8080`, SSH (`22`), or ALB |
| Database | Amazon RDS MySQL `8.4.11` | `task-management-db.ctwo8ye0yev8.ap-south-1.rds.amazonaws.com:3306` (Private VPC, `sslMode=VERIFY_IDENTITY`) |

## EC2 `t3.micro` Resource Tuning

Because a `t3.micro` instance provides **1 GiB RAM** shared with Amazon Linux 2023, Docker, and `amazon-ssm-agent`:

- Container memory is capped via `--memory=640m --memory-swap=640m`.
- `Dockerfile` JVM flags bound memory inside the cgroup: `-XX:InitialRAMPercentage=25 -XX:MaxRAMPercentage=60 -XX:MaxMetaspaceSize=160m -XX:+ExitOnOutOfMemoryError` (~384 MiB max heap + <=160 MiB metaspace).
- `application-prod.yml` sets `DB_POOL_MAX_SIZE=2`, `DB_POOL_MIN_IDLE=0`, and `server.tomcat.threads.max=32`.
- Container `HEALTHCHECK` waits `--start-period=60s`, and SSM deployment/rollback waits up to `180s` (`36 x 5s`) so Flyway + RDS TLS startup never triggers premature rollback.

## Secure BCrypt Hash Generation (`APP_ADMIN_PASSWORD_HASH`)

Production startup rejects missing admin credentials, insecure default usernames (`admin`, `root`, `admin@example.com`, etc.), plaintext values, or BCrypt hashes of common weak passwords. Generate a BCrypt hash offline using either Docker/htpasswd or Java/Spring Security (always wrap hashes in **single quotes** `'...'` in shell env files so `$2b$` is not expanded):

```bash
# Option 1: Using httpd-tools (htpasswd)
htpasswd -nbBC 12 "" "YourStrongUniquePassphrase!2026" | cut -d: -f2

# Option 2: Using a one-off Python container with bcrypt
docker run --rm python:3.12-alpine sh -c "pip install -q bcrypt && python -c \"import bcrypt; print(bcrypt.hashpw(b'YourStrongUniquePassphrase!2026', bcrypt.gensalt(12)).decode())\""
```

## One-Time EC2 Runtime Configuration (`/etc/task-management/prod.env`)

Connect via AWS Systems Manager Session Manager (`aws ssm start-session --target i-071e12299009d44d2 --region ap-south-1`) and create `/etc/task-management/prod.env` owned by `root:root` with mode `600`:

```bash
sudo mkdir -p /etc/task-management /var/lib/task-management
sudo tee /etc/task-management/prod.env >/dev/null <<'EOF'
SPRING_PROFILES_ACTIVE=prod
DB_URL=jdbc:mysql://task-management-db.ctwo8ye0yev8.ap-south-1.rds.amazonaws.com:3306/task_management?sslMode=VERIFY_IDENTITY&serverTimezone=UTC
DB_USERNAME=taskapp
DB_PASSWORD=<rds-taskapp-password>
DB_POOL_MAX_SIZE=2
DB_POOL_MIN_IDLE=0
SERVER_PORT=8080
APP_ADMIN_USERNAME=ops-lead@your-domain.com
APP_ADMIN_PASSWORD_HASH=$2b$12$<53-char-bcrypt-hash>
EOF
sudo chown root:root /etc/task-management/prod.env
sudo chmod 600 /etc/task-management/prod.env
```

`scripts/deploy-aws.sh` and `scripts/rollback-aws.sh` verify `uid=0` and `mode=600` before starting Docker and pass `--env-file /etc/task-management/prod.env` so credentials are never printed in SSM output, CLI args, or GitHub Actions logs.

## Manual EC2 Docker Deployment Command

```bash
aws ecr get-login-password --region ap-south-1 | docker login --username AWS --password-stdin 886594960575.dkr.ecr.ap-south-1.amazonaws.com
docker pull 886594960575.dkr.ecr.ap-south-1.amazonaws.com/task-management-api@sha256:<digest>
docker run -d \
  --name task-management-api \
  --restart unless-stopped \
  --memory=640m \
  --memory-swap=640m \
  -p 127.0.0.1:8080:8080 \
  --env-file /etc/task-management/prod.env \
  -e SPRING_PROFILES_ACTIVE=prod \
  --log-driver=json-file --log-opt max-size=10m --log-opt max-file=3 \
  886594960575.dkr.ecr.ap-south-1.amazonaws.com/task-management-api@sha256:<digest>
```

## Accessing the Application via SSM Port Forwarding

Do not open EC2 inbound port `8080`. Forward local workstation port `8080` over SSM Session Manager:

```powershell
# Windows PowerShell (Session Manager plugin required)
aws ssm start-session `
  --region ap-south-1 `
  --target i-071e12299009d44d2 `
  --document-name AWS-StartPortForwardingSession `
  --parameters '{"portNumber":["8080"],"localPortNumber":["8080"]}'
```

Then open `http://127.0.0.1:8080` in your local browser.

## Deployment & Rollback Safety Guarantees

- **Host Concurrency Lock:** Both `deploy-aws.sh` and `rollback-aws.sh` acquire `/var/lib/task-management/deploy.lock` via `flock -n 9`, preventing concurrent or duplicate deploy/rollback runs.
- **Immutable Digest State:** Verified image digests are recorded in `/var/lib/task-management/current-digest` and rotated to `/var/lib/task-management/previous-digest` only after `/actuator/health`, `/actuator/info` (`build.commit`), `/api/users` (`401`), and `/api/auth/csrf` pass.
- **First-Time Deploy Safety:** If no previous digest exists during a failed first deploy, `rollback-aws.sh` removes the failed container cleanly and exits without attempting an empty pull or modifying the database.
- **Database Compatibility Limitation During Rollback:** Rollback never runs destructive SQL (`flyway clean` is disabled). Future schema changes must remain backward-compatible (expand/contract pattern — e.g., nullable columns first), because rolling back to an older container after a destructive/incompatible schema migration will fail Hibernate `ddl-auto=validate` rather than corrupting data.

## Optional Cost-Conscious CloudWatch Setup

Local Docker logs default to bounded `json-file` (`10m` x `3` = max `30 MiB`). To opt into CloudWatch Logs without provisioning paid infrastructure automatically:

1. Attach an inline policy to `task-management-ec2-role`:
   ```json
   {
     "Version": "2012-10-17",
     "Statement": [
       {
         "Effect": "Allow",
         "Action": ["logs:CreateLogGroup", "logs:CreateLogStream", "logs:PutLogEvents", "logs:DescribeLogStreams"],
         "Resource": "arn:aws:logs:ap-south-1:886594960575:log-group:/task-management/prod/app:*"
       }
     ]
   }
   ```
2. Pre-create the log group with a **7-day retention** cap to stay within free-tier/low-cost bounds:
   ```bash
   aws logs create-log-group --region ap-south-1 --log-group-name /task-management/prod/app
   aws logs put-retention-policy --region ap-south-1 --log-group-name /task-management/prod/app --retention-in-days 7
   ```
3. Set GitHub repository variable `AWS_LOG_DRIVER=awslogs`. Monitor basic EC2 CPU/network/status metrics in AWS CloudWatch without extra agents, or remove the log group if unused.
