-- ============================================================================
-- V157_1: Resume Intelligence Module 14 - Asynchronous Processing, Event Orchestration & Failure Recovery
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_processing_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_key VARCHAR(64) NOT NULL UNIQUE,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    workflow_type VARCHAR(50) NOT NULL DEFAULT 'STANDARD_PIPELINE',
    status VARCHAR(50) NOT NULL DEFAULT 'QUEUED',
    current_stage VARCHAR(50),
    progress_percentage INT NOT NULL DEFAULT 0,
    total_stages_count INT NOT NULL DEFAULT 12,
    completed_stages_count INT NOT NULL DEFAULT 0,
    retry_count INT NOT NULL DEFAULT 0,
    max_retries INT NOT NULL DEFAULT 3,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    last_error_category VARCHAR(50),
    last_error_message VARCHAR(1000),
    lease_worker_id VARCHAR(100),
    lease_expires_at TIMESTAMP WITHOUT TIME ZONE,
    is_cancelled BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_proc_job_status ON resume_processing_jobs(status);
CREATE INDEX IF NOT EXISTS idx_proc_job_version ON resume_processing_jobs(resume_version_id);
CREATE INDEX IF NOT EXISTS idx_proc_job_doc ON resume_processing_jobs(document_id);
CREATE INDEX IF NOT EXISTS idx_proc_job_candidate ON resume_processing_jobs(candidate_id);
CREATE INDEX IF NOT EXISTS idx_proc_job_key ON resume_processing_jobs(job_key);
CREATE INDEX IF NOT EXISTS idx_proc_job_retry ON resume_processing_jobs(status, next_retry_at);
CREATE INDEX IF NOT EXISTS idx_proc_job_lease ON resume_processing_jobs(lease_expires_at);

CREATE TABLE IF NOT EXISTS resume_processing_stages (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL REFERENCES resume_processing_jobs(id) ON DELETE CASCADE,
    stage_type VARCHAR(50) NOT NULL,
    sequence_order INT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    duration_ms BIGINT DEFAULT 0,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    error_message VARCHAR(1000),
    skip_reason VARCHAR(500),
    prerequisites_json TEXT,
    diagnostics_json TEXT,
    CONSTRAINT uk_proc_job_stage UNIQUE (job_id, stage_type)
);

CREATE INDEX IF NOT EXISTS idx_proc_stage_job ON resume_processing_stages(job_id);
CREATE INDEX IF NOT EXISTS idx_proc_stage_type ON resume_processing_stages(stage_type);
CREATE INDEX IF NOT EXISTS idx_proc_stage_status ON resume_processing_stages(status);

CREATE TABLE IF NOT EXISTS resume_processing_attempts (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL REFERENCES resume_processing_jobs(id) ON DELETE CASCADE,
    stage_type VARCHAR(50),
    attempt_number INT NOT NULL,
    status VARCHAR(50) NOT NULL,
    error_category VARCHAR(50),
    error_message VARCHAR(1000),
    duration_ms BIGINT DEFAULT 0,
    worker_id VARCHAR(100),
    executed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_proc_attempt_job ON resume_processing_attempts(job_id);
CREATE INDEX IF NOT EXISTS idx_proc_attempt_stage ON resume_processing_attempts(stage_type);
CREATE INDEX IF NOT EXISTS idx_proc_attempt_time ON resume_processing_attempts(executed_at);

