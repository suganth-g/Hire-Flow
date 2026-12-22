# HireFlow Phase 14 — OAuth 2.0, Webhooks & API Security Guide

## 1. OAuth 2.0 Authorization Code + PKCE Flow

1. **Register Client (`POST /api/v1/developer/oauth-clients`)**:
   - Exact redirect URIs required (wildcards `*`, fragments `#`, and non-HTTPS non-localhost schemes rejected).
   - `pkceRequired = true` by default; `clientSecret` shown once and hashed via SHA-256.
2. **Authorize (`POST /api/v1/oauth/authorize`)**:
   - Validates user tenant membership, non-suspended app status, `state` (>= 8 chars), exact `redirectUri`, `S256` `codeChallenge`, and allowed client scopes.
   - Records consent in `oauth_consents` and issues a single-use 5-minute authorization code (`oauth_authorization_codes`).
3. **Token Exchange (`POST /api/oauth/token`)**:
   - `grantType = authorization_code`: verifies `clientId`, `clientSecret`, `redirectUri`, `S256` PKCE `codeVerifier`, and single-use code (code replay revokes active session tokens).
   - `grantType = refresh_token`: rotates refresh token on every exchange. **Reuse of an already-rotated refresh token revokes the entire client/user/organization token family.**
4. **Revocation (`POST /api/oauth/revoke`)**: Revokes refresh or access tokens (`jti`) immediately.

## 2. Webhook Ecosystem (`webhook_endpoints`, `webhook_subscriptions`, `webhook_deliveries`)

### Supported Events
`organization.created`, `user.invited`, `job.created`, `job.updated`, `candidate.registered`, `application.submitted`, `application.stage_changed`, `interview.scheduled`, `interview.completed`, `assessment.completed`, `subscription.updated`.

### SSRF & DNS-Rebinding Protections
- HTTPS required (`http://` and embedded `user:pass@` blocked).
- Blocks `localhost`, `127.0.0.0/8`, `::1`, `.local`, `.internal`, `169.254.0.0/16`, `metadata.google.internal`, RFC1918 (`10/8`, `172.16/12`, `192.168/16`), CGNAT (`100.64/10`), and IPv6 ULA (`fc00::/7`).
- DNS resolution is checked **both** at registration and **again immediately before each outbound HTTP delivery** to mitigate DNS rebinding.

### Signature & Replay Verification
Every delivery includes:
- `X-HireFlow-Signature: t=<epoch_seconds>,v1=<hmac_sha256_hex>` over `<epoch>.<raw_body>` using the AES-256-GCM encrypted signing secret.
- `X-HireFlow-Event-ID` (unique idempotency ID) and `X-HireFlow-Event-Type`.
- Consumers and SDKs reject timestamps older than 300 seconds and compare `v1` using constant-time comparison.
- Retries use exponential backoff (`2^attempt * 30s`, capped at 900s) up to `maxAttempts`, transitioning to `DEAD_LETTER`, with authorized replay via `POST /api/v1/developer/webhooks/deliveries/{deliveryId}/replay`.
