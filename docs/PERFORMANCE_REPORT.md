# Performance Report & Grafana k6 Guide

## k6 Test Suites (`performance/`)

| Script | Profile | Thresholds | Purpose |
|---|---|---|---|
| `performance/smoke-test.js` | 1 VU for 20s | `http_req_failed < 1%`, `p(95) < 500ms` | Verify health, auth, and task read latency |
| `performance/load-test.js` | Ramp 10 -> 15 -> 0 VUs (2m) | `http_req_failed < 1%`, `p(95) < 800ms` | Full register/login/create-task/filter/cleanup cycle |
| `performance/stress-test.js` | Ramp 15 -> 35 -> 50 -> 0 VUs (1m40s) | `http_req_failed < 5%`, `p(95) < 1500ms` | Identify saturation limits on public endpoints |

## Observed Local Results (`t3.micro`-Bounded Container + Isolated Docker MySQL 8.4)

Executed via `grafana/k6:latest` against `task-management-api:verify` (`--memory=640m --memory-swap=640m`, `SPRING_PROFILES_ACTIVE=prod`, `DB_POOL_MAX_SIZE=2`, `DB_POOL_MIN_IDLE=0`, `server.tomcat.threads.max=32`) connected to an isolated `mysql:8.4` container on `task-verify-net`:

| Suite | Iterations | Requests | Checks Succeeded | HTTP Failed | p(95) Latency | Post-Run Container RSS (`640MiB` cap) | Status |
|---|---|---|---|---|---|---|---|
| `load-test.js` | 787 | 5,509 (`45.73/s`) | 4,722 / 4,722 (100%) | 0.00% | 546.21 ms | `378.6MiB / 640MiB` (`59.15%`, 36 PIDs) | Passed |
| `stress-test.js` | 12,898 | 38,694 (`386.75/s`) | 38,694 / 38,694 (100%) | 0.00% | 4.62 ms | `382.5MiB / 640MiB` (`59.76%`, 47 PIDs) | Passed |

## Production Guidance (AWS EC2 `t3.micro` + RDS MySQL `8.4.11`)

- Run automated k6 load/stress tests only against isolated local Docker or CI environments (`performance.yml`), never destructively against the production `task-management-db` RDS instance.
- `application-prod.yml` configures HikariCP defaults `DB_POOL_MAX_SIZE=2` and `DB_POOL_MIN_IDLE=0` (with env var overrides preserved) and `server.tomcat.threads.max=32` so JVM RSS remains well below the `640MiB` container limit on `t3.micro`.
