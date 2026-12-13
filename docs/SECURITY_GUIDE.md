# Security Guide

## Application Security Controls

1. **Authentication & Password Storage:**
   - User passwords and the configured administrator credential (`APP_ADMIN_USERNAME` + `APP_ADMIN_PASSWORD_HASH`) are verified using `BCryptPasswordEncoder` (`PasswordEncoderConfig`).
   - Startup fails fast in `CustomUserDetailsService` if `prod` is missing `APP_ADMIN_USERNAME` / `APP_ADMIN_PASSWORD_HASH`, if an insecure default username is configured (`admin`, `root`, `admin@example.com`, etc.), if the hash is not valid BCrypt, or if the hash matches common weak default passwords.
   - Passwords are never logged and never returned in `UserResponse` or `TaskResponse`.
   - Spring Security (`SecurityConfig`) protects all application pages (`/`, `/users.html`, `/tasks.html`), `/api/users/**`, `/api/tasks/**`, `/api/auth/me`, and `/actuator/metrics/**`.
2. **CSRF & Session Security:**
   - Uses `CookieCsrfTokenRepository.withHttpOnlyFalse()` with `CsrfTokenRequestAttributeHandler`.
   - Mutating requests (`POST`, `PUT`, `PATCH`, `DELETE`) require a valid `X-XSRF-TOKEN` header.
   - `JSESSIONID` cookie is marked `HttpOnly` with `SameSite=Lax`.
3. **HTTP Security Headers (`SecurityConfig`):**
   - `X-Content-Type-Options: nosniff`
   - `X-Frame-Options: DENY`
   - `Referrer-Policy: strict-origin-when-cross-origin`
   - `Content-Security-Policy: default-src 'self'; script-src 'self'; style-src 'self'; connect-src 'self'; img-src 'self' data:`
4. **Input Validation, Host Isolation & Error Handling:**
   - Backend uses Jakarta Bean Validation and parameterized JPA/JPQL queries; frontend renders untrusted strings with `textContent`.
   - Production container binds exclusively to `127.0.0.1:8080:8080` on EC2 (no public port `8080`, SSH port `22`, or ALB), accessed via SSM port forwarding.
   - `/etc/task-management/prod.env` must be owned by `root` (`uid=0`) with permissions `600`, enforced by `deploy-aws.sh` and `rollback-aws.sh`.
   - `application-prod.yml` disables server error messages, binding errors, and stack traces (`include-stacktrace: never`).

## Automated Security Scanning, Vulnerability Policy & SBOM

- **No Bypass Policy:** Security workflows never use `continue-on-error: true`. Missing `AWS_ROLE_TO_ASSUME` or SonarCloud credentials fail explicitly rather than silently passing.
- **Gitleaks & CodeQL:** `.gitleaks.toml` prevents secrets from entering Git history; CodeQL runs SAST for `java-kotlin` and `javascript-typescript`.
- **OWASP Dependency-Check & `npm audit`:** Blocks on `npm audit --audit-level=high` and CVSS >= 7 (`NVD_API_KEY` recommended in GitHub Secrets).
- **Trivy Fixed + Unfixed Policy & CycloneDX SBOM:** Scans both filesystem (`pom.xml`) and the pre-push Docker image with `ignore-unfixed: false` so **all** fixed and unfixed `HIGH`/`CRITICAL` CVEs are reported in JSON artifacts (`trivy-fs-report.json`, `trivy-image-report.json`) alongside downloadable CycloneDX SBOM (`sbom.cdx.json`), and **blocks** the build on any fixed `HIGH`/`CRITICAL` CVE or any unfixed `CRITICAL` CVE.
