# HireFlow Phase 13 — Multi-Tenancy, PostgreSQL Scaling & Redis Architecture

## 1. Multi-Tenant Strategy Evaluation

| Strategy | Isolation | Cost & Ops Complexity | Recommended Use |
| --- | --- | --- | --- |
| `SHARED_DB` (Current Default) | Logical (`organization_id` + `TenantAccessService` + tenant-scoped cache keys) | Lowest cost, simplest migrations (Flyway V1–V11) | Default for Free, Starter, Professional, and standard Enterprise tenants |
| `SCHEMA_PER_TENANT` | PostgreSQL schema boundary | Medium migration fan-out & connection pool tuning | Large regulated tenants requiring schema isolation without separate DB cost |
| `DB_PER_TENANT` | Dedicated database instance | Highest cost & ops overhead | Strictly regulated Fortune-500 / dedicated-sovereignty contracts |

**Migration Safety Rule:** Never migrate an existing tenant off `SHARED_DB` without: (1) written migration plan, (2) verified checksummed backup & isolated restore drill, (3) downtime/cutover window, and (4) explicit stakeholder approval.

### Backend Tenant Isolation Hardening (Phase 13)
- `EnterpriseController` now enforces tenant membership via `TenantAccessService.requireMember(...)` for non-demo tenants and for **all** tenants whenever `app.tenancy.strict-isolation=true` (enabled by default in `application-staging.yml` and `application-prod.yml`).
- `GET /api/v1/organizations` returns only the caller's active member organizations (platform `ADMIN` sees all).
- `GET /api/v1/audit-logs` without `organizationId` is restricted strictly to platform `ADMIN`.
- `tenant_feature_flags` enables per-organization flag overrides without modifying global `feature_flags`.
- `tenant_resource_usage` tracks API volume, rate limits, storage bytes, AI tokens, active interviews, and cache hit/miss counts.

## 2. PostgreSQL 16 Scaling Architecture

### Implemented in `V11__phase13_global_scaling.sql`
- Added 17 missing composite/foreign-key indexes across high-volume tables: `audit_logs`, `organization_memberships`, `job_postings`, `candidate_applications`, `candidate_stage_history`, `recruitment_tasks`, `refresh_tokens`, `notifications`, `interview_rooms`, `interview_recordings`, `interview_scorecards`, `code_submissions`, `ai_usage_logs`, `ai_processing_jobs`, `service_health_records`, `usage_records`, `ai_executions`.
- Configured HikariCP leak detection (`leak-detection-threshold: 15000`), pool sizing env vars (`SPRING_HIKARI_MAX_POOL_SIZE`, `SPRING_HIKARI_MIN_IDLE`), and `max-lifetime: 1800000` in `application-prod.yml`.
- Added optional `ReadReplicaRoutingConfig` (`AbstractRoutingDataSource` wrapped in `LazyConnectionDataSourceProxy`) activated only when `APP_DB_READ_REPLICA_ENABLED=true`.

### Read-After-Write Consistency & Replica Lag
- `@Transactional(readOnly = true)` routes to `REPLICA` when read-replica routing is enabled.
- Strong consistency flows (login, refresh token rotation, tenant membership, RBAC changes, billing webhooks, idempotency checks) **must** execute on `PRIMARY` (`readOnly = false`).
- If a user creates a record and immediately reloads it, typical async streaming replication lag (5–200 ms) can momentarily hide the row on a replica. Monitor `pg_stat_replication` lag in staging/production and fall back to primary if lag exceeds 2 seconds.

### Partitioning & Archival Policy
- Partitioning is **intentionally NOT enabled in Flyway V11** because current data volumes do not justify operational complexity.
- When `audit_logs`, `ai_executions`, or `service_health_records` exceed **10 million rows**, review and benchmark the templates in [optional-partitioning-and-indexes.sql](../../infra/postgres/optional-partitioning-and-indexes.sql) (PostgreSQL-only partial indexes, BRIN indexes, and monthly `RANGE` partitioning).
- Archive expired `refresh_tokens` (using `idx_refresh_tokens_expires`) and aged `service_health_records` according to `organization_retention_settings`.

## 3. Distributed Caching & Rate Limiting (`TenantCacheService`)

- **Key Isolation Format:** Every key is strictly prefixed `tenant:{organizationId}:{namespace}:{key}`. Global/unscoped keys are rejected by `buildTenantKey(...)`.
- **Sensitive Namespace Denylist:** `password`, `secret`, `jwt`, `refresh_token`, `api_key`, `private_key`, and `permissions_revoked` throw `SecurityException` if passed to cache.
- **Protocol & Fallback:** Speaks native Redis RESP2 over TCP (`AUTH` optional) with configurable socket timeout (`APP_REDIS_TIMEOUT_MS`). On Redis outage, `ResilienceRegistry` opens the `REDIS` circuit breaker and `TenantCacheService` falls back cleanly to a bounded TTL in-memory store (`MAX_LOCAL_ENTRIES = 10,000`).
- **Cache Invalidation:** Explicit key eviction on writes (`evict(...)`) and prefix invalidation (`evictTenantNamespace(...)`) — never runs blocking `KEYS *` on production Redis.
- **Distributed Rate Limiting:** `RateLimitFilter` delegates to `TenantCacheService.tryAcquireRateLimit(...)` (`INCR` + `EXPIRE 65s`) across `/api/v1/auth/`, `/api/v1/coding/`, `/api/v1/ai/`, and `/api/v1/billing/checkout`, emitting `X-RateLimit-Limit` and `Retry-After: 60`.
