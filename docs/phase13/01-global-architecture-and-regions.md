# HireFlow Phase 13 — Global Cloud Architecture & Regional Deployment

> **Status Honesty Notice:** Only the primary default region (`us-east-1`) is configured as `ACTIVE` in code (`service_regions`). `eu-central-1` (GDPR/EU zone) and `ap-south-1` (APAC/IN zone) are strictly modeled as `PLANNED` until cloud infrastructure, DNS routing, and live regional probes are deployed and verified.

## 1. Global Traffic Flow & Modular Monolith Topology

HireFlow retains a **hardened modular monolith** (Spring Boot 3.3.5, Java 17) rather than fragmenting into premature microservices or Kubernetes manifests. Regional scale-out runs identical container images behind regional load balancers.

```mermaid
flowchart TD
    U["Global Users (Recruiters, Candidates, Admins)"] --> DNS["Global DNS / Geo-Residency Router"]
    DNS --> CDN["CDN (Static SPA Assets Only — Never Private Resumes/Recordings)"]
    DNS --> US["Region: us-east-1 (ACTIVE Primary)"]
    DNS -. "Planned (Not Deployed)" .-> EU["Region: eu-central-1 (PLANNED EU Zone)"]
    DNS -. "Planned (Not Deployed)" .-> AP["Region: ap-south-1 (PLANNED APAC Zone)"]

    US --> LB["Regional Load Balancer / TLS Termination"]
    LB --> NGX["Nginx Edge (Security Headers, /api/, /ws/, gzip)"]
    NGX --> API["Spring Boot Modular Monolith Pool"]
    API --> PGP["PostgreSQL 16 Primary"]
    PGP -. "Optional Read-Replica" .-> PGR["PostgreSQL 16 Read Replica"]
    API --> RED["Redis 7 (Tenant Cache + Rate Limiter)"]
    API --> OBJ["Regional Object Storage (Private Buckets + Signed URLs)"]
    API --> LK["LiveKit SFU + STUN/TURN (Region-Aware)"]
    API --> J0["Judge0 Isolated Code Execution Sandbox"]
    API --> AIQ["Persistent AI Queue (Residency-Validated)"]
    AIQ --> AIP["Configured LLM Provider / Deterministic Fallback"]
```

## 2. Region Selection Criteria

| Region Code | Geography | Data Residency | Status | Selection Rationale |
| --- | --- | --- | --- | --- |
| `us-east-1` | North America | `US` | `ACTIVE` (default) | Primary single-region baseline matching current Compose deployment |
| `eu-central-1` | Europe | `EU` | `PLANNED` | GDPR-region isolation target (requires explicit DPA & legal review before onboarding) |
| `ap-south-1` | Asia Pacific | `IN` | `PLANNED` | Low-latency APAC/India interviews & DPDP-aware regional residency option |

## 3. Environment & Regional Deployment Matrix

1. **Public Static Assets**: Served via CDN with `Cache-Control: public, immutable` strictly for hashed `/assets/*` bundles.
2. **Dynamic API Traffic (`/api/*`)**: `Cache-Control: no-store, no-cache, must-revalidate` enforced in `nginx/default.conf`.
3. **WebSocket Signaling (`/ws/*`)**: Sticky sessions at LB + `/ws/` upgrade headers in Nginx. For multi-replica WS broadcast across nodes, bridge `InterviewRoomWebSocketHandler` through Redis Pub/Sub before disabling sticky sessions.
4. **Database & Cache Isolation**: Both stay inside `hireflow_internal` (`internal: true` Docker bridge) or private VPC subnets with TLS in cloud deployments.
5. **Secrets Management**: Inject `JWT_SECRET`, `POSTGRES_PASSWORD`, `SPRING_DATA_REDIS_PASSWORD`, `STRIPE_SECRET_KEY`, `AI_API_KEY`, and LiveKit keys from a secret manager (Vault / cloud Secrets Manager) — never commit `.env` values.

## 4. Regional Deployment Checklist (When Authorizing New Regions)

1. Provision regional PostgreSQL 16 primary (and optional read replica), Redis 7 (with AUTH + TLS), private S3-compatible bucket, and regional LiveKit + coturn (STUN/TURN) cluster.
2. Configure region env vars: `APP_REGION_CODE`, `APP_INSTANCE_ID`, `APP_TENANCY_STRICT_ISOLATION=true`, `APP_DB_READ_REPLICA_ENABLED`, `APP_DB_READ_REPLICA_URL`, `S3_REGION`, `S3_BUCKET`, `APP_LIVEKIT_URL`, `APP_LIVEKIT_TURN_URL`.
3. Update `service_regions` via `PUT /api/v1/global/regions/{regionCode}` only **after** live readiness checks succeed.
4. Verify regional probes via `GET /api/v1/global/regions/health?probe=true`.
5. Run cross-region tenant authorization & residency tests before enabling traffic routing.
6. Confirm regional privacy/data-protection obligations with legal counsel — do not assume one jurisdiction's framework applies globally.

## 5. Data Residency Controls

- Every organization has a `tenant_region_policies` row controlling `primary_region`, `data_residency_region`, `allowed_regions`, `allow_cross_region_ai`, and `allow_cross_region_media`.
- `GlobalRegionService.validateRegionAccess(...)` blocks unauthorized cross-region AI or media dispatch with HTTP `403`.
- Cross-region failover in `regional_routing_policies` defaults to `FALSE` to prevent accidental residency violations during outages.
