-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V85.1
-- DOMAIN: BULK_JOB_MANAGEMENT
-- DESCRIPTION: Module 30 - Bulk Job Import, Export, Validation & Duplicate Detection
-- AUTHOR: HirrApp Database Engineering Team
-- ============================================================================

-- 1. Create table for Bulk Job Batches
CREATE TABLE IF NOT EXISTS bulk_job_batches (
    id BIGSERIAL PRIMARY KEY,
    batch_reference VARCHAR(64) NOT NULL UNIQUE,
    operation_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    import_mode VARCHAR(50) NOT NULL DEFAULT 'VALIDATE_ONLY',
    company_id BIGINT,
    user_id BIGINT,
    actor_email VARCHAR(255),
    original_file_name VARCHAR(255),
    file_size_bytes BIGINT DEFAULT 0,
    total_rows INT NOT NULL DEFAULT 0,
    valid_rows INT NOT NULL DEFAULT 0,
    invalid_rows INT NOT NULL DEFAULT 0,
    duplicate_rows INT NOT NULL DEFAULT 0,
    processed_rows INT NOT NULL DEFAULT 0,
    success_rows INT NOT NULL DEFAULT 0,
    failed_rows INT NOT NULL DEFAULT 0,
    skipped_rows INT NOT NULL DEFAULT 0,
    summary_json TEXT,
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_bulk_job_batches_ref ON bulk_job_batches(batch_reference);
CREATE INDEX IF NOT EXISTS idx_bulk_job_batches_company ON bulk_job_batches(company_id);
CREATE INDEX IF NOT EXISTS idx_bulk_job_batches_user ON bulk_job_batches(user_id);
CREATE INDEX IF NOT EXISTS idx_bulk_job_batches_status ON bulk_job_batches(status);
CREATE INDEX IF NOT EXISTS idx_bulk_job_batches_created_at ON bulk_job_batches(created_at DESC);

-- 2. Create table for Bulk Job Row-Level Processing Results
CREATE TABLE IF NOT EXISTS bulk_job_row_results (
    id BIGSERIAL PRIMARY KEY,
    batch_id BIGINT NOT NULL,
    row_number INT NOT NULL,
    job_title VARCHAR(255),
    status VARCHAR(50) NOT NULL,
    duplicate_match_level VARCHAR(50) NOT NULL DEFAULT 'NONE',
    duplicate_reason VARCHAR(1000),
    created_job_id BIGINT,
    validation_errors_json TEXT,
    warnings_json TEXT,
    raw_data_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_bulk_job_rows_batch_id ON bulk_job_row_results(batch_id);
CREATE INDEX IF NOT EXISTS idx_bulk_job_rows_status ON bulk_job_row_results(status);
CREATE INDEX IF NOT EXISTS idx_bulk_job_rows_created_job ON bulk_job_row_results(created_job_id);
