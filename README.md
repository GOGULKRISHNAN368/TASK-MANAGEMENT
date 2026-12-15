# TaskFlow — Task Management Application

A complete Spring Boot 4.2 + Java 21 Task Management monolith with a vanilla HTML/CSS/JavaScript frontend, Spring Security (BCrypt + session cookies + CSRF), MySQL + Flyway migrations, 100% backend (JaCoCo) and frontend (Vitest V8) unit test coverage, unified Allure test reporting, GitHub Actions CI/CD, security scanning, Grafana k6 performance scripts, Docker, and AWS production deployment (ECR + EC2 via SSM + RDS MySQL 8.4.11).

## Technology Stack

- **Backend:** Java 21 LTS, Spring Boot 4.2.0, Spring Web, Spring Data JPA (Hibernate), Spring Security (BCrypt + `CookieCsrfTokenRepository`), Jakarta Bean Validation, Flyway, Spring Boot Actuator, MySQL Connector/J, SLF4J + Logback.
- **Frontend:** HTML5, CSS3, Vanilla JavaScript (ES Modules, Fetch API) served from `src/main/resources/static`.
- **Testing & Reporting:** JUnit Platform (JUnit 6 / `junit-jupiter`), Mockito, AssertJ, MockMvc, Spring Boot Test, `@DataJpaTest`, MySQL 8.4 Testcontainers, REST Assured, JaCoCo (100% gate), Vitest 5.1.2 + jsdom + V8 coverage (100% gate), Playwright (`chromium` + `mobile`), Allure Report (`allure-junit-platform`, `allure-rest-assured`, `allure-vitest`, `allure-playwright`), Postman, Grafana k6.
- **CI/CD & Security:** GitHub Actions (OIDC-only AWS auth), SonarQube Cloud, ESLint, Gitleaks, CodeQL, OWASP Dependency-Check, `npm audit`, Dependabot, Hadolint, Trivy (FS, container, config, CycloneDX SBOM), Actionlint, ShellCheck.
- **AWS Production Infrastructure (`ap-south-1`):** Amazon ECR (private immutable repository), Amazon EC2 (`task-management-server`, Amazon Linux 2023 AMD64 via AWS SSM), Amazon RDS (`task-management-db`, MySQL 8.4.11 with `sslMode=VERIFY_IDENTITY`).

## Quick Start (Local)

1. Copy `.env.example` to `.env` (never commit `.env`):
   ```powershell
   Copy-Item .env.example .env
   ```
2. Start local MySQL and application with Docker Compose:
   ```powershell
   ./mvnw package -DskipTests
   docker compose up --build
   ```
   Or start only MySQL in Docker (or use local Windows MySQL 8.0) and run Spring Boot locally:
   ```powershell
   ./mvnw spring-boot:run
   ```
3. Open `http://localhost:8080` in your browser, click **Create account** to register, and sign in.

## Running Tests & Quality Checks

- **Backend unit tests + 100% JaCoCo check (no Docker required):**
  ```powershell
  ./mvnw verify -DskipITs=true
  ```
- **Backend unit + MySQL 8.4 Testcontainers + REST Assured integration tests (Docker required):**
  ```powershell
  ./mvnw clean verify
  ```
- **Frontend lint + 100% Vitest coverage:**
  ```powershell
  npm ci
  npm run lint
  npm run test:coverage
  ```
- **Playwright E2E tests (app running on `http://localhost:8080`):**
  ```powershell
  npx playwright install chromium
  npm run e2e
  ```
- **Unified Allure Test Report (combines Backend + Vitest + Playwright):**
  ```powershell
  npm run allure:generate
  npm run allure:open
  ```

## AWS Production Architecture & Deployment (`ap-south-1`)

| Component | AWS Resource | Configuration Highlights |
|---|---|---|
| **Container Registry** | Amazon ECR (`task-management-api`) | Private repo, immutable tags (`sha-<commit>`), AES-256 encryption, basic scan on push |
| **Application Server** | Amazon EC2 (`task-management-server` / `i-071e12299009d44d2`) | `t3.micro` (`linux/amd64`, Amazon Linux 2023), `--memory=640m`, container bound strictly to `127.0.0.1:8080:8080` |
| **Database** | Amazon RDS MySQL `8.4.11` (`task-management-db`) | Private VPC access only (public access disabled), verified TLS (`sslMode=VERIFY_IDENTITY`), HikariCP `max=2`, `min-idle=0` |
| **Access & Auth** | AWS IAM OIDC + SSM Session Manager | Keyless GitHub Actions OIDC (`AWS_ROLE_TO_ASSUME`), EC2 runtime env protected at `/etc/task-management/prod.env` (`root:root`, `600`) |

### CI/CD Production Flow ([cd.yml](.github/workflows/cd.yml))

1. Run Code Quality, Backend/Frontend Tests, 100% Coverage Gates, and Dependency/Secret Scans.
2. Build Docker image once, scan with Trivy, push with immutable `sha-<commit>` tag (or reuse verified existing ECR digest on redeploy).
3. Wait for ECR Basic Scan verification and deploy exact `sha256` digest via AWS SSM (`scripts/deploy-aws.sh`).
4. Verify loopback Actuator health and automated smoke check; trigger SSM rollback (`scripts/rollback-aws.sh`) on failure.

### Accessing the Deployed App via AWS SSM Port Forwarding

Inbound port `8080` and SSH (`22`) remain closed on EC2. Forward the loopback port securely from your workstation:

```powershell
aws ssm start-session `
  --region ap-south-1 `
  --target i-071e12299009d44d2 `
  --document-name AWS-StartPortForwardingSession `
  --parameters '{"portNumber":["8080"],"localPortNumber":["8080"]}'
```

Then open `http://localhost:8080` in your browser. See [AWS Deployment Guide](docs/AWS_DEPLOYMENT_GUIDE.md) and [AWS RDS MySQL Setup](docs/AWS_RDS_SETUP.md) for full setup steps.

## Documentation Index

- [Architecture Guide](docs/ARCHITECTURE.md)
- [Database Schema](docs/DATABASE_SCHEMA.md)
- [API Documentation](docs/API_DOCUMENTATION.md)
- [Testing Guide](docs/TESTING_GUIDE.md)
- [Test Cases](docs/TEST_CASES.md)
- [Code Coverage Report](docs/CODE_COVERAGE_REPORT.md)
- [CI/CD Guide](docs/CI_CD_GUIDE.md)
- [Security Guide](docs/SECURITY_GUIDE.md)
- [Performance Report](docs/PERFORMANCE_REPORT.md)
- [AWS Deployment Guide](docs/AWS_DEPLOYMENT_GUIDE.md)
- [AWS RDS MySQL Setup](docs/AWS_RDS_SETUP.md)
- [Final Report](docs/FINAL_REPORT.md)
