-- PostgreSQL 16 OPTIONAL Advanced Indexing & Partitioning Templates
-- DO NOT add blindly to Flyway V11 without verifying actual row counts (>10M rows)
-- and running EXPLAIN (ANALYZE, BUFFERS) on staging PostgreSQL 16!

-- 1. Enable query performance monitoring extension (requires superuser/RDS parameter group)
-- CREATE EXTENSION IF NOT EXISTS pg_stat_statements;

-- 2. Partial indexes for hot active workloads (PostgreSQL-only syntax)
-- CREATE INDEX CONCURRENTLY idx_notifications_unread_fast
--     ON notifications (user_id, created_at DESC)
--     WHERE is_read = FALSE;
--
-- CREATE INDEX CONCURRENTLY idx_ai_queue_runnable
--     ON ai_job_queue (priority_rank, created_at)
--     WHERE status IN ('QUEUED', 'RETRYING');
--
-- CREATE INDEX CONCURRENTLY idx_jobs_published_org
--     ON job_postings (organization_id, created_at DESC)
--     WHERE status = 'PUBLISHED';

-- 3. BRIN index template for append-only high-volume audit_logs / ai_executions / service_health_records
-- CREATE INDEX CONCURRENTLY idx_audit_logs_created_brin
--     ON audit_logs USING BRIN (created_at);
-- CREATE INDEX CONCURRENTLY idx_ai_executions_created_brin
--     ON ai_executions USING BRIN (created_at);

-- 4. Monthly RANGE partitioning template for audit_logs (>10M rows threshold)
-- CREATE TABLE audit_logs_partitioned (
--     id BIGSERIAL,
--     organization_id BIGINT,
--     actor_email VARCHAR(255) NOT NULL,
--     action VARCHAR(100) NOT NULL,
--     resource_type VARCHAR(80) NOT NULL,
--     resource_id VARCHAR(100),
--     created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
--     PRIMARY KEY (id, created_at)
-- ) PARTITION BY RANGE (created_at);
--
-- CREATE TABLE audit_logs_2026_12 PARTITION OF audit_logs_partitioned
--     FOR VALUES FROM ('2026-12-01') TO ('2027-01-01');
