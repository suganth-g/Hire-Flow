-- Phase 13: Global Architecture, Multi-Tenant Hardening, DB Optimization, Resilience,
-- Global Interviews, AI Queueing, Storage Metadata, Localization, DR, Observability & SLOs.
-- All changes are strictly additive and preserve existing Phase 1-12 data and contracts.

-- =====================================================================
-- 1. HIGH-VOLUME TABLE INDEX OPTIMIZATION (missing from V1-V10)
-- =====================================================================
CREATE INDEX idx_audit_logs_org_created ON audit_logs(organization_id, created_at);
CREATE INDEX idx_org_memberships_user_status ON organization_memberships(user_id, status);
CREATE INDEX idx_job_postings_org_status ON job_postings(organization_id, status, created_at);
CREATE INDEX idx_candidate_apps_job_stage ON candidate_applications(job_id, stage);
CREATE INDEX idx_candidate_apps_candidate ON candidate_applications(candidate_id, applied_at);
CREATE INDEX idx_stage_history_app_changed ON candidate_stage_history(application_id, changed_at);
CREATE INDEX idx_recruitment_tasks_org_status ON recruitment_tasks(organization_id, status, due_date);
CREATE INDEX idx_refresh_tokens_expires ON refresh_tokens(expires_at);
CREATE INDEX idx_notifications_user_created ON notifications(user_id, created_at);
CREATE INDEX idx_interview_rooms_interview ON interview_rooms(interview_id);
CREATE INDEX idx_interview_recordings_interview ON interview_recordings(interview_id, status);
CREATE INDEX idx_interview_scorecards_interview ON interview_scorecards(interview_id, created_at);
CREATE INDEX idx_code_submissions_status_created ON code_submissions(status, created_at);
CREATE INDEX idx_ai_usage_logs_org_created ON ai_usage_logs(organization_id, created_at);
CREATE INDEX idx_ai_processing_jobs_status ON ai_processing_jobs(status, created_at);
CREATE INDEX idx_service_health_name_checked ON service_health_records(service_name, checked_at);
CREATE INDEX idx_usage_records_period ON usage_records(period_month, organization_id);

-- =====================================================================
-- 2. ADDITIVE COLUMNS ON EXISTING TABLES
-- =====================================================================
ALTER TABLE organizations ADD COLUMN primary_region VARCHAR(40) NOT NULL DEFAULT 'us-east-1';
ALTER TABLE organizations ADD COLUMN data_residency_region VARCHAR(40) NOT NULL DEFAULT 'us-east-1';
ALTER TABLE organizations ADD COLUMN default_locale VARCHAR(20) NOT NULL DEFAULT 'en-US';
ALTER TABLE organizations ADD COLUMN default_timezone VARCHAR(64) NOT NULL DEFAULT 'UTC';
ALTER TABLE organizations ADD COLUMN default_currency VARCHAR(10) NOT NULL DEFAULT 'USD';

ALTER TABLE workspace_settings ADD COLUMN locale VARCHAR(20) NOT NULL DEFAULT 'en-US';
ALTER TABLE workspace_settings ADD COLUMN timezone VARCHAR(64) NOT NULL DEFAULT 'UTC';
ALTER TABLE workspace_settings ADD COLUMN currency VARCHAR(10) NOT NULL DEFAULT 'USD';

ALTER TABLE interview_rooms ADD COLUMN region_code VARCHAR(40) NOT NULL DEFAULT 'us-east-1';
ALTER TABLE interview_rooms ADD COLUMN livekit_node_url VARCHAR(255);
ALTER TABLE interview_rooms ADD COLUMN reconnect_count INT NOT NULL DEFAULT 0;
ALTER TABLE interview_rooms ADD COLUMN last_health_status VARCHAR(30) NOT NULL DEFAULT 'HEALTHY';

ALTER TABLE interview_recordings ADD COLUMN region_code VARCHAR(40) NOT NULL DEFAULT 'us-east-1';
ALTER TABLE interview_recordings ADD COLUMN storage_provider VARCHAR(30) NOT NULL DEFAULT 'LOCAL';
ALTER TABLE interview_recordings ADD COLUMN sha256_checksum VARCHAR(80);
ALTER TABLE interview_recordings ADD COLUMN file_size_bytes BIGINT NOT NULL DEFAULT 0;
ALTER TABLE interview_recordings ADD COLUMN retention_expires_at TIMESTAMP WITH TIME ZONE;

