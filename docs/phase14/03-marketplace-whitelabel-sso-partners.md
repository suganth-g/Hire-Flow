# HireFlow Phase 14 — Marketplace, White-Label, Custom Domains, SSO, Partners & Deployment

## 1. Integration Marketplace (`/marketplace`)

10 categories supported: `PRODUCTIVITY`, `COMMUNICATION`, `CALENDAR`, `IDENTITY_AND_SSO`, `HRMS`, `APPLICANT_TRACKING`, `CODING_PLATFORMS`, `DEVELOPER_TOOLS`, `STORAGE`, `ANALYTICS`.

- Seeded catalog items (`google-workspace`, `microsoft-365`, `google-calendar`, `outlook-calendar`, `slack`, `microsoft-teams`, `github`, `gitlab`, `enterprise-hrms`, `aws-s3`) default to `BYO_CREDENTIALS` / `NOT_INSTALLED`.
- **Honest Verification Rule:** Saving credentials sets `PENDING_VERIFICATION` until a live verification probe succeeds (`CONNECTED`). Failed checks record `ERROR` with diagnostics; never fakes a live third-party connection.
- **Workflow Bridge (`POST /api/v1/marketplace/workflows/trigger`):** Integrates connected apps into Phase 9/12 `WorkflowAutomationService` with organization role checks and optional human approval.

## 2. White-Label SaaS & Custom Domains (`/enterprise/whitelabel-sso`)

- **Versioning:** Draft -> Publish -> Archive/Rollback in `white_label_configurations`.
- **Injection Protection:** Enforces strict `#RRGGBB` hex colors, safe `https://` / relative asset URLs, and rejects `<script>`, `javascript:`, `expression(`, `@import`, `{`, `}` across branding strings.
- **Public Login Lookup:** `GET /api/v1/enterprise/branding/public?orgSlug=...&domain=...` returns strictly non-PII UI display fields.
- **Custom Domain Activation:** Performs real JNDI DNS `TXT` lookup for `hireflow-domain-verification=<token>` and port `443` TLS handshake. Domains remain `PENDING_DNS` or `VERIFIED` (inactive) until both DNS and TLS succeed.

## 3. Enterprise SSO (OIDC / SAML 2.0 / Entra ID / Google Workspace)

- Stores `encrypted_client_secret` via AES-256-GCM and validates PEM X.509 certificates (`CertificateFactory.getInstance("X.509")`).
- Requires HTTPS endpoints and verified organization domain before `ACTIVE` / `enforceSso` can be enabled.
- Preserves password fallback until SSO verification succeeds.
- `WhiteLabelAndSsoService` enforces OIDC `state`/`nonce`/`issuer`/`audience` checks and SAML `issuer`/`audience`/signature/certificate checks.

## 4. Partner Ecosystem & Marketplace Admin (`/partners`, `/admin/marketplace`)

- Partner organizations and memberships (`PARTNER_OWNER`, `PARTNER_DEVELOPER`, `PARTNER_ADMIN`) live in `partner_organizations` and `partner_memberships`, isolated from customer `organization_memberships`.
- Platform `ADMIN` approves/suspends developer apps, verifies partners, approves/publishes partner Marketplace submissions, toggles catalog visibility, and monitors ecosystem analytics + `integration_audit_events`.

## 5. Deployment Instructions

1. Ensure Flyway runs `V12__phase14_ecosystem_whitelabel.sql` on PostgreSQL 16.
2. Configure `APP_ECOSYSTEM_ENCRYPTION_KEY` (32+ char secret) alongside `JWT_SECRET` in staging/production secrets.
3. Run backend tests (`mvn test -B`) and frontend checks (`npm run lint && npm test && npm run build`).
4. Keep `app.ecosystem.webhooks.allow-localhost-for-test=false` in all non-test environments.
