-- Phase 11: Production Launch, SaaS Billing, Onboarding, Support, Monitoring, Incidents, Privacy & Releases

-- 1. Seed additional operational/enterprise roles safely (preserving existing roles)
INSERT INTO roles (name, description)
SELECT 'ORG_ADMIN', 'Organization administrator managing company settings, team, billing, and hiring'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'ORG_ADMIN');

INSERT INTO roles (name, description)
SELECT 'HIRING_MANAGER', 'Hiring manager reviewing candidates, interviews, and hiring decisions'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'HIRING_MANAGER');

INSERT INTO roles (name, description)
SELECT 'SUPPORT_AGENT', 'Customer support specialist handling customer tickets with scoped access'
WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'SUPPORT_AGENT');

-- 2. Extend organization_subscriptions table (created in V7)
ALTER TABLE organization_subscriptions ADD COLUMN plan_code VARCHAR(50) DEFAULT 'STARTER';
ALTER TABLE organization_subscriptions ADD COLUMN billing_cycle VARCHAR(20) DEFAULT 'MONTHLY';
ALTER TABLE organization_subscriptions ADD COLUMN trial_ends_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE organization_subscriptions ADD COLUMN current_period_start TIMESTAMP WITH TIME ZONE;
ALTER TABLE organization_subscriptions ADD COLUMN current_period_end TIMESTAMP WITH TIME ZONE;
ALTER TABLE organization_subscriptions ADD COLUMN grace_period_ends_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE organization_subscriptions ADD COLUMN cancel_at_period_end BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE organization_subscriptions ADD COLUMN max_candidates INT NOT NULL DEFAULT 250;
ALTER TABLE organization_subscriptions ADD COLUMN max_interviews_per_month INT NOT NULL DEFAULT 50;
ALTER TABLE organization_subscriptions ADD COLUMN max_assessments INT NOT NULL DEFAULT 25;
ALTER TABLE organization_subscriptions ADD COLUMN max_ai_calls INT NOT NULL DEFAULT 100;
ALTER TABLE organization_subscriptions ADD COLUMN max_storage_mb INT NOT NULL DEFAULT 2048;
ALTER TABLE organization_subscriptions ADD COLUMN gateway_customer_id VARCHAR(150);
ALTER TABLE organization_subscriptions ADD COLUMN gateway_subscription_id VARCHAR(150);
ALTER TABLE organization_subscriptions ADD COLUMN created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;

UPDATE organization_subscriptions
SET plan_code = 'ENTERPRISE',
    billing_cycle = 'ANNUAL',
    max_candidates = 50000,
    max_interviews_per_month = 2000,
    max_assessments = 500,
    max_ai_calls = 10000,
    max_storage_mb = 102400,
    current_period_start = CURRENT_TIMESTAMP,
    current_period_end = '2027-12-31T23:59:59Z'
WHERE organization_id = 1;

