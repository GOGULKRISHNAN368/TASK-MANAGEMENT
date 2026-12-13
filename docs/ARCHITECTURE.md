# Architecture Guide

## Overview

TaskFlow uses a feature-based layered monolithic architecture designed to be straightforward to maintain, test, and operate on AWS.

```text
Browser (HTML5 / CSS3 / Vanilla JS)
   │  Fetch API + Session Cookie (JSESSIONID) + CSRF Header (X-XSRF-TOKEN)
   ▼
Spring Security Filter Chain (SecurityConfig)
   │  Auth rules, CSP/X-Frame-Options/nosniff/Referrer headers, CSRF validation
   ▼
REST Controllers (AuthController, UserController, TaskController)
   │  Request DTO validation (@Valid / @Validated)
   ▼
Service Layer (UserService, TaskService, CustomUserDetailsService)
   │  @Transactional boundaries, business rules, BCrypt encoding, SLF4J logging
   ▼
Mappers (UserMapper, TaskMapper) & Repositories (UserRepository, TaskRepository)
   │  Spring Data JPA + Hibernate (ddl-auto: validate) + Flyway migrations
   ▼
MySQL 8.4 (Docker / Windows MySQL locally, Testcontainers in CI, AWS RDS MySQL 8.4.11 in Prod)
```

## Package Structure

- `com.example.taskmanagement.config`: `PasswordEncoderConfig` (BCrypt), `SecurityConfig` (session + CSRF + headers + authorization rules).
- `com.example.taskmanagement.user`: `User` entity, `UserRepository`, `UserService`, `CustomUserDetailsService`, `UserMapper`, `UserController`, `AuthController`, request/response DTOs.
- `com.example.taskmanagement.task`: `Task` entity, `TaskStatus` & `TaskPriority` enums, `TaskRepository`, `TaskService`, `TaskMapper`, `TaskController`, request/response DTOs.
- `com.example.taskmanagement.exception`: `GlobalExceptionHandler` (`@RestControllerAdvice`) and domain exceptions (`ResourceNotFoundException`, `DuplicateEmailException`, `ResourceConflictException`, `ErrorResponse`).

## Key Architectural Decisions

1. **DTO Separation:** JPA entities (`User`, `Task`) are never returned from controllers. `UserResponse` never contains the password hash.
2. **No Unnecessary Service Interfaces:** Services are concrete `@Service` classes injected via constructors, avoiding boilerplate single-implementation interfaces.
3. **Referential Safety:** Deleting a user with assigned tasks is rejected in `UserService.delete` with HTTP `409 Conflict` (`ResourceConflictException`).
4. **Environment Profiles:** `local` (local MySQL / Docker Compose), `test` (MySQL `8.4` Testcontainers), and `prod` (AWS EC2 `task-management-server` `t3.micro` + AWS RDS `task-management-db` MySQL `8.4.11` with `sslMode=VERIFY_IDENTITY`, `DB_POOL_MAX_SIZE=2`, `DB_POOL_MIN_IDLE=0`, `APP_ADMIN_USERNAME`/`APP_ADMIN_PASSWORD_HASH`).
