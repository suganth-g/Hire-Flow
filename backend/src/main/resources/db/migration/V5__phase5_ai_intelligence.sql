-- Phase 5: AI-Powered Interview Intelligence

CREATE TABLE ai_provider_configs (
    id BIGSERIAL PRIMARY KEY,
    provider_name VARCHAR(60) NOT NULL UNIQUE,
    model_name VARCHAR(100) NOT NULL,
    endpoint_url VARCHAR(500),
    api_key_env_var VARCHAR(100) NOT NULL DEFAULT 'AI_API_KEY',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    max_tokens INT NOT NULL DEFAULT 2048,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO ai_provider_configs (provider_name, model_name, endpoint_url, api_key_env_var, enabled) VALUES
('OPENAI_COMPATIBLE', 'gpt-4o-mini', 'https://api.openai.com/v1/chat/completions', 'AI_API_KEY', TRUE);

CREATE TABLE ai_processing_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_type VARCHAR(60) NOT NULL,
    reference_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    error_message TEXT,
    requested_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE ai_interview_summaries (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    version INT NOT NULL DEFAULT 1,
    overview TEXT NOT NULL,
    topics_discussed TEXT,
    technical_strengths TEXT,
    improvement_areas TEXT,
    recommended_next_steps TEXT,
    ai_generated BOOLEAN NOT NULL DEFAULT TRUE,
    edited_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE interview_transcripts (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL UNIQUE REFERENCES interviews(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_CONFIGURED',
    provider VARCHAR(60),
    consent_verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE interview_transcript_segments (
    id BIGSERIAL PRIMARY KEY,
    transcript_id BIGINT NOT NULL REFERENCES interview_transcripts(id) ON DELETE CASCADE,
    speaker_name VARCHAR(150),
    start_seconds INT NOT NULL DEFAULT 0,
    content TEXT NOT NULL
);

CREATE TABLE ai_code_analyses (
    id BIGSERIAL PRIMARY KEY,
    submission_id BIGINT NOT NULL UNIQUE REFERENCES code_submissions(id) ON DELETE CASCADE,
    code_quality_summary TEXT NOT NULL,
    time_complexity VARCHAR(100),
    space_complexity VARCHAR(100),
    test_analysis TEXT,
    suggested_improvements TEXT,
    ai_generated BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE candidate_skill_profiles (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    skill_name VARCHAR(100) NOT NULL,
    evidence_source VARCHAR(100) NOT NULL,
    observations TEXT,
    confidence_level VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    last_evaluated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, skill_name)
);

CREATE TABLE ai_generated_questions (
    id BIGSERIAL PRIMARY KEY,
    job_role VARCHAR(100) NOT NULL,
    topic VARCHAR(100) NOT NULL,
    difficulty VARCHAR(30) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    expected_answer TEXT,
    evaluation_rubric TEXT,
    created_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE candidate_feedback_reports (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    summary TEXT NOT NULL,
    strengths TEXT,
    areas_to_improve TEXT,
    plan_7_days TEXT,
    plan_30_days TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE ai_copilot_suggestions (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    topic VARCHAR(100) NOT NULL,
    suggestion_type VARCHAR(50) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE ai_generated_reports (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    report_type VARCHAR(60) NOT NULL,
    content TEXT NOT NULL,
    generated_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE ai_usage_logs (
    id BIGSERIAL PRIMARY KEY,
    provider_name VARCHAR(60) NOT NULL,
    feature_name VARCHAR(80) NOT NULL,
    tokens_used INT NOT NULL DEFAULT 0,
    success BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE ai_knowledge_documents (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    category VARCHAR(100) NOT NULL,
    content TEXT NOT NULL,
    uploaded_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
