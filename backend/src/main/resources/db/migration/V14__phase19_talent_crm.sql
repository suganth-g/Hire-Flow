-- Phase 19: Advanced Recruitment Intelligence, Talent Acquisition CRM & Candidate Relationship Management

-- 1. Centralized Candidate CRM Profiles & Metadata
CREATE TABLE candidate_crm_profiles (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    full_name VARCHAR(200) NOT NULL,
    email VARCHAR(255) NOT NULL,
    normalized_email VARCHAR(255) NOT NULL,
    phone VARCHAR(80),
    normalized_phone VARCHAR(40),
    location VARCHAR(150),
    headline VARCHAR(255),
    avatar_url VARCHAR(500),
    resume_url VARCHAR(500),
    portfolio_url VARCHAR(500),
    linkedin_url VARCHAR(500),
    github_url VARCHAR(500),
    current_company VARCHAR(200),
    current_title VARCHAR(150),
    skills TEXT,
    work_experience TEXT,
    education TEXT,
    experience_years INT NOT NULL DEFAULT 0,
    availability_status VARCHAR(40) NOT NULL DEFAULT 'UNSPECIFIED',
    interest_level VARCHAR(40) NOT NULL DEFAULT 'WARM',
    primary_source VARCHAR(60) NOT NULL DEFAULT 'DIRECT_APPLICATION',
    assigned_recruiter_email VARCHAR(255),
    engagement_status VARCHAR(40) NOT NULL DEFAULT 'NEW',
    engagement_score INT NOT NULL DEFAULT 0,
    engagement_summary VARCHAR(500),
    profile_visibility VARCHAR(30) NOT NULL DEFAULT 'ORG_RESTRICTED',
    last_engaged_at TIMESTAMP WITH TIME ZONE,
    archived_at TIMESTAMP WITH TIME ZONE,
    created_by_email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (organization_id, normalized_email)
);

CREATE INDEX idx_crm_prof_org_status ON candidate_crm_profiles(organization_id, engagement_status, updated_at);
CREATE INDEX idx_crm_prof_org_phone ON candidate_crm_profiles(organization_id, normalized_phone);
CREATE INDEX idx_crm_prof_recruiter ON candidate_crm_profiles(organization_id, assigned_recruiter_email);

CREATE TABLE candidate_tags (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    tag_name VARCHAR(80) NOT NULL,
    created_by_email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (candidate_profile_id, tag_name)
);

CREATE INDEX idx_crm_tags_org ON candidate_tags(organization_id, tag_name);

