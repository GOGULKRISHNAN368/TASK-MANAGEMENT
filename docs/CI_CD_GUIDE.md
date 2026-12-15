# CI/CD Guide

## GitHub Actions Workflows

| Workflow | File | Trigger | Purpose |
|---|---|---|---|
| CI Pipeline | `.github/workflows/ci.yml` | Push (`main`, `develop`), PR (`main`) | Maven verify (unit + `mysql:8.4` Testcontainers ITs + REST Assured + 100% JaCoCo), ESLint + 100% Vitest, Playwright E2E (desktop `chromium` + `mobile`), Unified Allure Report (`allure-report` artifact + `gh-pages` history on `main`), Hadolint, ShellCheck, Actionlint, SonarQube Cloud |
| PR Validation | `.github/workflows/pr-checks.yml` | Pull request events | Conventional Commits (`scripts/validate-commits.sh`), PR title/body & secret-file diff check (`scripts/validate-pr.sh`) |
| Security & SBOM | `.github/workflows/security.yml` | Push (`main`), PR, weekly cron, manual | Gitleaks, CodeQL (`java-kotlin`, `javascript-typescript`), `npm audit`, OWASP Dependency-Check, Trivy FS & image scans (reporting fixed + unfixed CVEs), CycloneDX SBOM artifact |
| Performance | `.github/workflows/performance.yml` | Weekly cron, manual dispatch | Grafana k6 `smoke`, `load`, and `stress` suites |
| CD Pipeline | `.github/workflows/cd.yml` | Manual dispatch (`workflow_dispatch`, restricted to `refs/heads/main` with explicit `DEPLOY` confirmation until OIDC/secrets/EC2 are configured) | Serialized production pipeline (`concurrency: production-deployment`): Quality -> Tests -> 100% Coverage -> Dependency & Secret Scans -> Single Docker Build -> Trivy Pre-Push Scan -> Immutable `sha-<commit>` ECR Push -> Digest Resolution -> ECR Basic Scan Wait & Gate -> EC2 SSM Deploy (`127.0.0.1:8080`) -> Loopback Health & Smoke Check -> Automated SSM Rollback on Failure |

## GitHub Actions OIDC-Only Authentication (No Static IAM Keys)

Permanent IAM access keys (`AWS_ACCESS_KEY_ID` / `AWS_SECRET_ACCESS_KEY`) are **not used or supported**. Configure an AWS IAM OIDC Identity Provider for `https://token.actions.githubusercontent.com` (`Audience: sts.amazonaws.com`) and an IAM Role (`AWS_ROLE_TO_ASSUME`) with the trust policy and least-privilege permissions below.

### IAM Role Trust Policy (Replace `<GITHUB_OWNER>` and `<GITHUB_REPO>`)

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Principal": {
        "Federated": "arn:aws:iam::886594960575:oidc-provider/token.actions.githubusercontent.com"
      },
      "Action": "sts:AssumeRoleWithWebIdentity",
      "Condition": {
        "StringEquals": {
          "token.actions.githubusercontent.com:aud": "sts.amazonaws.com",
          "token.actions.githubusercontent.com:sub": [
            "repo:<GITHUB_OWNER>/<GITHUB_REPO>:ref:refs/heads/main",
            "repo:<GITHUB_OWNER>/<GITHUB_REPO>:environment:production"
          ]
        }
      }
    }
  ]
}
```

### Least-Privilege IAM Permissions Policy

```json
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "EcrAuth",
      "Effect": "Allow",
      "Action": "ecr:GetAuthorizationToken",
      "Resource": "*"
    },
    {
      "Sid": "EcrRepoPushAndScanRead",
      "Effect": "Allow",
      "Action": [
        "ecr:BatchCheckLayerAvailability",
        "ecr:CompleteLayerUpload",
        "ecr:DescribeImages",
        "ecr:DescribeImageScanFindings",
        "ecr:InitiateLayerUpload",
        "ecr:PutImage",
        "ecr:UploadLayerPart"
      ],
      "Resource": "arn:aws:ecr:ap-south-1:886594960575:repository/task-management-api"
    },
    {
      "Sid": "SsmSendDeployAndRollbackCommand",
      "Effect": "Allow",
      "Action": "ssm:SendCommand",
      "Resource": [
        "arn:aws:ec2:ap-south-1:886594960575:instance/i-071e12299009d44d2",
        "arn:aws:ssm:ap-south-1::document/AWS-RunShellScript"
      ]
    },
    {
      "Sid": "SsmPollCommandInvocation",
      "Effect": "Allow",
      "Action": "ssm:GetCommandInvocation",
      "Resource": "*"
    }
  ]
}
```

## Required GitHub Secrets, Variables & Environment Setup

- **GitHub Environment (`production`):** Configure deployment branch protection to `main` only (optional manual reviewer approval).
- **GitHub Secrets (`Settings -> Secrets and variables -> Actions -> Secrets`):**
  - `AWS_ROLE_TO_ASSUME` — IAM OIDC Role ARN (required for `cd.yml`).
  - `SONAR_TOKEN` — SonarQube Cloud token (required by `sonarcloud` job in `ci.yml`).
  - `NVD_API_KEY` — Recommended for OWASP Dependency-Check in `security.yml` to avoid NVD API throttling.
- **GitHub Variables (`Settings -> Secrets and variables -> Actions -> Variables`):**
  - `SONAR_ORGANIZATION` — SonarQube Cloud organization key (required by `ci.yml`).
  - `SONAR_PROJECT_KEY` — Defaults to `task-management-api`.
  - `AWS_LOG_DRIVER` — Optional (`json-file` default, or `awslogs` when CloudWatch logging is enabled).
- **Checks Requiring GitHub Hosting:** **CodeQL** (SARIF upload / GitHub Advanced Security or public repo) and **SonarQube Cloud** (`SONAR_TOKEN` + `SONAR_ORGANIZATION`) only execute inside GitHub Actions after repository setup.
- **Branch Protection:** Run `./scripts/configure-branch-protection.sh <owner>/<repo> main` after pushing.
