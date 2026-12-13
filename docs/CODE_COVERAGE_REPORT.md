# Code Coverage Report

Both backend (JaCoCo) and frontend (Vitest V8) enforce a hard **100%** build-failing quality gate across all coverage metrics.

## Backend Coverage (JaCoCo 0.8.14)

Command: `./mvnw clean verify -B` (49 Surefire unit/slice tests + 4 Failsafe MySQL 8.4 Testcontainers / REST Assured integration suites, 0 failures, 0 skipped).

| Metric | Missed | Threshold | Status |
|---|---|---|---|
| Instructions | 0 | 100% | Passed |
| Branches | 0 | 100% | Passed |
| Lines | 0 | 100% | Passed |
| Complexity | 0 | 100% | Passed |
| Methods | 0 | 100% | Passed |
| Classes | 0 (29/29) | 100% | Passed |

Generated HTML/XML/CSV reports are located at `target/site/jacoco/`.

## Frontend Coverage (Vitest 5.1.2 + V8)

Command: `npm run test:coverage` (7 test files, 22 tests, 0 failures).

| File | Statements | Branches | Functions | Lines |
|---|---|---|---|---|
| `api.js` | 100% | 100% | 100% | 100% |
| `dashboard.js` | 100% | 100% | 100% | 100% |
| `login.js` | 100% | 100% | 100% | 100% |
| `tasks.js` | 100% | 100% | 100% | 100% |
| `users.js` | 100% | 100% | 100% | 100% |
| `utils.js` | 100% | 100% | 100% | 100% |
| `validation.js` | 100% | 100% | 100% | 100% |
| **All files** | **100%** | **100%** | **100%** | **100%** |