ALTER TABLE ai_provider_configs ADD COLUMN region_code VARCHAR(40) NOT NULL DEFAULT 'global';
ALTER TABLE ai_provider_configs ADD COLUMN data_residency_allowed_regions VARCHAR(255) NOT NULL DEFAULT 'us-east-1,eu-central-1,ap-south-1';

ALTER TABLE ai_executions ADD COLUMN region_code VARCHAR(40) NOT NULL DEFAULT 'us-east-1';
ALTER TABLE ai_executions ADD COLUMN idempotency_key VARCHAR(150);
ALTER TABLE ai_executions ADD COLUMN priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL';

CREATE INDEX idx_ai_executions_idem ON ai_executions(idempotency_key);
CREATE INDEX idx_interview_rooms_region ON interview_rooms(region_code, status);

-- =====================================================================
-- 3. GLOBAL REGIONS & ROUTING CONFIGURATION
-- =====================================================================
CREATE TABLE service_regions (
    id BIGSERIAL PRIMARY KEY,
    region_code VARCHAR(40) NOT NULL UNIQUE,
    display_name VARCHAR(120) NOT NULL,
    cloud_provider VARCHAR(40) NOT NULL DEFAULT 'AWS',
    geography VARCHAR(60) NOT NULL,
    deployment_status VARCHAR(30) NOT NULL DEFAULT 'PLANNED',
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    data_residency_zone VARCHAR(40) NOT NULL,
    api_endpoint VARCHAR(255),
    livekit_endpoint VARCHAR(255),
    turn_endpoint VARCHAR(255),
    storage_bucket VARCHAR(150),
    redis_endpoint VARCHAR(255),
    db_replica_endpoint VARCHAR(255),
    rpo_target_seconds INT NOT NULL DEFAULT 300,
    rto_target_seconds INT NOT NULL DEFAULT 1800,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Only the current single-region local/primary configuration is marked ACTIVE.
-- Secondary regions are honestly marked PLANNED until actually deployed and verified.
INSERT INTO service_regions (
    region_code, display_name, cloud_provider, geography, deployment_status, is_primary,
    data_residency_zone, rpo_target_seconds, rto_target_seconds, enabled
) VALUES
('us-east-1', 'US East (N. Virginia) — Primary Default', 'PORTABLE_DOCKER', 'North America', 'ACTIVE', TRUE, 'US', 300, 1800, TRUE),
('eu-central-1', 'EU Central (Frankfurt) — Planned GDPR Zone', 'PORTABLE_DOCKER', 'Europe', 'PLANNED', FALSE, 'EU', 300, 1800, FALSE),
('ap-south-1', 'Asia Pacific (Mumbai) — Planned APAC Zone', 'PORTABLE_DOCKER', 'Asia Pacific', 'PLANNED', FALSE, 'IN', 300, 1800, FALSE);

CREATE TABLE regional_routing_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_key VARCHAR(80) NOT NULL UNIQUE,
    strategy VARCHAR(40) NOT NULL DEFAULT 'RESIDENCY_THEN_LATENCY',
    primary_region VARCHAR(40) NOT NULL DEFAULT 'us-east-1',
    fallback_region VARCHAR(40) NOT NULL DEFAULT 'us-east-1',
    allow_cross_region_failover BOOLEAN NOT NULL DEFAULT FALSE,
    health_check_interval_seconds INT NOT NULL DEFAULT 30,
    max_error_rate_threshold DOUBLE PRECISION NOT NULL DEFAULT 5.0,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO regional_routing_policies (policy_key, strategy, primary_region, fallback_region, allow_cross_region_failover)
VALUES ('DEFAULT_GLOBAL_ROUTING', 'RESIDENCY_THEN_LATENCY', 'us-east-1', 'us-east-1', FALSE);

CREATE TABLE regional_service_health (
    id BIGSERIAL PRIMARY KEY,
    region_code VARCHAR(40) NOT NULL,
    service_name VARCHAR(80) NOT NULL,
    status VARCHAR(30) NOT NULL,
    latency_ms BIGINT NOT NULL DEFAULT 0,
    error_message VARCHAR(500),
    checked_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_regional_health_region_checked ON regional_service_health(region_code, checked_at);

-- =====================================================================
-- 4. ADVANCED MULTI-TENANCY POLICIES, FEATURE FLAGS & RESOURCE USAGE
-- =====================================================================
CREATE TABLE tenant_region_policies (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL UNIQUE REFERENCES organizations(id) ON DELETE CASCADE,
    primary_region VARCHAR(40) NOT NULL DEFAULT 'us-east-1',
    data_residency_region VARCHAR(40) NOT NULL DEFAULT 'us-east-1',
    allowed_regions VARCHAR(255) NOT NULL DEFAULT 'us-east-1',
    allow_cross_region_ai BOOLEAN NOT NULL DEFAULT FALSE,
    allow_cross_region_media BOOLEAN NOT NULL DEFAULT FALSE,
    isolation_strategy VARCHAR(30) NOT NULL DEFAULT 'SHARED_DB',
    routing_key VARCHAR(100),
    max_requests_per_minute INT NOT NULL DEFAULT 600,
    max_concurrent_interviews INT NOT NULL DEFAULT 25,
    max_ai_tokens_per_day BIGINT NOT NULL DEFAULT 250000,
    max_storage_mb INT NOT NULL DEFAULT 10240,
    encryption_key_alias VARCHAR(120),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO tenant_region_policies (organization_id, primary_region, data_residency_region, allowed_regions)
VALUES (1, 'us-east-1', 'us-east-1', 'us-east-1');

CREATE TABLE tenant_feature_flags (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    flag_key VARCHAR(100) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    config_json TEXT,
    updated_by_email VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (organization_id, flag_key)
);

CREATE INDEX idx_tenant_feature_flags_org ON tenant_feature_flags(organization_id);

CREATE TABLE tenant_resource_usage (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    metric_window VARCHAR(20) NOT NULL,
    api_requests BIGINT NOT NULL DEFAULT 0,
    rate_limited_requests BIGINT NOT NULL DEFAULT 0,
    db_rows_estimated BIGINT NOT NULL DEFAULT 0,
    storage_bytes_used BIGINT NOT NULL DEFAULT 0,
    ai_tokens_used BIGINT NOT NULL DEFAULT 0,
    active_interviews INT NOT NULL DEFAULT 0,
    coding_submissions INT NOT NULL DEFAULT 0,
    cache_hits BIGINT NOT NULL DEFAULT 0,
    cache_misses BIGINT NOT NULL DEFAULT 0,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (organization_id, metric_window)
);

CREATE INDEX idx_tenant_usage_org_recorded ON tenant_resource_usage(organization_id, recorded_at);

-- =====================================================================
-- 5. CAPACITY METRICS, PERFORMANCE TESTS, BACKUPS & DISASTER RECOVERY
-- =====================================================================
CREATE TABLE capacity_metrics (
    id BIGSERIAL PRIMARY KEY,
    region_code VARCHAR(40) NOT NULL DEFAULT 'us-east-1',
    instance_id VARCHAR(120) NOT NULL,
    total_requests BIGINT NOT NULL DEFAULT 0,
    error_rate_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    avg_latency_ms DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    p95_latency_ms BIGINT NOT NULL DEFAULT 0,
    p99_latency_ms BIGINT NOT NULL DEFAULT 0,
    jvm_used_mb BIGINT NOT NULL DEFAULT 0,
    jvm_max_mb BIGINT NOT NULL DEFAULT 0,
    db_active_connections INT NOT NULL DEFAULT 0,
    db_idle_connections INT NOT NULL DEFAULT 0,
    active_ws_connections INT NOT NULL DEFAULT 0,
    ai_queue_depth INT NOT NULL DEFAULT 0,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_capacity_metrics_recorded ON capacity_metrics(region_code, recorded_at);

CREATE TABLE performance_test_runs (
    id BIGSERIAL PRIMARY KEY,
    test_name VARCHAR(150) NOT NULL,
    profile_name VARCHAR(60) NOT NULL,
    tool_name VARCHAR(40) NOT NULL DEFAULT 'K6',
    target_environment VARCHAR(40) NOT NULL DEFAULT 'staging',
    virtual_users INT NOT NULL DEFAULT 0,
    total_requests BIGINT NOT NULL DEFAULT 0,
    avg_latency_ms DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    p95_latency_ms DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    p99_latency_ms DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    error_rate_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    throughput_rps DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    cpu_utilization_percent DOUBLE PRECISION,
    memory_utilization_percent DOUBLE PRECISION,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_RUN',
    notes TEXT,
    executed_by VARCHAR(255) NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE backup_metadata (
    id BIGSERIAL PRIMARY KEY,
    backup_key VARCHAR(120) NOT NULL UNIQUE,
    region_code VARCHAR(40) NOT NULL DEFAULT 'us-east-1',
    backup_type VARCHAR(40) NOT NULL DEFAULT 'LOGICAL_PG_DUMP',
    storage_location VARCHAR(500) NOT NULL,
    size_bytes BIGINT NOT NULL DEFAULT 0,
    sha256_checksum VARCHAR(80),
    encrypted BOOLEAN NOT NULL DEFAULT TRUE,
    offsite_replicated BOOLEAN NOT NULL DEFAULT FALSE,
    retention_days INT NOT NULL DEFAULT 30,
    status VARCHAR(30) NOT NULL DEFAULT 'RECORDED',
    verified_restore BOOLEAN NOT NULL DEFAULT FALSE,
    verified_at TIMESTAMP WITH TIME ZONE,
    created_by VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE disaster_recovery_runs (
    id BIGSERIAL PRIMARY KEY,
    run_key VARCHAR(120) NOT NULL UNIQUE,
    drill_type VARCHAR(40) NOT NULL,
    region_code VARCHAR(40) NOT NULL DEFAULT 'us-east-1',
    backup_id BIGINT REFERENCES backup_metadata(id) ON DELETE SET NULL,
    rpo_target_seconds INT NOT NULL DEFAULT 300,
    rto_target_seconds INT NOT NULL DEFAULT 1800,
    rpo_achieved_seconds INT,
    rto_achieved_seconds INT,
    status VARCHAR(30) NOT NULL DEFAULT 'PLANNED',
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    target_environment VARCHAR(60) NOT NULL DEFAULT 'isolated-drill',
    notes TEXT,
    executed_by VARCHAR(255) NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- =====================================================================
-- 6. SERVICE LEVEL OBJECTIVES & ERROR BUDGETS
-- =====================================================================
CREATE TABLE slo_definitions (
    id BIGSERIAL PRIMARY KEY,
    slo_key VARCHAR(80) NOT NULL UNIQUE,
    service_name VARCHAR(80) NOT NULL,
    indicator_type VARCHAR(40) NOT NULL,
    description VARCHAR(300) NOT NULL,
    target_percentage DOUBLE PRECISION NOT NULL,
    latency_threshold_ms BIGINT,
    window_days INT NOT NULL DEFAULT 30,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO slo_definitions (slo_key, service_name, indicator_type, description, target_percentage, latency_threshold_ms, window_days) VALUES
('API_AVAILABILITY', 'BACKEND_API', 'AVAILABILITY', 'Non-5xx responses across authenticated and public API traffic', 99.9, NULL, 30),
('API_LATENCY_P95', 'BACKEND_API', 'LATENCY', 'Percentage of API requests completing within 500 ms (target p95)', 95.0, 500, 30),
('INTERVIEW_CONNECTION_SUCCESS', 'LIVEKIT_REALTIME', 'SUCCESS_RATE', 'Interview room token and signaling handshake success rate', 99.5, 2000, 30),
('ASSESSMENT_SUBMISSION_SUCCESS', 'JUDGE0_CODING', 'SUCCESS_RATE', 'Coding assessment submissions processed without system error', 99.5, 10000, 30),
('AI_TASK_COMPLETION', 'AI_ORCHESTRATION', 'SUCCESS_RATE', 'AI tasks completing via primary provider or deterministic fallback', 99.0, 15000, 30),
('DATABASE_AVAILABILITY', 'POSTGRESQL', 'AVAILABILITY', 'PostgreSQL health probe availability (SELECT 1)', 99.95, 100, 30);

CREATE TABLE slo_measurements (
    id BIGSERIAL PRIMARY KEY,
    slo_id BIGINT NOT NULL REFERENCES slo_definitions(id) ON DELETE CASCADE,
    region_code VARCHAR(40) NOT NULL DEFAULT 'us-east-1',
    good_events BIGINT NOT NULL DEFAULT 0,
    total_events BIGINT NOT NULL DEFAULT 0,
    achieved_percentage DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    data_source VARCHAR(60) NOT NULL DEFAULT 'IN_PROCESS_REGISTRY',
    window_start TIMESTAMP WITH TIME ZONE NOT NULL,
    window_end TIMESTAMP WITH TIME ZONE NOT NULL,
    measured_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_slo_measurements_slo_time ON slo_measurements(slo_id, measured_at);

CREATE TABLE error_budget_records (
    id BIGSERIAL PRIMARY KEY,
    slo_id BIGINT NOT NULL REFERENCES slo_definitions(id) ON DELETE CASCADE,
    period_key VARCHAR(20) NOT NULL,
    budget_total_percent DOUBLE PRECISION NOT NULL,
    budget_consumed_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    budget_remaining_percent DOUBLE PRECISION NOT NULL,
    burn_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    status VARCHAR(30) NOT NULL DEFAULT 'HEALTHY',
    calculated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (slo_id, period_key)
);

-- =====================================================================
-- 7. PRIORITIZED AI REQUEST QUEUE & RECOVERY
-- =====================================================================
CREATE TABLE ai_job_queue (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    actor_email VARCHAR(255) NOT NULL,
    task_type VARCHAR(80) NOT NULL,
    template_key VARCHAR(80) NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    priority_rank INT NOT NULL DEFAULT 50,
    idempotency_key VARCHAR(150) NOT NULL UNIQUE,
    region_code VARCHAR(40) NOT NULL DEFAULT 'us-east-1',
    status VARCHAR(30) NOT NULL DEFAULT 'QUEUED',
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    input_payload TEXT NOT NULL,
    fallback_output TEXT,
    result_output TEXT,
    execution_id BIGINT,
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_ai_queue_status_priority ON ai_job_queue(status, priority_rank, created_at);
CREATE INDEX idx_ai_queue_org_status ON ai_job_queue(organization_id, status);

-- =====================================================================
-- 8. STORAGE OBJECT METADATA & INTEGRITY REGISTRY
-- =====================================================================
CREATE TABLE storage_object_metadata (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT REFERENCES organizations(id) ON DELETE SET NULL,
    owner_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    object_key VARCHAR(500) NOT NULL UNIQUE,
    classification VARCHAR(40) NOT NULL DEFAULT 'PRIVATE_CANDIDATE',
    storage_provider VARCHAR(30) NOT NULL DEFAULT 'LOCAL',
    region_code VARCHAR(40) NOT NULL DEFAULT 'us-east-1',
    content_type VARCHAR(120),
    size_bytes BIGINT NOT NULL DEFAULT 0,
    sha256_checksum VARCHAR(80) NOT NULL,
    cdn_cacheable BOOLEAN NOT NULL DEFAULT FALSE,
    retention_expires_at TIMESTAMP WITH TIME ZONE,
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_storage_meta_org_class ON storage_object_metadata(organization_id, classification);

-- =====================================================================
-- 9. LOCALIZATION CATALOG
-- =====================================================================
CREATE TABLE localization_bundles (
    id BIGSERIAL PRIMARY KEY,
    locale_code VARCHAR(20) NOT NULL,
    message_key VARCHAR(120) NOT NULL,
    message_value TEXT NOT NULL,
    channel VARCHAR(30) NOT NULL DEFAULT 'UI',
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (locale_code, message_key, channel)
);

INSERT INTO localization_bundles (locale_code, message_key, message_value, channel) VALUES
('en-US', 'interview.scheduled.subject', 'Your HireFlow interview is scheduled', 'EMAIL'),
('en-US', 'interview.reminder.body', 'Your interview starts at {localTime} ({timezone}).', 'EMAIL'),
('en-GB', 'interview.scheduled.subject', 'Your HireFlow interview is scheduled', 'EMAIL'),
('es-ES', 'interview.scheduled.subject', 'Tu entrevista en HireFlow ha sido programada', 'EMAIL'),
('fr-FR', 'interview.scheduled.subject', 'Votre entretien HireFlow est programme', 'EMAIL'),
('de-DE', 'interview.scheduled.subject', 'Ihr HireFlow-Vorstellungsgespraech wurde geplant', 'EMAIL'),
('hi-IN', 'interview.scheduled.subject', 'Aapka HireFlow interview schedule ho gaya hai', 'EMAIL'),
('ja-JP', 'interview.scheduled.subject', 'HireFlow mensetsu ga yotei saremashita', 'EMAIL');
