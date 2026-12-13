# Test Cases Catalog

## Backend Unit & Security Tests

| Suite | Scenarios Covered |
|---|---|
| `TaskManagementApplicationTest` | Application instantiation and `main` bootstrap delegation |
| `SecurityConfigTest` | BCrypt hashing/matching, 401 on `/api/users` & `/actuator/metrics`, 302 redirect to `/login.html` on protected pages, security headers, 403 missing CSRF, 204 logout |
| `AuthControllerTest` | CSRF token generation, public registration (`201`), normalized login (`200`), bad credentials (`401`), `/api/auth/me` (`200` / `401`) |
| `UserControllerTest` | Create (`201` + `Location`), validation errors (`400`), list/get (`200`), update (`200`), delete (`204`), not found (`404`), duplicate email (`409`), malformed JSON (`400`), unsupported method (`405`) |
| `TaskControllerTest` | Create (`201`), filtered listing, invalid payload/enum (`400`), get/put/patch status/patch priority/delete, not found (`404`) |
| `UserServiceTest` | Email normalization, BCrypt encoding, duplicate rejection, lookup by ID & email, password retention on blank/null update, conflict on user delete with tasks |
| `CustomUserDetailsServiceTest` | Normalized lookup, `ROLE_USER` authority, null/missing user throws `UsernameNotFoundException` |
| `TaskServiceTest` | Task creation, missing user rejection, all filter combinations (`status`, `userId`, `priority`, `dueDate`, `search`), description normalization, status/priority updates, deletion |
| `UserMapperTest` & `TaskMapperTest` | DTO-entity mapping, password exclusion, description trimming, enum coverage |
| `UserEntityTest` & `TaskEntityTest` | `@PrePersist` and `@PreUpdate` timestamp callbacks |
| `GlobalExceptionHandlerTest` | All `@ExceptionHandler` mappings including `MethodArgumentNotValidException`, `ConstraintViolationException`, `AuthenticationException`, `DataIntegrityViolationException`, `Exception` |
| `DtoValidationTest` | Bean validation annotations across all 7 request DTOs |

## Integration, API & E2E Tests

| Suite | Scenarios Covered |
|---|---|
| `UserRepositoryIT` | MySQL Flyway schema, case-insensitive lookup, unique email constraint violation |
| `TaskRepositoryIT` | MySQL persistence, FK relation, `findWithFilters` query |
| `TaskManagementIntegrationIT` | Actuator health, CSRF + register + login, task CRUD, 409 delete conflict, cleanup |
| `TaskManagementApiIT` | REST Assured verification of auth enforcement, security headers, CSRF flow, task search |
| `frontend-tests/unit/*.test.js` | 100% coverage of `api.js`, `validation.js`, `utils.js`, `login.js`, `dashboard.js`, `users.js`, `tasks.js` |
| `frontend-tests/e2e/task-management.spec.js` | Unauthenticated redirect to `/login.html`, form validation, account registration, task creation, sign-out |
