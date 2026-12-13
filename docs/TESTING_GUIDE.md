# Testing Guide

## Test Pyramid

1. **Backend Unit & WebMvc Slice Tests (`*Test.java`):**
   - Executed by Maven Surefire (`./mvnw test` or `./mvnw verify -DskipITs=true`).
   - Covers services, mappers, entities, DTO validation, exception handler, `SecurityConfig`, `AuthController`, `UserController`, and `TaskController`.
   - Enforces **100% JaCoCo coverage** across instructions, lines, branches, complexity, methods, and classes.
2. **Backend Integration & API Tests (`*IT.java`):**
   - Executed by Maven Failsafe (`./mvnw clean verify`) with Docker running.
   - **MySQL 8.4 Testcontainers (`AbstractMySqlIntegrationTest`):** Matches AWS RDS MySQL `8.4.11` and local Docker Compose `mysql:8.4`; runs `UserRepositoryIT`, `TaskRepositoryIT`, `TaskManagementIntegrationIT`, and REST Assured `TaskManagementApiIT`.
3. **Frontend Unit Tests (Vitest + jsdom + V8):**
   - Executed via `npm run test:coverage`.
   - Enforces **100% coverage** across statements, branches, functions, and lines for all 7 modules in `src/main/resources/static/js/`.
4. **End-to-End Browser Tests (Playwright):**
   - Executed via `npm run e2e` against an isolated Docker or local MySQL-backed server.
5. **API Collection (Postman):**
   - Import `postman/TaskManagement.postman_collection.json` and `postman/Local.postman_environment.json`.
6. **Performance Tests (Grafana k6):**
   - `performance/smoke-test.js`, `load-test.js`, and `stress-test.js`.
