# AWS RDS MySQL Setup (`ap-south-1`)

## RDS Instance Configuration

- **Engine:** MySQL `8.4.11`
- **Identifier:** `task-management-db`
- **Endpoint:** `task-management-db.ctwo8ye0yev8.ap-south-1.rds.amazonaws.com`
- **Port:** `3306`
- **Database Name:** `task_management`
- **Application User:** `taskapp`
- **Network Isolation:** Public access disabled; accessible from EC2 `task-management-server` (`i-071e12299009d44d2`) inside the private VPC security group.

## Verified TLS & Connection Pool Configuration

`Dockerfile` imports AWS RDS's regional certificate bundle (`https://truststore.pki.rds.amazonaws.com/ap-south-1/ap-south-1-bundle.pem`) into the JVM `cacerts` truststore so `mysql-connector-j` enforces `sslMode=VERIFY_IDENTITY` without disabling hostname or certificate verification.

`src/main/resources/application-prod.yml` configures HikariCP conservatively for `t3.micro` + RDS MySQL `8.4.11` while preserving environment variable overrides:

```yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:mysql://${DB_HOST:task-management-db.ctwo8ye0yev8.ap-south-1.rds.amazonaws.com}:${DB_PORT:3306}/${DB_NAME:task_management}?sslMode=VERIFY_IDENTITY&serverTimezone=UTC}
    username: ${DB_USERNAME:taskapp}
    password: ${DB_PASSWORD}
    hikari:
      maximum-pool-size: ${DB_POOL_MAX_SIZE:2}
      minimum-idle: ${DB_POOL_MIN_IDLE:0}
```

## Flyway Privileges & MySQL 8.4.11 Compatibility

- **Required `taskapp` Privileges (on `task_management.*` only):** `SELECT`, `INSERT`, `UPDATE`, `DELETE`, `CREATE`, `ALTER`, `INDEX`, `REFERENCES`, `CREATE TEMPORARY TABLES`, `LOCK TABLES` (standard schema-scoped DML/DDL privileges; no `SUPER` or `CREATE DATABASE` needed because Flyway runs inside existing database `task_management`).
- **Verified Migrations:**
  - `V1__create_users.sql`: creates `users` (`pk_users`, `uk_users_email`) plus `flyway_schema_history`.
  - `V2__create_tasks.sql`: creates `tasks` (`pk_tasks`, `fk_tasks_user`, `ck_tasks_status`, `ck_tasks_priority`) and 4 query indexes (`idx_tasks_user_id`, `idx_tasks_status`, `idx_tasks_priority`, `idx_tasks_due_date`).
- **Schema Validation:** Hibernate runs with `spring.jpa.hibernate.ddl-auto: validate` against MySQL `8.4.11`, and automated Testcontainers integration tests execute against `mysql:8.4`.
- **Rollback Limitation:** Because `clean-disabled` remains `true` and rollbacks only swap application container digests, schema migrations must remain forward-compatible with the prior release (expand/contract pattern) if zero-downtime rollback is needed.