CREATE TABLE candidate_notes (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    author_email VARCHAR(255) NOT NULL,
    note_body TEXT NOT NULL,
    visibility VARCHAR(30) NOT NULL DEFAULT 'TEAM',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_notes_profile ON candidate_notes(candidate_profile_id, created_at);

CREATE TABLE candidate_activities (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    activity_type VARCHAR(60) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    details TEXT,
    outcome VARCHAR(120),
    actor_email VARCHAR(255) NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_act_profile ON candidate_activities(candidate_profile_id, occurred_at);

CREATE TABLE candidate_relationships (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    related_resource_type VARCHAR(40) NOT NULL,
    related_resource_id BIGINT NOT NULL,
    relationship_label VARCHAR(200) NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'ACTIVE',
    created_by_email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (candidate_profile_id, related_resource_type, related_resource_id)
);

CREATE INDEX idx_crm_rel_org ON candidate_relationships(organization_id, related_resource_type, related_resource_id);

-- 2. Talent Pool Management
CREATE TABLE talent_pools (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    category VARCHAR(80) NOT NULL DEFAULT 'GENERAL_TALENT',
    is_custom_category BOOLEAN NOT NULL DEFAULT FALSE,
    description TEXT,
    tags VARCHAR(500),
    visibility VARCHAR(30) NOT NULL DEFAULT 'TEAM',
    allowed_roles VARCHAR(255) NOT NULL DEFAULT 'ORG_ADMIN,RECRUITER,HIRING_MANAGER',
    owner_email VARCHAR(255) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_pools_org ON talent_pools(organization_id, status, category);

CREATE TABLE talent_pool_memberships (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    pool_id BIGINT NOT NULL REFERENCES talent_pools(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    availability_note VARCHAR(255),
    interest_status VARCHAR(40) NOT NULL DEFAULT 'WARM',
    last_engaged_at TIMESTAMP WITH TIME ZONE,
    added_by_email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (pool_id, candidate_profile_id)
);

CREATE INDEX idx_crm_pool_mem ON talent_pool_memberships(organization_id, pool_id);

-- 3. Candidate Sourcing & Attribution
CREATE TABLE candidate_sources (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    source_type VARCHAR(60) NOT NULL,
    source_name VARCHAR(150) NOT NULL,
    campaign_name VARCHAR(150),
    referrer_email VARCHAR(255),
    conversion_stage VARCHAR(40) NOT NULL DEFAULT 'SOURCED',
    notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_sources_org ON candidate_sources(organization_id, source_type, conversion_stage);

-- 4. Recruitment Campaign Management
CREATE TABLE recruitment_campaigns (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    campaign_type VARCHAR(60) NOT NULL DEFAULT 'GENERAL_TALENT',
    objective TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    target_pool_ids VARCHAR(255),
    associated_job_ids VARCHAR(255),
    assigned_recruiter_emails VARCHAR(500),
    starts_at TIMESTAMP WITH TIME ZONE,
    ends_at TIMESTAMP WITH TIME ZONE,
    applications_generated INT NOT NULL DEFAULT 0,
    interview_conversions INT NOT NULL DEFAULT 0,
    created_by_email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_campaigns_org ON recruitment_campaigns(organization_id, status);

CREATE TABLE campaign_memberships (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    campaign_id BIGINT NOT NULL REFERENCES recruitment_campaigns(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    engagement_state VARCHAR(40) NOT NULL DEFAULT 'TARGETED',
    added_by_email VARCHAR(255) NOT NULL,
    last_contacted_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (campaign_id, candidate_profile_id)
);

CREATE INDEX idx_crm_camp_mem ON campaign_memberships(organization_id, campaign_id, engagement_state);

-- 5. Employee Referral Management
CREATE TABLE employee_referrals (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    referrer_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    referrer_email VARCHAR(255) NOT NULL,
    candidate_profile_id BIGINT REFERENCES candidate_crm_profiles(id) ON DELETE SET NULL,
    candidate_name VARCHAR(200) NOT NULL,
    candidate_email VARCHAR(255) NOT NULL,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    assigned_recruiter_email VARCHAR(255),
    referral_status VARCHAR(40) NOT NULL DEFAULT 'SUBMITTED',
    referrer_comments TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_ref_org_status ON employee_referrals(organization_id, referral_status, referrer_email);

-- 6. Engagement Center, Privacy & Consent Controls
CREATE TABLE candidate_communication_preferences (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL UNIQUE REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    email_opt_in BOOLEAN NOT NULL DEFAULT TRUE,
    in_app_opt_in BOOLEAN NOT NULL DEFAULT TRUE,
    campaign_opt_in BOOLEAN NOT NULL DEFAULT TRUE,
    preferred_channel VARCHAR(30) NOT NULL DEFAULT 'EMAIL',
    do_not_contact BOOLEAN NOT NULL DEFAULT FALSE,
    updated_by_email VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE candidate_consent_records (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    consent_purpose VARCHAR(80) NOT NULL,
    granted BOOLEAN NOT NULL DEFAULT TRUE,
    consent_source VARCHAR(80) NOT NULL DEFAULT 'CANDIDATE_PORTAL',
    notes TEXT,
    recorded_by_email VARCHAR(255) NOT NULL,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    withdrawn_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_consent_prof ON candidate_consent_records(organization_id, candidate_profile_id, consent_purpose);

CREATE TABLE candidate_privacy_requests (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    request_type VARCHAR(40) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    requested_by_email VARCHAR(255) NOT NULL,
    export_payload_json TEXT,
    resolution_notes TEXT,
    processed_by_email VARCHAR(255),
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_priv_req_org ON candidate_privacy_requests(organization_id, status);

CREATE TABLE candidate_engagement_events (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    channel VARCHAR(40) NOT NULL,
    direction VARCHAR(20) NOT NULL DEFAULT 'OUTBOUND',
    subject VARCHAR(255) NOT NULL,
    message_excerpt TEXT,
    delivery_status VARCHAR(40) NOT NULL,
    provider_error TEXT,
    delivery_id BIGINT,
    actor_email VARCHAR(255) NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_engage_prof ON candidate_engagement_events(organization_id, candidate_profile_id, occurred_at);

-- 7. Talent Rediscovery Engine & Saved Searches
CREATE TABLE saved_talent_searches (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    query_text VARCHAR(500),
    skills_csv VARCHAR(500),
    min_experience_years INT,
    location VARCHAR(150),
    job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    pool_id BIGINT REFERENCES talent_pools(id) ON DELETE SET NULL,
    created_by_email VARCHAR(255) NOT NULL,
    last_run_at TIMESTAMP WITH TIME ZONE,
    last_result_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_saved_search_org ON saved_talent_searches(organization_id, updated_at);

CREATE TABLE talent_rediscovery_results (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    saved_search_id BIGINT REFERENCES saved_talent_searches(id) ON DELETE SET NULL,
    candidate_profile_id BIGINT NOT NULL REFERENCES candidate_crm_profiles(id) ON DELETE CASCADE,
    relevance_score INT NOT NULL DEFAULT 0,
    matched_skills_json TEXT NOT NULL DEFAULT '[]',
    missing_skills_json TEXT NOT NULL DEFAULT '[]',
    missing_info_note VARCHAR(500),
    evidence_explanation TEXT NOT NULL,
    overridden_by_email VARCHAR(255),
    override_status VARCHAR(40) NOT NULL DEFAULT 'ACTIVE',
    override_notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_redisc_org ON talent_rediscovery_results(organization_id, job_id, relevance_score);

-- 8. Recruiter Productivity Tasks & Reminders
CREATE TABLE crm_recruiter_tasks (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    candidate_profile_id BIGINT REFERENCES candidate_crm_profiles(id) ON DELETE SET NULL,
    campaign_id BIGINT REFERENCES recruitment_campaigns(id) ON DELETE SET NULL,
    task_kind VARCHAR(30) NOT NULL DEFAULT 'FOLLOW_UP',
    title VARCHAR(255) NOT NULL,
    description TEXT,
    assigned_to_email VARCHAR(255) NOT NULL,
    priority VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    due_at TIMESTAMP WITH TIME ZONE,
    reminder_sent BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_by_email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_tasks_org_due ON crm_recruiter_tasks(organization_id, assigned_to_email, status, due_at);

-- 9. CRM Security & Privacy Audit Events
CREATE TABLE crm_audit_events (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    actor_email VARCHAR(255) NOT NULL,
    category VARCHAR(60) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    resource_type VARCHAR(60) NOT NULL,
    resource_id VARCHAR(100),
    severity VARCHAR(20) NOT NULL DEFAULT 'INFO',
    details TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_crm_audit_org ON crm_audit_events(organization_id, created_at);

-- 10. Starter Seed Data for Organization #1 (HireFlow Enterprise Demo)
INSERT INTO talent_pools (
    organization_id, name, category, is_custom_category, description, tags, visibility, allowed_roles, owner_email, status
) VALUES
(1, 'Senior Java & Distributed Systems Bench', 'JAVA_DEVELOPMENT', FALSE,
 'Verified backend engineers experienced with Java, Spring Boot, PostgreSQL, and scalable SaaS platforms.',
 'java,spring-boot,postgresql,distributed-systems', 'TEAM', 'ORG_ADMIN,RECRUITER,HIRING_MANAGER', 'system@hireflow.local', 'ACTIVE'),
(1, 'AI & Machine Learning Specialists', 'AI_ML', FALSE,
 'Candidates with NLP, RAG evaluation, Python, and responsible AI governance backgrounds.',
 'python,ai,nlp,rag', 'TEAM', 'ORG_ADMIN,RECRUITER,HIRING_MANAGER', 'system@hireflow.local', 'ACTIVE'),
(1, 'University & Early-Career Engineering Pool', 'INTERNSHIPS', FALSE,
 'Campus placement and internship finalists across full-stack engineering tracks.',
 'campus,internship,react,typescript', 'ORG_WIDE', 'ORG_ADMIN,RECRUITER,HIRING_MANAGER', 'system@hireflow.local', 'ACTIVE');

INSERT INTO recruitment_campaigns (
    organization_id, name, campaign_type, objective, status, target_pool_ids, assigned_recruiter_emails, created_by_email
) VALUES (
    1,
    '2027 Enterprise Backend Hiring Initiative',
    'TECHNICAL_HIRING',
    'Build consented technical pipeline for distributed backend engineering roles.',
    'ACTIVE',
    '1',
    'admin@hireflow.local',
    'system@hireflow.local'
);
