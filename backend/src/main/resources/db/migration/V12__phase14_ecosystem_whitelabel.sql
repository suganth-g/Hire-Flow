-- Phase 14: Enterprise Ecosystem, Developer Platform, Public API, OAuth 2.0,
-- Webhook SSRF/Delivery, Integration Marketplace, White-Label SaaS, Enterprise SSO,
-- Partner Ecosystem & Marketplace Analytics.
-- Strictly additive; reuses existing Phase 9 api_keys and webhook_endpoints tables.

-- =====================================================================
-- 1. EXTEND EXISTING PHASE 9 TABLES (api_keys, webhook_endpoints)
-- =====================================================================
ALTER TABLE api_keys ADD COLUMN developer_app_id BIGINT;
ALTER TABLE api_keys ADD COLUMN created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE api_keys ADD COLUMN last_used_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE api_keys ADD COLUMN expires_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE api_keys ADD COLUMN rate_limit_per_minute INT NOT NULL DEFAULT 120;

CREATE INDEX idx_api_keys_org_revoked ON api_keys(organization_id, revoked);
CREATE INDEX idx_api_keys_hash ON api_keys(key_hash);

ALTER TABLE webhook_endpoints ADD COLUMN developer_app_id BIGINT;
ALTER TABLE webhook_endpoints ADD COLUMN description VARCHAR(255);
ALTER TABLE webhook_endpoints ADD COLUMN secret_hint VARCHAR(24);
ALTER TABLE webhook_endpoints ADD COLUMN failure_count INT NOT NULL DEFAULT 0;
ALTER TABLE webhook_endpoints ADD COLUMN last_delivery_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE webhook_endpoints ADD COLUMN last_status_code INT;
ALTER TABLE webhook_endpoints ADD COLUMN updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP;

CREATE INDEX idx_webhook_endpoints_org_enabled ON webhook_endpoints(organization_id, enabled);

