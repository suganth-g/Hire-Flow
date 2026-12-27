-- Phase 18: Advanced Recruitment Workflow Automation & Intelligent Hiring Operations

-- 1. Configurable Visual Workflows & Version Snapshots
CREATE TABLE recruitment_workflows (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    slug VARCHAR(150) NOT NULL,
    description TEXT,
    category VARCHAR(60) NOT NULL DEFAULT 'HIRING_PIPELINE',
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    active_version INT NOT NULL DEFAULT 1,
    published_version INT,
    default_job_type VARCHAR(80),
    created_by_email VARCHAR(255) NOT NULL,
    updated_by_email VARCHAR(255),
    archived_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (organization_id, slug)
);

CREATE INDEX idx_rwf_org_status ON recruitment_workflows(organization_id, status);

CREATE TABLE workflow_versions (
    id BIGSERIAL PRIMARY KEY,
    workflow_id BIGINT NOT NULL REFERENCES recruitment_workflows(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    change_notes VARCHAR(500),
    definition_checksum VARCHAR(64),
    is_valid BOOLEAN NOT NULL DEFAULT FALSE,
    validation_summary TEXT,
    published_at TIMESTAMP WITH TIME ZONE,
    published_by_email VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (workflow_id, version_number)
);

CREATE INDEX idx_wfv_workflow_status ON workflow_versions(workflow_id, status);

CREATE TABLE workflow_nodes (
    id BIGSERIAL PRIMARY KEY,
    workflow_version_id BIGINT NOT NULL REFERENCES workflow_versions(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    node_key VARCHAR(80) NOT NULL,
    node_type VARCHAR(60) NOT NULL,
    label VARCHAR(150) NOT NULL,
    description TEXT,
    stage_order INT NOT NULL DEFAULT 0,
    position_x INT NOT NULL DEFAULT 100,
    position_y INT NOT NULL DEFAULT 100,
    allowed_roles VARCHAR(255) NOT NULL DEFAULT 'ORG_ADMIN,RECRUITER,HIRING_MANAGER',
    entry_conditions_json TEXT NOT NULL DEFAULT '[]',
    exit_conditions_json TEXT NOT NULL DEFAULT '[]',
    action_config_json TEXT NOT NULL DEFAULT '{}',
    sla_hours INT NOT NULL DEFAULT 48,
    timeout_hours INT NOT NULL DEFAULT 72,
    max_retries INT NOT NULL DEFAULT 2,
    requires_human_decision BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (workflow_version_id, node_key)
);

CREATE INDEX idx_wfn_version ON workflow_nodes(workflow_version_id, stage_order);

CREATE TABLE workflow_connections (
    id BIGSERIAL PRIMARY KEY,
    workflow_version_id BIGINT NOT NULL REFERENCES workflow_versions(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    source_node_key VARCHAR(80) NOT NULL,
    target_node_key VARCHAR(80) NOT NULL,
    condition_label VARCHAR(120),
    condition_rule_json TEXT,
    priority_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (workflow_version_id, source_node_key, target_node_key)
);

CREATE INDEX idx_wfc_version ON workflow_connections(workflow_version_id);

-- 2. Recruitment Automation Rules (Restricted Safe Conditions & Event Triggers)
CREATE TABLE workflow_rules (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    workflow_id BIGINT REFERENCES recruitment_workflows(id) ON DELETE SET NULL,
    name VARCHAR(200) NOT NULL,
    rule_category VARCHAR(60) NOT NULL DEFAULT 'APPLICATION_ROUTING',
    trigger_event VARCHAR(100) NOT NULL,
    condition_field VARCHAR(80),
    condition_operator VARCHAR(30),
    condition_value VARCHAR(255),
    action_type VARCHAR(80) NOT NULL,
    action_config_json TEXT NOT NULL DEFAULT '{}',
    requires_human_approval BOOLEAN NOT NULL DEFAULT TRUE,
    priority_order INT NOT NULL DEFAULT 1,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_wfr_org_event ON workflow_rules(organization_id, trigger_event, enabled);

-- 3. Persistent Event-Driven Workflow Runs & Execution Steps (Locking, Idempotency, Retries, DLQ)
CREATE TABLE workflow_runs (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    workflow_id BIGINT NOT NULL REFERENCES recruitment_workflows(id) ON DELETE CASCADE,
    workflow_version_id BIGINT NOT NULL REFERENCES workflow_versions(id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    application_id BIGINT REFERENCES candidate_applications(id) ON DELETE SET NULL,
    candidate_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    interview_id BIGINT REFERENCES interviews(id) ON DELETE SET NULL,
    assessment_id BIGINT REFERENCES assessments(id) ON DELETE SET NULL,
    trigger_event VARCHAR(100) NOT NULL,
    idempotency_key VARCHAR(180) NOT NULL UNIQUE,
    current_node_key VARCHAR(80),
    status VARCHAR(40) NOT NULL DEFAULT 'RUNNING',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    lock_owner VARCHAR(120),
    locked_until TIMESTAMP WITH TIME ZONE,
    timeout_at TIMESTAMP WITH TIME ZONE,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    triggered_by_email VARCHAR(255) NOT NULL,
    payload_json TEXT,
    error_message TEXT,
    dead_letter_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_wfrun_org_status ON workflow_runs(organization_id, status, created_at);

CREATE TABLE workflow_execution_steps (
    id BIGSERIAL PRIMARY KEY,
    execution_id BIGINT NOT NULL REFERENCES workflow_runs(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    node_key VARCHAR(80) NOT NULL,
    node_type VARCHAR(60) NOT NULL,
    node_label VARCHAR(150) NOT NULL,
    step_order INT NOT NULL DEFAULT 0,
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    due_at TIMESTAMP WITH TIME ZONE,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    input_summary TEXT,
    output_summary TEXT,
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_wfstep_exec ON workflow_execution_steps(execution_id, step_order);
CREATE INDEX idx_wfstep_sla ON workflow_execution_steps(organization_id, status, due_at);

-- 4. Multi-Level Approval Workflows, Requests & Decisions
CREATE TABLE approval_workflows (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    approval_type VARCHAR(60) NOT NULL,
    approval_mode VARCHAR(30) NOT NULL DEFAULT 'SEQUENTIAL',
    levels_json TEXT NOT NULL,
    sla_hours INT NOT NULL DEFAULT 48,
    allow_delegation BOOLEAN NOT NULL DEFAULT TRUE,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_apw_org_type ON approval_workflows(organization_id, approval_type);

CREATE TABLE approval_requests (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    approval_workflow_id BIGINT REFERENCES approval_workflows(id) ON DELETE SET NULL,
    execution_id BIGINT REFERENCES workflow_runs(id) ON DELETE SET NULL,
    application_id BIGINT REFERENCES candidate_applications(id) ON DELETE SET NULL,
    approval_type VARCHAR(60) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    requested_by_email VARCHAR(255) NOT NULL,
    target_resource_type VARCHAR(60) NOT NULL,
    target_resource_id VARCHAR(100),
    current_level INT NOT NULL DEFAULT 1,
    total_levels INT NOT NULL DEFAULT 1,
    assigned_role VARCHAR(60) NOT NULL DEFAULT 'HIRING_MANAGER',
    assigned_to_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    delegated_to_email VARCHAR(255),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    due_at TIMESTAMP WITH TIME ZONE,
    escalated_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_apr_org_status ON approval_requests(organization_id, status, due_at);

CREATE TABLE approval_decisions (
    id BIGSERIAL PRIMARY KEY,
    approval_request_id BIGINT NOT NULL REFERENCES approval_requests(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    level_number INT NOT NULL,
    decision VARCHAR(30) NOT NULL,
    actor_email VARCHAR(255) NOT NULL,
    actor_role VARCHAR(60) NOT NULL,
    delegated_from_email VARCHAR(255),
    comments TEXT,
    rejection_reason TEXT,
    decided_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_apd_request ON approval_decisions(approval_request_id);

-- 5. Interview & Assessment Automation Tracking
CREATE TABLE interview_assessment_assignments (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    execution_id BIGINT REFERENCES workflow_runs(id) ON DELETE SET NULL,
    application_id BIGINT REFERENCES candidate_applications(id) ON DELETE SET NULL,
    assignment_type VARCHAR(30) NOT NULL,
    interview_id BIGINT REFERENCES interviews(id) ON DELETE SET NULL,
    assessment_id BIGINT REFERENCES assessments(id) ON DELETE SET NULL,
    candidate_email VARCHAR(255) NOT NULL,
    panel_emails VARCHAR(500),
    evaluator_email VARCHAR(255),
    status VARCHAR(40) NOT NULL DEFAULT 'ASSIGNED',
    due_at TIMESTAMP WITH TIME ZONE,
    feedback_submitted BOOLEAN NOT NULL DEFAULT FALSE,
    escalated BOOLEAN NOT NULL DEFAULT FALSE,
    notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_iaa_org_status ON interview_assessment_assignments(organization_id, status, due_at);

-- 6. Reusable Communication Templates & Honest Delivery Tracking
CREATE TABLE communication_templates (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    template_key VARCHAR(80) NOT NULL,
    name VARCHAR(200) NOT NULL,
    channel VARCHAR(30) NOT NULL DEFAULT 'IN_APP',
    category VARCHAR(60) NOT NULL,
    subject_template VARCHAR(255) NOT NULL,
    body_template TEXT NOT NULL,
    allowed_variables VARCHAR(500) NOT NULL DEFAULT 'candidateName,jobTitle,stageName,dueDate,organizationName',
    version INT NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_by_email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (organization_id, template_key, version)
);

CREATE INDEX idx_ct_org_key ON communication_templates(organization_id, template_key, status);

CREATE TABLE communication_deliveries (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    template_id BIGINT REFERENCES communication_templates(id) ON DELETE SET NULL,
    execution_id BIGINT REFERENCES workflow_runs(id) ON DELETE SET NULL,
    channel VARCHAR(30) NOT NULL,
    recipient_email VARCHAR(255) NOT NULL,
    recipient_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    subject_rendered VARCHAR(255) NOT NULL,
    body_rendered TEXT NOT NULL,
    status VARCHAR(40) NOT NULL,
    attempt_count INT NOT NULL DEFAULT 1,
    provider_response TEXT,
    error_message TEXT,
    delivered_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_cd_org_status ON communication_deliveries(organization_id, status, created_at);

-- 7. SLA & Escalation Engine
CREATE TABLE escalation_policies (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    target_type VARCHAR(60) NOT NULL,
    sla_hours INT NOT NULL DEFAULT 48,
    reminder_interval_hours INT NOT NULL DEFAULT 12,
    escalate_to_role VARCHAR(50) NOT NULL DEFAULT 'ORG_ADMIN',
    escalate_to_email VARCHAR(255),
    notify_channels VARCHAR(100) NOT NULL DEFAULT 'IN_APP',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_email VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_ep_org_target ON escalation_policies(organization_id, target_type, enabled);

CREATE TABLE escalation_histories (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    policy_id BIGINT REFERENCES escalation_policies(id) ON DELETE SET NULL,
    execution_id BIGINT REFERENCES workflow_runs(id) ON DELETE SET NULL,
    target_type VARCHAR(60) NOT NULL,
    target_id VARCHAR(100) NOT NULL,
    target_label VARCHAR(255) NOT NULL,
    due_at TIMESTAMP WITH TIME ZONE,
    overdue_minutes BIGINT NOT NULL DEFAULT 0,
    escalated_to_email VARCHAR(255) NOT NULL,
    action_taken VARCHAR(255) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'NOTIFIED',
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_eh_org_status ON escalation_histories(organization_id, status, created_at);

-- 8. Dedicated Phase 18 Workflow Audit Trail
CREATE TABLE workflow_audit_events (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    actor_email VARCHAR(255) NOT NULL,
    category VARCHAR(60) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    resource_type VARCHAR(80) NOT NULL,
    resource_id VARCHAR(100),
    severity VARCHAR(20) NOT NULL DEFAULT 'INFO',
    details TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_wae_org_created ON workflow_audit_events(organization_id, created_at);

-- 9. Default Enterprise Seed Data for Organization #1 (HireFlow Enterprise Demo)
INSERT INTO recruitment_workflows (
    organization_id, name, slug, description, category, status, active_version, published_version, default_job_type, created_by_email, updated_by_email
) VALUES (
    1,
    'Standard Engineering Hiring Operations Workflow',
    'standard-engineering-hiring',
    'End-to-end engineering hiring workflow enforcing human decision gates, coding assessment review, technical interviews, and hiring manager approval.',
    'HIRING_PIPELINE',
    'ACTIVE',
    1,
    1,
    'FULL_TIME',
    'system@hireflow.local',
    'system@hireflow.local'
);

INSERT INTO workflow_versions (
    workflow_id, organization_id, version_number, status, change_notes, definition_checksum, is_valid, validation_summary, published_at, published_by_email
)
SELECT id, 1, 1, 'PUBLISHED', 'Initial verified enterprise hiring pipeline', 'v1-standard-engineering-seed', TRUE, 'Validated START -> stages -> APPROVAL -> MANUAL_DECISION -> END path', CURRENT_TIMESTAMP, 'system@hireflow.local'
FROM recruitment_workflows WHERE organization_id = 1 AND slug = 'standard-engineering-hiring';

INSERT INTO workflow_nodes (
    workflow_version_id, organization_id, node_key, node_type, label, description, stage_order, position_x, position_y,
    allowed_roles, entry_conditions_json, exit_conditions_json, action_config_json, sla_hours, timeout_hours, max_retries, requires_human_decision
)
SELECT v.id, 1, n.node_key, n.node_type, n.label, n.description, n.stage_order, n.pos_x, n.pos_y,
       n.allowed_roles, '[]', '[]', n.action_cfg, n.sla_h, n.to_h, 2, n.human_req
FROM workflow_versions v
JOIN recruitment_workflows w ON v.workflow_id = w.id
JOIN (
    SELECT 'start' AS node_key, 'START' AS node_type, 'Workflow Entry' AS label, 'Triggered on verified recruitment event' AS description, 1 AS stage_order, 60 AS pos_x, 120 AS pos_y, 'ORG_ADMIN,RECRUITER,HIRING_MANAGER' AS allowed_roles, '{}' AS action_cfg, 24 AS sla_h, 48 AS to_h, FALSE AS human_req
    UNION ALL SELECT 'app_received', 'APPLICATION_RECEIVED', 'Application Intake', 'Validate tenant ownership and notify recruiter intake team', 2, 240, 120, 'RECRUITER,ORG_ADMIN', '{"templateKey":"APPLICATION_RECEIVED_INAPP"}', 24, 48, FALSE
    UNION ALL SELECT 'resume_review', 'RESUME_REVIEW', 'Resume Review', 'Assign resume review task to recruiter (human-verified)', 3, 420, 120, 'RECRUITER,HIRING_MANAGER', '{"assignRole":"RECRUITER"}', 48, 72, FALSE
    UNION ALL SELECT 'coding_assess', 'CODING_ASSESSMENT', 'Coding Assessment', 'Track coding challenge completion and evaluator review', 4, 600, 120, 'RECRUITER,INTERVIEWER', '{"assessmentCategory":"CODING"}', 72, 96, FALSE
    UNION ALL SELECT 'tech_interview', 'TECHNICAL_INTERVIEW', 'Technical Interview', 'Schedule panel interview using verified interviewer availability', 5, 780, 120, 'INTERVIEWER,RECRUITER,HIRING_MANAGER', '{"panelSize":2}', 48, 72, FALSE
    UNION ALL SELECT 'hm_approval', 'APPROVAL', 'Hiring Manager & Offer Approval', 'Requires sequential authorized approval before offer prep', 6, 960, 120, 'HIRING_MANAGER,ORG_ADMIN', '{"approvalType":"HIRING_MANAGER_APPROVAL"}', 48, 96, TRUE
    UNION ALL SELECT 'manual_decision', 'MANUAL_DECISION', 'Final Human Hiring Decision', 'Explicit recruiter / hiring manager final decision gate (never automated)', 7, 1140, 120, 'HIRING_MANAGER,ORG_ADMIN', '{}', 48, 96, TRUE
    UNION ALL SELECT 'end', 'END', 'Workflow Completed', 'Final audited completion node', 8, 1320, 120, 'ORG_ADMIN,RECRUITER,HIRING_MANAGER', '{}', 24, 48, FALSE
) n ON 1=1
WHERE w.organization_id = 1 AND w.slug = 'standard-engineering-hiring' AND v.version_number = 1;

INSERT INTO workflow_connections (
    workflow_version_id, organization_id, source_node_key, target_node_key, condition_label, condition_rule_json, priority_order
)
SELECT v.id, 1, c.src, c.tgt, c.lbl, NULL, c.prio
FROM workflow_versions v
JOIN recruitment_workflows w ON v.workflow_id = w.id
JOIN (
    SELECT 'start' AS src, 'app_received' AS tgt, 'On Trigger' AS lbl, 1 AS prio
    UNION ALL SELECT 'app_received', 'resume_review', 'Intake Logged', 2
    UNION ALL SELECT 'resume_review', 'coding_assess', 'Review Complete', 3
    UNION ALL SELECT 'coding_assess', 'tech_interview', 'Evaluation Logged', 4
    UNION ALL SELECT 'tech_interview', 'hm_approval', 'Interview Feedback Submitted', 5
    UNION ALL SELECT 'hm_approval', 'manual_decision', 'Approval Granted', 6
    UNION ALL SELECT 'manual_decision', 'end', 'Decision Recorded', 7
) c ON 1=1
WHERE w.organization_id = 1 AND w.slug = 'standard-engineering-hiring' AND v.version_number = 1;

INSERT INTO workflow_rules (
    organization_id, workflow_id, name, rule_category, trigger_event, condition_field, condition_operator, condition_value,
    action_type, action_config_json, requires_human_approval, priority_order, enabled, created_by_email
)
SELECT w.organization_id, w.id, 'Notify Recruiter on New Application', 'APPLICATION_ROUTING', 'APPLICATION_SUBMITTED',
       'application.stage', 'EQUALS', 'APPLIED', 'CREATE_TASK', '{"title":"Review new candidate application"}',
       FALSE, 1, TRUE, 'system@hireflow.local'
FROM recruitment_workflows w WHERE w.organization_id = 1 AND w.slug = 'standard-engineering-hiring';

INSERT INTO approval_workflows (
    organization_id, name, approval_type, approval_mode, levels_json, sla_hours, allow_delegation, enabled, created_by_email
) VALUES
(1, 'Multi-Level Offer Approval Chain', 'OFFER_APPROVAL', 'SEQUENTIAL',
 '[{"level":1,"role":"RECRUITER","slaHours":24},{"level":2,"role":"HIRING_MANAGER","slaHours":24},{"level":3,"role":"ORG_ADMIN","slaHours":48}]',
 72, TRUE, TRUE, 'system@hireflow.local'),
(1, 'Hiring Manager Shortlist Approval', 'HIRING_MANAGER_APPROVAL', 'SINGLE_LEVEL',
 '[{"level":1,"role":"HIRING_MANAGER","slaHours":48}]',
 48, TRUE, TRUE, 'system@hireflow.local');

INSERT INTO escalation_policies (
    organization_id, name, target_type, sla_hours, reminder_interval_hours, escalate_to_role, escalate_to_email, notify_channels, enabled, created_by_email
) VALUES
(1, 'Interview Feedback 24h SLA', 'INTERVIEW_FEEDBACK', 24, 6, 'HIRING_MANAGER', 'admin@hireflow.local', 'IN_APP', TRUE, 'system@hireflow.local'),
(1, 'Approval Request 48h SLA', 'APPROVAL_SLA', 48, 12, 'ORG_ADMIN', 'admin@hireflow.local', 'IN_APP', TRUE, 'system@hireflow.local'),
(1, 'Assessment Evaluation 48h SLA', 'ASSESSMENT_EVALUATION', 48, 12, 'RECRUITER', 'admin@hireflow.local', 'IN_APP', TRUE, 'system@hireflow.local');

INSERT INTO communication_templates (
    organization_id, template_key, name, channel, category, subject_template, body_template, allowed_variables, version, status, created_by_email
) VALUES
(1, 'APPLICATION_RECEIVED_INAPP', 'Application Received Notification', 'IN_APP', 'RECRUITER_NOTIFICATION',
 'New application for {{jobTitle}}',
 'Candidate {{candidateName}} submitted an application for {{jobTitle}} at {{organizationName}} (Stage: {{stageName}}).',
 'candidateName,jobTitle,stageName,organizationName', 1, 'ACTIVE', 'system@hireflow.local'),
(1, 'INTERVIEW_REMINDER_EMAIL', 'Interview Reminder Email Template', 'EMAIL', 'INTERVIEW_REMINDER',
 'Upcoming Interview Reminder: {{jobTitle}}',
 'Hello {{candidateName}}, your technical interview for {{jobTitle}} at {{organizationName}} is scheduled with due window {{dueDate}}.',
 'candidateName,jobTitle,dueDate,organizationName', 1, 'ACTIVE', 'system@hireflow.local'),
(1, 'APPROVAL_REQUIRED_INAPP', 'Approval Action Required', 'IN_APP', 'APPROVAL_NOTIFICATION',
 'Approval needed for {{candidateName}} ({{jobTitle}})',
 'A workflow step for {{candidateName}} in stage {{stageName}} requires your authorized approval by {{dueDate}}.',
 'candidateName,jobTitle,stageName,dueDate,organizationName', 1, 'ACTIVE', 'system@hireflow.local');
