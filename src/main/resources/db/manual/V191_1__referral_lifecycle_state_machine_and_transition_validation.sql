-- =============================================================================
-- Migration: V191_1__referral_lifecycle_state_machine_and_transition_validation.sql
-- Module 31: Referral Lifecycle State Machine & Transition Validation
-- Phase 4 — Resume Intelligence & Recruitment Pipeline Integration
-- =============================================================================

-- 1. ADD LIFECYCLE AND OPTIMISTIC LOCKING COLUMNS TO REFERRAL SUBMISSIONS
-- =============================================================================
ALTER TABLE referral_submissions 
    ADD COLUMN IF NOT EXISTS lifecycle_status VARCHAR(32) NOT NULL DEFAULT 'SUBMITTED',
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_ref_sub_lifecycle ON referral_submissions(lifecycle_status);
CREATE INDEX IF NOT EXISTS idx_ref_sub_company_lifecycle ON referral_submissions(company_id, lifecycle_status);

-- 2. CREATE REFERRAL LIFECYCLE HISTORY TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_lifecycle_history (
    id BIGSERIAL PRIMARY KEY,
    referral_submission_id BIGINT NOT NULL REFERENCES referral_submissions(id) ON DELETE CASCADE,
    transition_id VARCHAR(64) NOT NULL,
    from_state VARCHAR(32) NOT NULL,
    to_state VARCHAR(32) NOT NULL,
    actor_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    actor_role VARCHAR(32) NOT NULL,
    reason TEXT,
    correlation_id VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(128),
    metadata TEXT,
    occurred_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rlh_submission ON referral_lifecycle_history(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_rlh_occurred ON referral_lifecycle_history(occurred_at);
CREATE INDEX IF NOT EXISTS idx_rlh_idempotency ON referral_lifecycle_history(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_rlh_transition ON referral_lifecycle_history(transition_id);

-- 3. RECORD SCHEMA MIGRATION INTO REFERRAL CATALOG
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
    28,
    'V191_1__referral_lifecycle_state_machine_and_transition_validation.sql',
    31,
    'Module 31 — Referral Lifecycle State Machine & Transition Validation schema',
    'sha256_v191_1_referral_lifecycle_state_machine',
    'SYSTEM',
    0,
    TRUE
) ON CONFLICT (version_rank) DO UPDATE SET
    version_script = EXCLUDED.version_script,
    module_number = EXCLUDED.module_number,
    description = EXCLUDED.description,
    success = EXCLUDED.success;

