-- Phase 6: Advanced Analytics & AI Recommendations

CREATE TABLE recommendation_records (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    reason TEXT NOT NULL,
    supporting_evidence TEXT,
    learning_objective TEXT,
    difficulty VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    estimated_minutes INT NOT NULL DEFAULT 30,
    related_skill VARCHAR(100) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_recommendations_user ON recommendation_records(user_id);

CREATE TABLE analytics_reports (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    category VARCHAR(80) NOT NULL,
    date_range VARCHAR(50) NOT NULL DEFAULT 'LAST_30_DAYS',
    created_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE scheduled_report_configs (
    id BIGSERIAL PRIMARY KEY,
    report_id BIGINT NOT NULL REFERENCES analytics_reports(id) ON DELETE CASCADE,
    frequency VARCHAR(30) NOT NULL DEFAULT 'WEEKLY',
    recipient_email VARCHAR(255) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    last_run_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