-- 3. Subscription Plans Catalog
CREATE TABLE subscription_plans (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    monthly_price_cents INT NOT NULL DEFAULT 0,
    annual_price_cents INT NOT NULL DEFAULT 0,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    max_users INT NOT NULL DEFAULT 5,
    max_jobs INT NOT NULL DEFAULT 3,
    max_candidates INT NOT NULL DEFAULT 100,
    max_interviews_per_month INT NOT NULL DEFAULT 15,
    max_assessments INT NOT NULL DEFAULT 10,
    max_ai_calls INT NOT NULL DEFAULT 25,
    max_storage_mb INT NOT NULL DEFAULT 512,
    features TEXT NOT NULL,
    trial_days INT NOT NULL DEFAULT 14,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO subscription_plans (
    code, name, description, monthly_price_cents, annual_price_cents, currency,
    max_users, max_jobs, max_candidates, max_interviews_per_month, max_assessments, max_ai_calls, max_storage_mb,
    features, trial_days, active
) VALUES
('FREE', 'Free', 'Essential evaluation workspace for small teams getting started', 0, 0, 'USD',
 3, 2, 50, 10, 5, 10, 256, 'Core assessments,Basic interviews,Community support', 0, TRUE),
('STARTER', 'Starter', 'Growing hiring teams running structured technical assessments', 4900, 49000, 'USD',
 10, 10, 500, 60, 30, 150, 2048, 'Monaco coding workspace,Scheduled interviews,Standard analytics,Email support', 14, TRUE),
('PROFESSIONAL', 'Professional', 'Full-scale recruitment SaaS with live WebRTC and AI intelligence', 19900, 199000, 'USD',
 50, 50, 5000, 400, 150, 1500, 20480, 'WebRTC rooms,AI interview summaries,Skill gap analytics,Priority support,Custom workflows', 14, TRUE),
('ENTERPRISE', 'Enterprise', 'Dedicated multi-team governance, SLA monitoring, and unlimited scale', 69900, 699000, 'USD',
 500, 250, 50000, 5000, 1000, 20000, 102400, 'Dedicated SLA,Data retention governance,Signed webhooks,API keys,24/7 escalated support', 30, TRUE);

-- 4. Payment Transactions & Invoices
CREATE TABLE payment_transactions (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    subscription_id BIGINT REFERENCES organization_subscriptions(id) ON DELETE SET NULL,
    plan_code VARCHAR(50) NOT NULL,
    amount_cents INT NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    provider VARCHAR(40) NOT NULL DEFAULT 'STRIPE',
    provider_payment_id VARCHAR(255),
    idempotency_key VARCHAR(150) NOT NULL UNIQUE,
    webhook_event_id VARCHAR(150) UNIQUE,
    failure_reason VARCHAR(500),
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_payment_tx_org ON payment_transactions(organization_id);

CREATE TABLE invoices (
    id BIGSERIAL PRIMARY KEY,
    invoice_number VARCHAR(60) NOT NULL UNIQUE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    subscription_id BIGINT REFERENCES organization_subscriptions(id) ON DELETE SET NULL,
    transaction_id BIGINT REFERENCES payment_transactions(id) ON DELETE SET NULL,
    plan_code VARCHAR(50) NOT NULL,
    amount_cents INT NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    period_start TIMESTAMP WITH TIME ZONE,
    period_end TIMESTAMP WITH TIME ZONE,
    due_at TIMESTAMP WITH TIME ZONE,
    paid_at TIMESTAMP WITH TIME ZONE,
    line_items TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_invoices_org ON invoices(organization_id);

-- 5. Usage Records per Organization & Period
CREATE TABLE usage_records (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    period_month VARCHAR(10) NOT NULL,
    active_jobs INT NOT NULL DEFAULT 0,
    recruiter_seats INT NOT NULL DEFAULT 0,
    candidate_records INT NOT NULL DEFAULT 0,
    monthly_interviews INT NOT NULL DEFAULT 0,
    coding_assessments INT NOT NULL DEFAULT 0,
    ai_calls INT NOT NULL DEFAULT 0,
    storage_mb INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (organization_id, period_month)
);

-- 6. Enterprise Onboarding & Team Invitations
CREATE TABLE organization_onboardings (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL UNIQUE REFERENCES organizations(id) ON DELETE CASCADE,
    company_size VARCHAR(50),
    timezone VARCHAR(80) NOT NULL DEFAULT 'UTC',
    stages_config TEXT NOT NULL DEFAULT 'APPLIED,SCREENING,ASSESSMENT,INTERVIEW,OFFER,HIRED',
    completed_steps TEXT NOT NULL DEFAULT '',
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO organization_onboardings (organization_id, company_size, timezone, completed_steps, completed, completed_at)
VALUES (1, '201-500', 'UTC', 'REGISTER_ORG,VERIFY_EMAIL,ORG_PROFILE,SELECT_PLAN,COMPANY_SETTINGS,INVITE_RECRUITERS,CREATE_FIRST_JOB,CONFIGURE_STAGES', TRUE, CURRENT_TIMESTAMP);

CREATE TABLE team_invitations (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    email VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL DEFAULT 'RECRUITER',
    token VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    invited_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    accepted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_team_invitations_org ON team_invitations(organization_id);

-- 7. Customer Support Platform (extending support_tickets from V8)
ALTER TABLE support_tickets ADD COLUMN ticket_number VARCHAR(40);
ALTER TABLE support_tickets ADD COLUMN category VARCHAR(60) NOT NULL DEFAULT 'TECHNICAL';
ALTER TABLE support_tickets ADD COLUMN assigned_to BIGINT REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE support_tickets ADD COLUMN resolved_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE support_tickets ADD COLUMN closed_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE support_tickets ADD COLUMN updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;

CREATE TABLE support_messages (
    id BIGSERIAL PRIMARY KEY,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    sender_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    sender_email VARCHAR(255) NOT NULL,
    message_body TEXT NOT NULL,
    is_internal_note BOOLEAN NOT NULL DEFAULT FALSE,
    attachment_name VARCHAR(255),
    attachment_url VARCHAR(500),
    attachment_size_bytes BIGINT DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_support_messages_ticket ON support_messages(ticket_id);

-- 8. Platform Monitoring, Health Records & Incident Management
CREATE TABLE platform_incidents (
    id BIGSERIAL PRIMARY KEY,
    incident_key VARCHAR(40) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    severity VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(30) NOT NULL DEFAULT 'INVESTIGATING',
    owner_email VARCHAR(255),
    customer_impact TEXT,
    recovery_actions TEXT,
    post_incident_report TEXT,
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_by VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE incident_events (
    id BIGSERIAL PRIMARY KEY,
    incident_id BIGINT NOT NULL REFERENCES platform_incidents(id) ON DELETE CASCADE,
    actor_email VARCHAR(255) NOT NULL,
    event_type VARCHAR(60) NOT NULL,
    notes TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_incident_events_incident ON incident_events(incident_id);

CREATE TABLE service_health_records (
    id BIGSERIAL PRIMARY KEY,
    service_name VARCHAR(80) NOT NULL,
    status VARCHAR(30) NOT NULL,
    latency_ms BIGINT NOT NULL DEFAULT 0,
    details VARCHAR(500),
    checked_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_service_health_checked ON service_health_records(checked_at);

-- 9. Privacy & Data Governance
CREATE TABLE consent_records (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    organization_id BIGINT REFERENCES organizations(id) ON DELETE SET NULL,
    consent_type VARCHAR(60) NOT NULL,
    policy_version VARCHAR(40) NOT NULL DEFAULT '2026.1',
    accepted BOOLEAN NOT NULL,
    ip_address VARCHAR(80),
    user_agent VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_consent_records_user ON consent_records(user_id);

CREATE TABLE data_export_requests (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    organization_id BIGINT REFERENCES organizations(id) ON DELETE SET NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    export_format VARCHAR(20) NOT NULL DEFAULT 'JSON',
    payload_snapshot TEXT,
    requested_by_email VARCHAR(255) NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_data_export_user ON data_export_requests(user_id);

CREATE TABLE data_deletion_requests (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    organization_id BIGINT REFERENCES organizations(id) ON DELETE SET NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING_CONFIRMATION',
    confirmation_phrase VARCHAR(100),
    reason TEXT,
    legal_retention_note TEXT,
    approved_by_email VARCHAR(255),
    executed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE organization_retention_settings (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL UNIQUE REFERENCES organizations(id) ON DELETE CASCADE,
    candidate_retention_days INT NOT NULL DEFAULT 365,
    recording_retention_days INT NOT NULL DEFAULT 90,
    audit_log_retention_days INT NOT NULL DEFAULT 2555,
    legal_hold_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO organization_retention_settings (organization_id, candidate_retention_days, recording_retention_days, audit_log_retention_days, legal_hold_enabled)
VALUES (1, 365, 90, 2555, FALSE);

-- 10. Release & Deployment History
CREATE TABLE release_records (
    id BIGSERIAL PRIMARY KEY,
    version VARCHAR(50) NOT NULL,
    environment VARCHAR(40) NOT NULL,
    git_sha VARCHAR(80),
    status VARCHAR(30) NOT NULL DEFAULT 'DEPLOYED',
    smoke_test_passed BOOLEAN NOT NULL DEFAULT TRUE,
    notes TEXT,
    deployed_by VARCHAR(255) NOT NULL,
    deployed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO release_records (version, environment, git_sha, status, smoke_test_passed, notes, deployed_by)
VALUES ('1.11.0', 'production', '9f568af', 'READY', TRUE, 'Phase 11 initial enterprise operations schema migration', 'flyway-migration');
