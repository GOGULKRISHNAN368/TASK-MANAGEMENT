# TaskFlow — Task Management Application

A complete Spring Boot 4.2 + Java 21 Task Management monolith with a vanilla HTML/CSS/JavaScript frontend, Spring Security (BCrypt + session cookies + CSRF), MySQL + Flyway migrations, 100% backend (JaCoCo) and frontend (Vitest V8) unit test coverage, GitHub Actions CI/CD, security scanning, Grafana k6 performance scripts, Docker, and AWS production deployment (ECR + EC2 via SSM + RDS MySQL 8.4.11).

## Technology Stack

- **Backend:** Java 21 LTS, Spring Boot 4.2.0, Spring Web, Spring Data JPA (Hibernate), Spring Security (BCrypt + `CookieCsrfTokenRepository`), Jakarta Bean Validation, Flyway, Spring Boot Actuator, MySQL Connector/J, SLF4J + Logback.
- **Frontend:** HTML5, CSS3, Vanilla JavaScript (ES Modules, Fetch API) served from `src/main/resources/static`.
- **Testing:** JUnit 5, Mockito, AssertJ, MockMvc, Spring Boot Test, `@DataJpaTest`, MySQL 8.4 Testcontainers, REST Assured, JaCoCo (100% gate), Vitest 5.1.2 + jsdom + V8 coverage (100% gate), Playwright, Postman, Grafana k6.
- **CI/CD & Security:** GitHub Actions, SonarQube Cloud, ESLint, Gitleaks, CodeQL, OWASP Dependency-Check, `npm audit`, Dependabot, Hadolint, Trivy (FS, container, config, CycloneDX SBOM), Actionlint, ShellCheck.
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