-- =====================================================================
-- 2. DEVELOPER PORTAL & APPLICATION LIFECYCLE
-- =====================================================================
CREATE TABLE developer_accounts (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE REFERENCES users(id) ON DELETE CASCADE,
    organization_id BIGINT REFERENCES organizations(id) ON DELETE SET NULL,
    display_name VARCHAR(150) NOT NULL,
    company_name VARCHAR(150),
    website VARCHAR(255),
    contact_email VARCHAR(255) NOT NULL,
    bio TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    sandbox_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE developer_applications (
    id BIGSERIAL PRIMARY KEY,
    developer_account_id BIGINT NOT NULL REFERENCES developer_accounts(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    slug VARCHAR(150) NOT NULL UNIQUE,
    description TEXT,
    app_type VARCHAR(30) NOT NULL DEFAULT 'OAUTH',
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    scopes VARCHAR(500) NOT NULL DEFAULT 'jobs:read,candidates:read',
    homepage_url VARCHAR(500),
    webhook_url VARCHAR(500),
    review_notes TEXT,
    reviewed_by_email VARCHAR(255),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_dev_apps_org_status ON developer_applications(organization_id, status);
CREATE INDEX idx_dev_apps_account ON developer_applications(developer_account_id);

-- =====================================================================
-- 3. OAUTH 2.0 CLIENTS, PKCE AUTH CODES, CONSENTS & TOKENS
-- =====================================================================
CREATE TABLE oauth_clients (
    id BIGSERIAL PRIMARY KEY,
    developer_app_id BIGINT NOT NULL REFERENCES developer_applications(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    client_id VARCHAR(120) NOT NULL UNIQUE,
    client_secret_hash VARCHAR(255) NOT NULL,
    client_secret_prefix VARCHAR(20) NOT NULL,
    client_name VARCHAR(150) NOT NULL,
    redirect_uris VARCHAR(1000) NOT NULL,
    allowed_scopes VARCHAR(500) NOT NULL DEFAULT 'jobs:read,candidates:read',
    grant_types VARCHAR(200) NOT NULL DEFAULT 'authorization_code,refresh_token',
    pkce_required BOOLEAN NOT NULL DEFAULT TRUE,
    access_token_ttl_seconds INT NOT NULL DEFAULT 900,
    refresh_token_ttl_seconds INT NOT NULL DEFAULT 604800,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_oauth_clients_org ON oauth_clients(organization_id);

CREATE TABLE oauth_authorization_codes (
    id BIGSERIAL PRIMARY KEY,
    client_id VARCHAR(120) NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    code_hash VARCHAR(128) NOT NULL UNIQUE,
    redirect_uri VARCHAR(500) NOT NULL,
    scopes VARCHAR(500) NOT NULL,
    state_value VARCHAR(255),
    code_challenge VARCHAR(255),
    code_challenge_method VARCHAR(20) DEFAULT 'S256',
    used BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_oauth_codes_expires ON oauth_authorization_codes(expires_at);

CREATE TABLE oauth_consents (
    id BIGSERIAL PRIMARY KEY,
    client_id VARCHAR(120) NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    granted_scopes VARCHAR(500) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    granted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (client_id, user_id, organization_id)
);

CREATE TABLE oauth_tokens (
    id BIGSERIAL PRIMARY KEY,
    client_id VARCHAR(120) NOT NULL,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    access_token_jti VARCHAR(128) NOT NULL UNIQUE,
    refresh_token_hash VARCHAR(128) NOT NULL UNIQUE,
    scopes VARCHAR(500) NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    refresh_expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    replaced_by_hash VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_oauth_tokens_client_org ON oauth_tokens(client_id, organization_id);

-- =====================================================================
-- 4. PUBLIC API USAGE ANALYTICS & ERROR HISTORY
-- =====================================================================
CREATE TABLE api_usage_records (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT REFERENCES organizations(id) ON DELETE SET NULL,
    api_key_id BIGINT,
    oauth_client_id VARCHAR(120),
    developer_app_id BIGINT,
    api_version VARCHAR(20) NOT NULL DEFAULT 'v2',
    http_method VARCHAR(12) NOT NULL,
    endpoint_path VARCHAR(255) NOT NULL,
    status_code INT NOT NULL,
    latency_ms BIGINT NOT NULL DEFAULT 0,
    correlation_id VARCHAR(80),
    scopes_used VARCHAR(255),
    error_code VARCHAR(80),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_api_usage_org_created ON api_usage_records(organization_id, created_at);
CREATE INDEX idx_api_usage_status ON api_usage_records(status_code, created_at);

-- =====================================================================
-- 5. WEBHOOK SUBSCRIPTIONS & RELIABLE DELIVERY LOGS
-- =====================================================================
CREATE TABLE webhook_subscriptions (
    id BIGSERIAL PRIMARY KEY,
    webhook_endpoint_id BIGINT NOT NULL REFERENCES webhook_endpoints(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    event_type VARCHAR(100) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (webhook_endpoint_id, event_type)
);

CREATE TABLE webhook_deliveries (
    id BIGSERIAL PRIMARY KEY,
    webhook_endpoint_id BIGINT NOT NULL REFERENCES webhook_endpoints(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    event_type VARCHAR(100) NOT NULL,
    event_id VARCHAR(120) NOT NULL UNIQUE,
    payload_json TEXT NOT NULL,
    signature_header VARCHAR(255),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 4,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    response_status INT,
    response_excerpt VARCHAR(500),
    error_message TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    delivered_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_webhook_deliveries_org_status ON webhook_deliveries(organization_id, status, created_at);
CREATE INDEX idx_webhook_deliveries_endpoint ON webhook_deliveries(webhook_endpoint_id, created_at);

-- =====================================================================
-- 6. INTEGRATION MARKETPLACE CATALOG & TENANT INSTALLATIONS
-- =====================================================================
CREATE TABLE integration_catalog_items (
    id BIGSERIAL PRIMARY KEY,
    integration_key VARCHAR(80) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    category VARCHAR(60) NOT NULL,
    description TEXT NOT NULL,
    logo_url VARCHAR(500),
    supported_features VARCHAR(500) NOT NULL,
    required_scopes VARCHAR(500) NOT NULL,
    auth_type VARCHAR(40) NOT NULL DEFAULT 'OAUTH2',
    setup_instructions TEXT NOT NULL,
    provider_status VARCHAR(40) NOT NULL DEFAULT 'BYO_CREDENTIALS',
    partner_org_id BIGINT,
    version VARCHAR(30) NOT NULL DEFAULT '1.0.0',
    published BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO integration_catalog_items (
    integration_key, name, category, description, supported_features, required_scopes, auth_type, setup_instructions, provider_status, version, published
) VALUES
('google-workspace', 'Google Workspace', 'PRODUCTIVITY', 'Connect Google Workspace identity and directory metadata with verified OAuth credentials.', 'SSO Sign-In,User Directory Sync', 'openid,email,profile', 'OAUTH2', 'Register a Google Cloud OAuth 2.0 Client ID with HireFlow callback URL and provide verified client credentials.', 'BYO_CREDENTIALS', '1.0.0', TRUE),
('microsoft-365', 'Microsoft 365 & Entra ID', 'IDENTITY_AND_SSO', 'Enterprise Entra ID OIDC/SAML sign-in and Microsoft 365 organization integration.', 'OIDC SSO,SAML 2.0,Role Mapping', 'openid,profile,email', 'OIDC', 'Create an App Registration in Microsoft Entra ID, verify your organization domain, and supply Tenant ID & Client ID.', 'BYO_CREDENTIALS', '1.0.0', TRUE),
('google-calendar', 'Google Calendar', 'CALENDAR', 'Dispatch approved interview calendar invitations when interviews are scheduled.', 'Interview Calendar Invites,Schedule Updates', 'interviews:read,interviews:write', 'OAUTH2', 'Connect Google Calendar API credentials with calendar.events scope and test connectivity before enabling automation.', 'BYO_CREDENTIALS', '1.0.0', TRUE),
('outlook-calendar', 'Outlook Calendar', 'CALENDAR', 'Create and update Microsoft Outlook interview events via verified Microsoft Graph credentials.', 'Interview Calendar Invites,Room Links', 'interviews:read,interviews:write', 'OAUTH2', 'Configure Microsoft Graph Calendars.ReadWrite permissions in Entra ID and verify connection.', 'BYO_CREDENTIALS', '1.0.0', TRUE),
('slack', 'Slack', 'COMMUNICATION', 'Deliver stage-change and interview alerts to authorized Slack channels via Incoming Webhooks or Bot Token.', 'Stage Notifications,Interview Reminders', 'applications:read,interviews:read', 'WEBHOOK', 'Create a Slack App incoming webhook (https://hooks.slack.com/...) and verify a test notification.', 'BYO_CREDENTIALS', '1.0.0', TRUE),
('microsoft-teams', 'Microsoft Teams', 'COMMUNICATION', 'Post approved recruitment pipeline alerts to Microsoft Teams channels.', 'Channel Alerts,Interview Notifications', 'applications:read,interviews:read', 'WEBHOOK', 'Configure a Teams channel workflow webhook URL (HTTPS) and test connectivity.', 'BYO_CREDENTIALS', '1.0.0', TRUE),
('github', 'GitHub', 'CODING_PLATFORMS', 'Link developer profiles, candidate repositories, and pull-request engineering workflows.', 'Repository Links,Developer Identity', 'candidates:read,assessments:read', 'OAUTH2', 'Create a GitHub OAuth App or fine-grained token and verify organization access.', 'BYO_CREDENTIALS', '1.0.0', TRUE),
('gitlab', 'GitLab', 'DEVELOPER_TOOLS', 'Connect GitLab repositories and CI pipelines for engineering assessment workflows.', 'Repo Sync,Webhook Events', 'assessments:read,jobs:read', 'OAUTH2', 'Register a GitLab application with read_api scope and verify authorization.', 'BYO_CREDENTIALS', '1.0.0', TRUE),
('enterprise-hrms', 'Enterprise HRMS Sync', 'HRMS', 'Sync hired candidates and employee onboarding payloads with external HRMS via signed webhooks.', 'Hire Export,Onboarding Trigger', 'candidates:read,applications:read', 'WEBHOOK', 'Provide your HTTPS HRMS ingestion endpoint and shared HMAC signing secret.', 'BYO_CREDENTIALS', '1.0.0', TRUE),
('aws-s3', 'Amazon S3 Private Storage', 'STORAGE', 'Configure tenant-scoped encrypted S3 bucket archival for private resumes and recordings.', 'Private Resume Storage,Recording Archival', 'reports:read', 'API_KEY', 'Configure IAM credentials or S3 bucket policy with SSE-KMS encryption and run storage probe.', 'BYO_CREDENTIALS', '1.0.0', TRUE);

CREATE TABLE integration_installations (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    catalog_item_id BIGINT NOT NULL REFERENCES integration_catalog_items(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_VERIFICATION',
    encrypted_config TEXT,
    config_summary VARCHAR(500),
    granted_scopes VARCHAR(500),
    installed_by_email VARCHAR(255) NOT NULL,
    last_verified_at TIMESTAMP WITH TIME ZONE,
    last_error VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (organization_id, catalog_item_id)
);

CREATE INDEX idx_integration_installs_org ON integration_installations(organization_id, status);

-- =====================================================================
-- 7. WHITE-LABEL SAAS & CUSTOM DOMAINS
-- =====================================================================
CREATE TABLE white_label_configurations (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    version INT NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    brand_name VARCHAR(120) NOT NULL DEFAULT 'HireFlow',
    logo_url VARCHAR(500),
    favicon_url VARCHAR(500),
    primary_color VARCHAR(20) NOT NULL DEFAULT '#2563EB',
    secondary_color VARCHAR(20) NOT NULL DEFAULT '#F8FAFC',
    surface_color VARCHAR(20) NOT NULL DEFAULT '#FFFFFF',
    text_color VARCHAR(20) NOT NULL DEFAULT '#0F172A',
    login_headline VARCHAR(200),
    login_subheadline VARCHAR(300),
    candidate_portal_title VARCHAR(150),
    email_header_text VARCHAR(200),
    report_footer_text VARCHAR(300),
    footer_text VARCHAR(300),
    created_by_email VARCHAR(255) NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_whitelabel_org_status ON white_label_configurations(organization_id, status, version);

CREATE TABLE custom_domains (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    domain_name VARCHAR(255) NOT NULL UNIQUE,
    verification_token VARCHAR(120) NOT NULL,
    verification_method VARCHAR(20) NOT NULL DEFAULT 'TXT',
    dns_verified BOOLEAN NOT NULL DEFAULT FALSE,
    tls_status VARCHAR(30) NOT NULL DEFAULT 'NOT_PROVISIONED',
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_DNS',
    last_checked_at TIMESTAMP WITH TIME ZONE,
    last_check_details VARCHAR(500),
    activated_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_custom_domains_org ON custom_domains(organization_id);

-- =====================================================================
-- 8. ENTERPRISE SSO (OIDC / SAML 2.0 / ENTRA ID / GOOGLE WORKSPACE)
-- =====================================================================
CREATE TABLE sso_configurations (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL UNIQUE REFERENCES organizations(id) ON DELETE CASCADE,
    provider_type VARCHAR(40) NOT NULL DEFAULT 'OIDC',
    display_name VARCHAR(120) NOT NULL,
    issuer_uri VARCHAR(500),
    authorization_endpoint VARCHAR(500),
    token_endpoint VARCHAR(500),
    jwks_uri VARCHAR(500),
    sso_login_url VARCHAR(500),
    entity_id VARCHAR(255),
    client_id VARCHAR(255),
    encrypted_client_secret TEXT,
    x509_certificate_pem TEXT,
    verified_domain VARCHAR(255),
    domain_verified BOOLEAN NOT NULL DEFAULT FALSE,
    enforce_sso BOOLEAN NOT NULL DEFAULT FALSE,
    allow_password_fallback BOOLEAN NOT NULL DEFAULT TRUE,
    attribute_mapping_json TEXT,
    role_mapping_json TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    verified_at TIMESTAMP WITH TIME ZONE,
    last_error VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- =====================================================================
-- 9. PARTNER ECOSYSTEM & SECURITY AUDIT EVENTS
-- =====================================================================
CREATE TABLE partner_organizations (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    slug VARCHAR(150) NOT NULL UNIQUE,
    website VARCHAR(255),
    contact_email VARCHAR(255) NOT NULL,
    description TEXT,
    verification_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    partner_tier VARCHAR(30) NOT NULL DEFAULT 'STANDARD',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE partner_memberships (
    id BIGSERIAL PRIMARY KEY,
    partner_org_id BIGINT NOT NULL REFERENCES partner_organizations(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(40) NOT NULL DEFAULT 'PARTNER_DEVELOPER',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (partner_org_id, user_id)
);

CREATE TABLE partner_applications (
    id BIGSERIAL PRIMARY KEY,
    partner_org_id BIGINT NOT NULL REFERENCES partner_organizations(id) ON DELETE CASCADE,
    developer_app_id BIGINT REFERENCES developer_applications(id) ON DELETE SET NULL,
    catalog_item_id BIGINT REFERENCES integration_catalog_items(id) ON DELETE SET NULL,
    title VARCHAR(150) NOT NULL,
    category VARCHAR(60) NOT NULL DEFAULT 'DEVELOPER_TOOLS',
    submission_notes TEXT,
    review_status VARCHAR(30) NOT NULL DEFAULT 'SUBMITTED',
    reviewer_email VARCHAR(255),
    review_notes TEXT,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_partner_apps_partner ON partner_applications(partner_org_id, review_status);

CREATE TABLE integration_audit_events (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT REFERENCES organizations(id) ON DELETE SET NULL,
    actor_email VARCHAR(255) NOT NULL,
    category VARCHAR(40) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    resource_type VARCHAR(60) NOT NULL,
    resource_id VARCHAR(120),
    severity VARCHAR(20) NOT NULL DEFAULT 'INFO',
    details TEXT NOT NULL,
    correlation_id VARCHAR(80),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_integration_audit_org_created ON integration_audit_events(organization_id, created_at);
CREATE INDEX idx_integration_audit_cat ON integration_audit_events(category, created_at);
