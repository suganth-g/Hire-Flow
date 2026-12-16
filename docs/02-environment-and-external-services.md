# HireFlow — Environment Variables & External Service Integrations

Never commit real `.env` files, passwords, API keys, or webhook secrets into Git. Copy [.env.example](../.env.example) as your starting template.

## 1. Core Application Environment Variables

| Variable | Example / Default | Required In Prod | Purpose |
| --- | --- | --- | --- |
| `SPRING_PROFILES_ACTIVE` | `prod` | Yes | Activates `application-prod.yml` (disables Swagger, sets Hikari pool). |
| `SPRING_DATASOURCE_URL` | `jdbc:postgresql://postgres:5432/hireflow` | Yes | PostgreSQL JDBC connection URL. |
| `POSTGRES_USER` | `hireflow` | Yes | Database username. |
| `POSTGRES_PASSWORD` | `<strong-secret>` | Yes | Database password (injected via secret manager). |
| `JWT_SECRET` | `<32+-char-random-secret>` | Yes | HMAC signing secret for JWT access tokens. |
| `CORS_ALLOWED_ORIGINS` | `https://app.hireflow.example.com` | Yes | Comma-separated allowed browser origins. |
| `VITE_API_BASE_URL` | `/api/v1` | Yes (build arg) | Frontend Axios base URL (`/api/v1` behind Nginx proxy). |

## 2. Optional External Service Configuration

| Service | Config Keys | Fallback Behavior When Unconfigured |
| --- | --- | --- |
| **Redis** | `APP_REDIS_ENABLED`, `SPRING_DATA_REDIS_HOST`, `SPRING_DATA_REDIS_PORT` | Reported as `NOT_CONFIGURED` in monitoring; rate limiting uses in-memory sliding windows. |
| **Judge0 Code Execution** | `APP_JUDGE0_ENABLED`, `APP_JUDGE0_URL` | Never executes user code inside JVM. Uses deterministic mock verification when disabled; fails closed (`RUNTIME_ERROR`) + circuit breaker if enabled worker is unreachable. |
| **AI / LLM Provider** | `AI_API_KEY`, `APP_AI_MODEL`, `APP_AI_ENDPOINT`, `APP_AI_TIMEOUT_MS` | Uses safe metadata fallback summary; all AI responses remain decision-support only (`aiGenerated=true`) requiring human oversight. |
| **LiveKit WebRTC** | `APP_LIVEKIT_ENABLED`, `APP_LIVEKIT_URL`, `APP_LIVEKIT_API_KEY`, `APP_LIVEKIT_API_SECRET` | Issues signed room tokens when enabled; room UI falls back gracefully if camera/mic permissions unavailable. |
| **Payment Gateway (Stripe)** | `APP_BILLING_PROVIDER`, `STRIPE_SECRET_KEY`, `STRIPE_WEBHOOK_SECRET` | Never activates paid plans from client requests. Unconfigured state returns `GATEWAY_NOT_CONFIGURED`. Webhooks verify `Stripe-Signature` HMAC-SHA256 (`t=...,v1=...`) and reject replays via `webhook_event_id`. |
| **Email / SMTP** | `APP_MAIL_ENABLED`, `SMTP_HOST`, `SMTP_PORT`, `MAIL_FROM` | Reported as `NOT_CONFIGURED`; notifications remain persisted in PostgreSQL `notifications` table. |
| **Object Storage** | `STORAGE_PROVIDER` (`LOCAL` / `S3`), `UPLOAD_DIR`, `S3_BUCKET`, `S3_REGION`, `S3_ENDPOINT` | Stores validated avatars, resumes, and ticket attachments under normalized `UPLOAD_DIR` with extension and traversal protection. |
