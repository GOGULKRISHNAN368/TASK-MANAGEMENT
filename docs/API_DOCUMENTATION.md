# API Documentation

All endpoints speak JSON (`application/json`). Mutating endpoints (`POST`, `PUT`, `PATCH`, `DELETE`) require the `X-XSRF-TOKEN` header matching the `XSRF-TOKEN` cookie (issued by `GET /api/auth/csrf` or any `GET` response).

## Authentication Endpoints (`/api/auth`)

| Method | Path | Auth | Description |
|---|---|---|---|
| `GET` | `/api/auth/csrf` | Public | Issues `XSRF-TOKEN` cookie and returns `{ "token": "..." }` |
| `POST` | `/api/auth/register` | Public | Registers a user (`name`, `email`, `password` >= 8 chars); returns `201 Created` |
| `POST` | `/api/auth/login` | Public | Authenticates (`email`, `password`), sets `JSESSIONID` cookie; returns `200 OK` |
| `GET` | `/api/auth/me` | Required | Returns current signed-in `UserResponse`; `401` if unauthenticated |
| `POST` | `/api/auth/logout` | Required | Invalidates session and clears `JSESSIONID`; returns `204 No Content` |

## User Endpoints (`/api/users`) — Authentication Required

| Method | Path | Description | Responses |
|---|---|---|---|
| `POST` | `/api/users` | Create a user | `201`, `400`, `409` (duplicate email) |
| `GET` | `/api/users` | List all users | `200`, `401` |
| `GET` | `/api/users/{id}` | Get user by ID | `200`, `400`, `404` |
| `PUT` | `/api/users/{id}` | Update user (password optional) | `200`, `400`, `404`, `409` |
| `DELETE` | `/api/users/{id}` | Delete user without tasks | `204`, `404`, `409` (has tasks) |

## Task Endpoints (`/api/tasks`) — Authentication Required

| Method | Path | Description | Responses |
|---|---|---|---|
| `POST` | `/api/tasks` | Create a task | `201`, `400`, `404` (missing user) |
| `GET` | `/api/tasks` | List tasks with optional filters (`status`, `userId`, `priority`, `dueDate`, `search`) | `200`, `400` |
| `GET` | `/api/tasks/{id}` | Get task by ID | `200`, `404` |
| `PUT` | `/api/tasks/{id}` | Full task update | `200`, `400`, `404` |
| `PATCH` | `/api/tasks/{id}/status` | Update task status | `200`, `400`, `404` |
| `PATCH` | `/api/tasks/{id}/priority` | Update task priority | `200`, `400`, `404` |
| `DELETE` | `/api/tasks/{id}` | Delete task | `204`, `404` |

## Actuator Endpoints

- `GET /actuator/health` (public) — Application and DB readiness (`{"status":"UP"}`).
- `GET /actuator/info` (public) — Application name and version.
- `GET /actuator/metrics` (authenticated) — JVM and HTTP metrics.

## Standard Error Format (`ErrorResponse`)

```json
{
  "timestamp": "2026-12-13T09:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "path": "/api/users",
  "fieldErrors": {
    "email": "Email must be valid"
  }
}
```
