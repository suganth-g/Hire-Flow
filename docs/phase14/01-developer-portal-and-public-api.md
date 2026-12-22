# HireFlow Phase 14 — Developer Portal, Public API v2 & SDK Guide

## 1. Developer Portal (`/developer`)

- **Profile & Sandbox:** `GET/POST /api/v1/developer/profile` registers a developer account with sandbox enabled (`hf_sbx_...` API keys).
- **Application Lifecycle:** `DRAFT` → `PENDING_REVIEW` → `APPROVED` / `REJECTED` / `SUSPENDED` / `ARCHIVED`.
- **Credential Security:** API keys (`api_keys`, extending Phase 9) and OAuth secrets are shown **once** on creation and stored exclusively as SHA-256 hashes.

## 2. Public REST API v2 (`/api/public/v2`)

Every request to `/api/public/v2/**` (except `/meta/openapi`) is authenticated by `PublicApiAuthFilter`:
- **Option A — Scoped API Key:** `X-API-Key: hf_sbx_...` or `hf_live_...`
- **Option B — OAuth 2.0 Bearer Token:** `Authorization: Bearer <oauth_access_token>` (`token_type = oauth_access`, validated non-revoked in `oauth_tokens`)
- **Strict Scope Isolation:** Regular user session JWTs are rejected (`401`) on `/api/public/v2/**`; every endpoint enforces its exact scope (`403` if absent).

### Official Scopes
`jobs:read`, `jobs:write`, `candidates:read`, `candidates:write`, `applications:read`, `interviews:read`, `interviews:write`, `assessments:read`, `reports:read`, `workflows:read`, `notifications:read`.

### Implemented Endpoints

| Method | Path | Required Scope | Features |
| --- | --- | --- | --- |
| `GET` | `/api/public/v2/meta/openapi` | Public | Live OpenAPI 3.0.3 catalog |
| `GET` | `/api/public/v2/organizations/current` | `jobs:read` | Tenant organization details |
| `GET` | `/api/public/v2/users` | `candidates:read` | Paginated org members |
| `GET` | `/api/public/v2/jobs` | `jobs:read` | `status`, `search`, `sort`, `page`, `size` |
| `POST` | `/api/public/v2/jobs` | `jobs:write` | Create job in tenant org |
| `GET` | `/api/public/v2/candidates` | `candidates:read` | Paginated org candidates |
| `GET` | `/api/public/v2/applications` | `applications:read` | `stage` filter, pagination |
| `GET` | `/api/public/v2/interviews` | `interviews:read` | Org-scoped interview schedule |
| `POST` | `/api/public/v2/interviews` | `interviews:write` | Schedule org interview |
| `GET` | `/api/public/v2/assessments` | `assessments:read` | Published assessments |
| `GET` | `/api/public/v2/workflows` | `workflows:read` | Tenant workflow rules |
| `GET` | `/api/public/v2/reports/summary` | `reports:read` | Real tenant counts |
| `GET` | `/api/public/v2/notifications` | `notifications:read` | Org notifications |

### Versioning, Rate Limits & Error Standard
- Emits `X-API-Version: 2026-12`, `X-Correlation-ID`, `X-RateLimit-Limit`, and `Retry-After: 60` on `429`.
- Standard error envelope: `{"success":false,"errorCode":"...","message":"..."}`.
- Deprecation policy: future deprecated API versions emit `Deprecation` and `Sunset` headers at least 90 days prior to removal.

## 3. Official SDK Foundations (`sdks/`)

- **TypeScript / JS:** [hireflowClient.ts](../../sdks/typescript/hireflowClient.ts) (`HireFlowClient`, async generator `paginate`, `verifyWebhookSignature`)
- **Java 17:** [HireFlowSdkClient.java](../../sdks/java/HireFlowSdkClient.java) (standard `java.net.http.HttpClient`, HMAC verifier)
- **Python 3:** [hireflow_sdk.py](../../sdks/python/hireflow_sdk.py) (`HireFlowClient`, `paginate`, `verify_webhook_signature`)

> SDKs are local foundation packages (`v2.0.0-alpha`) and are **not** published to npm, Maven Central, or PyPI without authorization.
