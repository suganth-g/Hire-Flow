# HireFlow Phase 13 — Resilience, Interviews, AI Queue, Storage & Localization

## 1. High Availability & Resilience (`ResilienceRegistry`)

Tracks circuit breakers, failure counts, cooldowns, and bounded retries (exponential backoff + jitter) for all 8 critical dependencies:
- `POSTGRESQL` (threshold: 5, cooldown: 10s)
- `REDIS`, `EMAIL_SMTP`, `AI_PROVIDER`, `JUDGE0`, `LIVEKIT`, `OBJECT_STORAGE`, `BACKGROUND_WORKER` (threshold: 3, cooldown: 30s)

API inspection & recovery:
- `GET /api/v1/global/resilience/breakers` (ADMIN)
- `POST /api/v1/global/resilience/breakers/{dependency}/reset` (ADMIN)

Retry safety rules:
- Max attempts capped (`1..5`) to prevent retry storms.
- Idempotency keys enforced on `payment_transactions`, `workflow_executions`, `ai_executions`, and `ai_job_queue`.
- Readiness probe (`/actuator/health/readiness`) and `/api/v1/platform/health` verify real downstream connectivity, never just JVM process liveness.

## 2. Global Interview Infrastructure (WebRTC / LiveKit / WebSockets)

- `LiveKitTokenService.createRoomTokenForRegion(...)` embeds the authorized region claim in room JWTs and returns configured STUN/TURN ICE server URLs (`app.livekit.stun-urls`, `app.livekit.turn-url`).
- `GlobalRegionService.resolveInterviewLiveKitUrl(...)` checks tenant data-residency policy before routing media to another region.
- `WebSocketConfig` restricts origins using `app.cors.allowed-origins` (removed wildcard `*`).
- `InterviewRoomWebSocketHandler` synchronizes per-peer frame writes, drops dead sockets without aborting room broadcasts, handles transport errors safely, and tracks reconnection counts exposed via `GET /api/v1/global/interviews/infrastructure`.
- Recording consent (`recording_consents`) remains mandatory before starting any recording.
- **Note:** Lower cross-region latency is NOT claimed until measured against deployed regional LiveKit SFU nodes.

## 3. Global AI Infrastructure (`GlobalAiQueueService`)

- Persistent prioritized queue table `ai_job_queue` (`CRITICAL=10`, `HIGH=25`, `NORMAL=50`, `LOW=80`).
- **Idempotency:** Duplicate `idempotency_key` submissions return the existing queue record without re-billing tokens.
- **Data Residency:** Enforces `GlobalRegionService.validateRegionAccess(orgId, targetRegion, "AI")` both at enqueue time and before worker execution.
- **Retry & Dead-Letter Recovery:** Exponential backoff (`2^attempts * 15s`, capped at 300s). Exhausted jobs transition to `DEAD_LETTER` and can be safely re-queued via `POST /api/v1/global/ai/queue/{jobId}/requeue`.
- **Human Oversight:** All AI outputs continue to require human review via Phase 12 `ai_approval_records`.

## 4. Global File Storage & CDN Security (`SecureStorageService`)

- Metadata registry (`storage_object_metadata`) stores region, provider, content type, size, SHA-256 checksum, classification, and retention expiry.
- **Path Traversal Guard:** Rejects `..`, leading `/`, and null bytes in object keys.
- **Strict Privacy Classification:** `PRIVATE_CANDIDATE`, `PRIVATE_RESUME`, `PRIVATE_RECORDING`, `PRIVATE_SCORECARD`, and `PRIVATE_EXPORT` always have `cdn_cacheable = false` and return `Cache-Control: private, no-store, no-cache, must-revalidate`.
- **Signed URLs:** `POST /api/v1/global/storage/signed-url` validates tenant ownership and issues short-lived HMAC-SHA256 URLs (30–900s max TTL).
- Only static frontend build assets and explicitly flagged `PUBLIC_ASSET` objects may be served via public CDN.

## 5. Global Localization & Timezone Handling (`LocalizationService`)

- **Supported Locales:** `en-US`, `en-GB`, `es-ES`, `fr-FR`, `de-DE`, `hi-IN`, `ja-JP`.
- **Storage Rule:** All database timestamps are stored strictly in UTC (`TIMESTAMP WITH TIME ZONE`).
- **Display Rule:** Converts at presentation/notification time via `ZoneId` (DST-safe), using explicit user preference (`workspace_settings.timezone`), then organization default (`organizations.default_timezone`), then `UTC`. Never assumes the browser timezone is the user's intended scheduling timezone.
- **Currency & Number Formatting:** Uses `java.text.NumberFormat.getCurrencyInstance(locale)` with explicit ISO-4217 currency code (`USD`, `EUR`, `GBP`, `INR`, `JPY`, etc.) — no hardcoded `$` or date strings.
- **DB Translation Catalog:** `localization_bundles` stores UI and email template overrides with `en-US` fallback.
