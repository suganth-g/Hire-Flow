# HireFlow — Subscriptions, Onboarding, Support & Privacy Operations Guide

## 1. SaaS Subscription & Billing Lifecycle

- **Seeded Tiers**: `FREE` (\$0), `STARTER` (\$49/mo), `PROFESSIONAL` (\$199/mo), `ENTERPRISE` (\$699/mo) configured in `subscription_plans`.
- **Quotas Enforced & Tracked**: Recruiter seats (`max_users`), active jobs (`max_jobs`), candidate records (`max_candidates`), monthly interviews, coding assessments, AI calls, storage MB (`usage_records`).
- **Trials & Grace Periods**: Free trial (`TRIALING`) can be started once per organization (`POST /api/v1/subscriptions/trial`). Failed payments via verified webhook `invoice.payment_failed` transition status to `PAST_DUE` and assign `grace_period_ends_at`.
- **Webhook Setup (Stripe-compatible)**:
  1. Point Stripe webhook endpoint to `https://<your-domain>/api/v1/billing/webhooks`.
  2. Subscribe to `checkout.session.completed`, `invoice.payment_succeeded`, and `invoice.payment_failed`.
  3. Set `STRIPE_SECRET_KEY` and `STRIPE_WEBHOOK_SECRET` in environment configuration. Replay attempts with the same event ID return `duplicate: true` cleanly.

## 2. Enterprise Organization Onboarding (`/onboarding`)

1. Sign up as a Recruiter/Admin and open **Org Onboarding**.
2. Register your organization workspace (`POST /api/v1/onboarding/register-organization`), receiving `ORG_ADMIN` membership.
3. Work through the automated 8-step readiness checklist (Verify Email, Org Profile, Plan Selection, Company Settings, Invite Team, First Job, Interview Stages).
4. Invite recruiters/interviewers (`POST /api/v1/onboarding/invitations`); invitees accept using matching email authentication.

## 3. Customer Support Platform (`/support`)

- Categories: `TECHNICAL`, `BILLING`, `ACCOUNT_ACCESS`, `INTERVIEWS`, `ASSESSMENTS`, `PRIVACY`, `OTHER`.
- Status flow: `OPEN` -> `IN_PROGRESS` / `WAITING_FOR_CUSTOMER` / `ESCALATED` -> `RESOLVED` -> `CLOSED`.
- **Security**: Organization members only view their own organization's tickets. `internalNote=true` replies are restricted to `ADMIN` / `SUPPORT_AGENT` roles and stripped from customer responses. Attachments enforce allowed extensions (`.pdf,.png,.jpg,.jpeg,.txt,.log,.csv`), 5MB max, UUID names, and authenticated per-ticket download authorization.

## 4. Privacy & Data Governance (`/privacy`)

- **Consent Tracking**: Timestamped acceptance/withdrawal across Terms, Privacy Policy, Data Processing, Interview Recording, and AI Assistance.
- **Data Exports**: Users export JSON/CSV snapshots strictly scoped to their own user ID (`download` rejects cross-user IDOR attempts with HTTP `403`).
- **Verified Account Deletion**: Requires `"DELETE MY ACCOUNT"` confirmation phrase + current password verification. Executes account disablement and PII anonymization while preserving statutory invoices and audit logs when legal hold / tax retention applies.

## 5. Troubleshooting Common Issues

- **`401 Unauthorized` on API calls**: Verify `Authorization: Bearer <jwt>` is sent and clock skew / `JWT_SECRET` matches across instances.
- **`GATEWAY_NOT_CONFIGURED` during paid upgrade**: Configure `STRIPE_SECRET_KEY` and `STRIPE_WEBHOOK_SECRET` and restart backend.
- **`Flyway validate` mismatch after schema pull**: Ensure PostgreSQL instance matches latest `backend/src/main/resources/db/migration/V1..V9`.
