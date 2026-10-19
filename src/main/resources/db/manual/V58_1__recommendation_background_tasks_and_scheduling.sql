-- Module 29: Recommendation Background Tasks, Scheduling & Refresh Management
-- Idempotent DDL script for PostgreSQL 18.4

CREATE TABLE IF NOT EXISTS recommendation_background_tasks (
    id BIGSERIAL PRIMARY KEY,
    task_id VARCHAR(64) NOT NULL UNIQUE,
    task_type VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'QUEUED',
    priority INT NOT NULL DEFAULT 5,
    user_id BIGINT,
    company_id BIGINT,
    job_id BIGINT,
    reference_id VARCHAR(100),
    payload_json TEXT,
    idempotency_key VARCHAR(255) UNIQUE,
    correlation_id VARCHAR(64),
    source_data_version BIGINT DEFAULT 1,
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    scheduled_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    lease_token VARCHAR(64),
    lease_expires_at TIMESTAMP WITHOUT TIME ZONE,
    claimed_by VARCHAR(100),
    failure_category VARCHAR(50),
    failure_message TEXT,
    version BIGINT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_task_id ON recommendation_background_tasks (task_id);
CREATE INDEX IF NOT EXISTS idx_rec_task_status_sched ON recommendation_background_tasks (status, scheduled_at);
CREATE INDEX IF NOT EXISTS idx_rec_task_status_lease ON recommendation_background_tasks (status, lease_expires_at);
CREATE INDEX IF NOT EXISTS idx_rec_task_user ON recommendation_background_tasks (user_id);
CREATE INDEX IF NOT EXISTS idx_rec_task_company ON recommendation_background_tasks (company_id);
CREATE INDEX IF NOT EXISTS idx_rec_task_idemp ON recommendation_background_tasks (idempotency_key);
CREATE INDEX IF NOT EXISTS idx_rec_task_type_status ON recommendation_background_tasks (task_type, status);
