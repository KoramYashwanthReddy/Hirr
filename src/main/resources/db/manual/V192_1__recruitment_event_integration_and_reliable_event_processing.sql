-- =============================================================================
-- Migration: V192_1__recruitment_event_integration_and_reliable_event_processing.sql
-- Module 32: Recruitment Event Integration & Reliable Event Processing
-- Phase 4 — Resume Intelligence & Recruitment Pipeline Integration
-- =============================================================================

-- 1. CREATE RECRUITMENT EVENT FAILURES TABLE (DEAD-LETTER & QUARANTINE)
-- =============================================================================
CREATE TABLE IF NOT EXISTS recruitment_event_failures (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(128) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id BIGINT,
    tenant_id VARCHAR(64),
    failure_classification VARCHAR(32) NOT NULL,
    error_message TEXT NOT NULL,
    stack_trace TEXT,
    attempt_count INT NOT NULL DEFAULT 1,
    payload_snapshot TEXT,
    correlation_id VARCHAR(128),
    resolved BOOLEAN NOT NULL DEFAULT FALSE,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    resolution_notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_event_fail_event_id ON recruitment_event_failures(event_id);
CREATE INDEX IF NOT EXISTS idx_ref_event_fail_type ON recruitment_event_failures(event_type);
CREATE INDEX IF NOT EXISTS idx_ref_event_fail_tenant ON recruitment_event_failures(tenant_id);
CREATE INDEX IF NOT EXISTS idx_ref_event_fail_resolved ON recruitment_event_failures(resolved);
CREATE INDEX IF NOT EXISTS idx_ref_event_fail_created ON recruitment_event_failures(created_at);

-- 2. RECORD SCHEMA MIGRATION INTO REFERRAL CATALOG
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank,
    version_script,
    module_number,
    description,
    checksum,
    installed_by,
    execution_time_ms,
    success
) VALUES (
    29,
    'V192_1__recruitment_event_integration_and_reliable_event_processing.sql',
    32,
    'Module 32 — Recruitment Event Integration & Reliable Event Processing schema',
    'sha256_v192_recruitment_event_integration',
    'SYSTEM',
    0,
    TRUE
) ON CONFLICT (version_rank) DO UPDATE SET
    version_script = EXCLUDED.version_script,
    module_number = EXCLUDED.module_number,
    description = EXCLUDED.description,
    success = EXCLUDED.success;

