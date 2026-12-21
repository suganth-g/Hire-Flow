# HireFlow Phase 13 — Observability, SLOs, Disaster Recovery & Performance Testing

## 1. Observability Architecture

- **Correlation IDs:** `CorrelationAndMetricsFilter` propagates `X-Correlation-ID` through MDC logging and HTTP response headers (`nginx/default.conf` forwards it, `SecurityConfig` exposes it in CORS).
- **Redaction:** Never log passwords, JWTs, `Authorization` headers, API keys, or candidate PII. `AiOrchestrationService.redactSensitivePii(...)` strips ID/key patterns before LLM calls.
- **Metrics & Percentiles:** `PlatformMetricsRegistry` tracks live request count, 4xx/5xx errors, error rate %, average latency, **p95**, and **p99** latencies. Persistent snapshots land in `capacity_metrics` via `POST /api/v1/global/capacity/snapshot`.
- **Prometheus Ready:** Reference scrape config and SLO alert rules are in [prometheus.yml](../../infra/observability/prometheus.yml) and [alert-rules.yml](../../infra/observability/alert-rules.yml). Add `io.micrometer:micrometer-registry-prometheus` to `backend/pom.xml` and expose `prometheus` when enabling live Prometheus scraping.

## 2. Service Level Objectives (SLOs) & Error Budgets

Seeded in `slo_definitions` and evaluated honestly via `GET /api/v1/global/slos`:

| SLO Key | Service | Target | Threshold | Data Source Status |
| --- | --- | --- | --- | --- |
| `API_AVAILABILITY` | `BACKEND_API` | 99.9% (30d) | Non-5xx | Live in-process registry |
| `API_LATENCY_P95` | `BACKEND_API` | 95.0% (30d) | ≤ 500 ms | Live p95 estimate |
| `DATABASE_AVAILABILITY` | `POSTGRESQL` | 99.95% (30d) | ≤ 100 ms | Live `SELECT 1` probe |
| `INTERVIEW_CONNECTION_SUCCESS` | `LIVEKIT_REALTIME` | 99.5% (30d) | ≤ 2000 ms | `NO_DATA` until LiveKit counters wired |
| `ASSESSMENT_SUBMISSION_SUCCESS` | `JUDGE0_CODING` | 99.5% (30d) | ≤ 10000 ms | `NO_DATA` until Judge0 counters wired |
| `AI_TASK_COMPLETION` | `AI_ORCHESTRATION` | 99.0% (30d) | ≤ 15000 ms | `NO_DATA` until AI window counters wired |

> **Do not advertise SLA uptime guarantees** externally until continuous external synthetic monitoring and 24/7 incident escalation are operational.

## 3. Disaster Recovery Strategy & Runbooks

| Target | Value | Notes |
| --- | --- | --- |
| Default RPO Target | `300s` (5 min) | Requires WAL archiving / PITR in managed PostgreSQL (daily `pg_dump` alone gives ~24h RPO) |
| Default RTO Target | `1800s` (30 min) | Must be validated by timed restore drills (`scripts/restore-drill.sh`) |
| Retention | `30 days` default | Configurable per backup & `organization_retention_settings` |

**Verification Rule:** `DisasterRecoveryService` keeps `restoreDrillVerified = false` until a `RESTORE_DRILL` (not `BACKUP_ONLY`) succeeds with a measured `rtoAchievedSeconds > 0`.

### Recovery Scripts
- Backup (non-destructive, SHA-256 + optional GPG): [backup-postgres.sh](../../scripts/backup-postgres.sh)
- Isolated Restore Drill (drops temp DB only, refuses `prod` names): [restore-drill.sh](../../scripts/restore-drill.sh)

### Incident Recovery Procedures
1. **Database Corruption**: Isolate failing primary, stop writes, restore latest verified backup (or PITR) into new instance, validate `flyway_schema_history` checksums and row counts, update `SPRING_DATASOURCE_URL`, run smoke test.
2. **Regional Outage**: Verify failover complies with each tenant's `data_residency_region` before flipping DNS. Never silently violate EU/IN residency.
3. **Redis Failure**: Automatic circuit-breaker fallback keeps API serving via bounded in-memory cache/rate limiter. Restart/replace Redis; cache repopulates on demand.
4. **Object Storage Failure**: Restore from cross-region replicated bucket / versioned backup; validate `sha256_checksum` against `storage_object_metadata`.
5. **Credential Compromise**: Rotate `JWT_SECRET`, DB password, Redis password, Stripe/AI/LiveKit keys immediately; revoke active `refresh_tokens`; audit `audit_logs`.
6. **Bad Application Deployment**: Redeploy previous immutable container image tag, run `POST /api/v1/platform/releases/{id}/smoke-test` and record rollback.

## 4. Load & Performance Testing Guide

Suite: [k6-hireflow-suite.js](../../load-tests/k6-hireflow-suite.js) with profiles in [profiles.json](../../load-tests/profiles.json) (`baseline`, `normal`, `peak`, `stress`).

```bash
BASE_URL=http://localhost:8081 \
TEST_PROFILE=baseline \
TEST_EMAIL=staging-user@example.com \
TEST_PASSWORD=replace-me \
k6 run load-tests/k6-hireflow-suite.js
```

Safety guards:
- Script refuses URLs containing `prod` unless explicitly overridden.
- Avoids sending real emails, paid Stripe checkouts, or billable AI API calls.
- Record actual measured results via `POST /api/v1/global/performance-tests` — **never invent benchmark numbers**.

## 5. Global Operations Dashboard API Contract (For Frontend Console)

> **Frontend Workspace Note:** `a:\Hire flow\src\` and `a:\Hire flow\tests\` are not present on disk in this environment (only the pre-built `dist/` bundle exists, which is a single `1.07 MB` JS chunk — confirming route-based code splitting should be implemented once `src/` is restored).

All 14 admin dashboard views map directly to implemented `/api/v1/global/*` endpoints (`ADMIN` role required unless noted):

1. Global Platform Overview → `GET /api/v1/global/overview`
2. Regional Infrastructure → `GET /api/v1/global/regions`, `PUT /api/v1/global/regions/{code}`, `PUT /api/v1/global/routing-policy`
3. Regional Service Health → `GET /api/v1/global/regions/health?probe=true`
4. Database Performance → `GET /api/v1/global/database/diagnostics`
5. Redis Monitoring → `GET /api/v1/global/cache/stats`
6. Traffic & API Analytics → `GET /api/v1/global/traffic/analytics`, `POST /api/v1/global/capacity/snapshot`
7. AI Workload Monitoring → `GET /api/v1/global/ai/queue`, `POST /api/v1/global/ai/queue/process`, `POST /api/v1/global/ai/queue/{id}/requeue`
8. Interview Infrastructure → `GET /api/v1/global/interviews/infrastructure`
9. Storage Monitoring → `GET /api/v1/global/storage/summary`, `POST /api/v1/global/storage/signed-url`
10. Load Test Reports → `GET/POST /api/v1/global/performance-tests`
11. Disaster Recovery Status → `GET /api/v1/global/disaster-recovery/status`, `POST /api/v1/global/disaster-recovery/backups`, `POST /api/v1/global/disaster-recovery/drills`
12. SLO & Error Budget → `GET /api/v1/global/slos`
13. Tenant Resource Usage → `GET /api/v1/global/tenants/resource-usage`, `GET/PUT /api/v1/global/tenants/{id}/region-policy`, `GET/PUT /api/v1/global/tenants/{id}/feature-flags`
14. Incident Management → Existing Phase 11 `GET/POST/PUT /api/v1/platform/incidents`
