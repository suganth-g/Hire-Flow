# HireFlow — Production Architecture & Deployment Guide

## 1. Architecture Overview

HireFlow is a multi-tenant recruitment, coding assessment, and live interview SaaS platform structured into:

- **Frontend (`nginx` + React 19 / TypeScript / Vite / Tailwind White SaaS UI)**:
  - Served by non-root `nginx` on port `8080` behind TLS termination.
  - SPA fallback routing (`try_files $uri $uri/ /index.html`) configured in [nginx/default.conf](../nginx/default.conf).
  - Reverse proxies `/api/`, `/ws/`, and `/actuator/` to the internal Spring Boot backend (`http://backend:8080`).
- **Backend (`hireflow-backend` — Java 17, Spring Boot 3.3.5, Spring Security, JPA, Flyway)**:
  - Stateless JWT authentication with refresh-token rotation and reuse detection.
  - Multi-tenant organization isolation (`TenantAccessService`, `organization_memberships`).
  - Correlation ID logging (`X-Correlation-ID` via `CorrelationAndMetricsFilter`), fixed-window rate limiting (`RateLimitFilter`), and Spring Boot Actuator probes (`/actuator/health/liveness`, `/actuator/health/readiness`).
- **Database (`PostgreSQL 16`) & Migrations (`Flyway V1–V9`)**:
  - Strictly isolated inside Docker network `hireflow_internal` (`internal: true`) — never published on host ports in staging or production.
- **Cache & Ephemeral State (`Redis 7`)**:
  - Isolated on `hireflow_internal`; optional in local development (`APP_REDIS_ENABLED=false`).

## 2. Deployment Topologies

| Environment | Profile | Compose File | Notes |
| --- | --- | --- | --- |
| Local Dev | `dev` (default) | `docker-compose.yml` | Runs Postgres locally on port `5432`; backend via `mvn spring-boot:run` and frontend via `npm run dev`. |
| Staging | `staging` | `docker-compose.staging.yml` | `application-staging.yml`, Redis enabled, isolated internal network, Nginx edge on port `8081`. |
| Production | `prod` | `docker-compose.prod.yml` | `application-prod.yml`, swagger/api-docs disabled, `ddl-auto: validate`, TLS recommended via cloud LB/Caddy/Ingress in front of port `80`. |

## 3. Release & CI/CD Workflow ([ci-cd.yml](../.github/workflows/ci-cd.yml))

1. **Frontend CI**: `npm ci`, `npm run lint`, `npm test`, `npm run build` (`VITE_API_BASE_URL=/api/v1`).
2. **Backend CI**: `mvn test -B` (runs full Spring Boot + Flyway + RBAC + Webhook + Tenant Isolation test suites), PostgreSQL 16 live Flyway validation + `/actuator/health/readiness` boot check, versioned JAR build.
3. **Container Security Scan**: Builds `Dockerfile.backend` and `Dockerfile.frontend` and runs Trivy vulnerability scan.
4. **Staging Rollout**: Validates staging compose and pushes release record (`POST /api/v1/platform/releases`).
5. **Production Approval Gate**: Protected GitHub `production` environment requiring manual reviewer sign-off.
6. **Post-Deploy Smoke Test & Rollback**: Execute `POST /api/v1/platform/releases/{id}/smoke-test` from the Platform Console (or verify `GET /actuator/health/readiness`). On failure, redeploy previous image tag and record rollback via `POST /api/v1/platform/releases/{id}/rollback`. Note: Flyway migrations are forward-only and non-destructive; restore database snapshot before rolling back schema-dependent binaries.
