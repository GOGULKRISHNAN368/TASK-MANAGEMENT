# Database Schema

Database schemas are managed exclusively by **Flyway** (`src/main/resources/db/migration`). Hibernate is configured with `spring.jpa.hibernate.ddl-auto=validate` across all environments (`local`, `test`, `prod`), ensuring JPA mappings match the migrated MySQL schema.

## Entity Relationship

```text
users (1) ────────< (N) tasks
```

- One user can own zero or more tasks.
- Each task belongs to exactly one user (`tasks.user_id` is `NOT NULL` with foreign key `fk_tasks_user`).

## Tables

### `users` (`V1__create_users.sql`)

| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `BIGINT` | `PRIMARY KEY AUTO_INCREMENT` | Surrogate key |
| `name` | `VARCHAR(100)` | `NOT NULL` | Display name |
| `email` | `VARCHAR(255)` | `NOT NULL`, `UNIQUE (uk_users_email)` | Normalized lowercase |
| `password` | `VARCHAR(255)` | `NOT NULL` | BCrypt hash |
| `created_at` | `DATETIME(6)` | `NOT NULL` | Set on `@PrePersist` |
| `updated_at` | `DATETIME(6)` | `NOT NULL` | Updated on `@PreUpdate` |

### `tasks` (`V2__create_tasks.sql`)

| Column | Type | Constraints | Notes |
|---|---|---|---|
| `id` | `BIGINT` | `PRIMARY KEY AUTO_INCREMENT` | Surrogate key |
| `title` | `VARCHAR(150)` | `NOT NULL` | Task summary |
| `description` | `TEXT` | `NULL` | Optional details |
| `status` | `VARCHAR(30)` | `NOT NULL`, `CHECK` | `PENDING`, `IN_PROGRESS`, `COMPLETED` |
| `priority` | `VARCHAR(20)` | `NOT NULL`, `CHECK` | `LOW`, `MEDIUM`, `HIGH` |
| `due_date` | `DATE` | `NULL` | Optional target date |
| `user_id` | `BIGINT` | `NOT NULL`, `FOREIGN KEY (fk_tasks_user)` | References `users(id)` |
| `created_at` | `DATETIME(6)` | `NOT NULL` | Set on `@PrePersist` |
| `updated_at` | `DATETIME(6)` | `NOT NULL` | Updated on `@PreUpdate` |

### Indexes

- `idx_tasks_user_id` on `tasks(user_id)`
- `idx_tasks_status` on `tasks(status)`
- `idx_tasks_priority` on `tasks(priority)`
- `idx_tasks_due_date` on `tasks(due_date)`
