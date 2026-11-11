-- =============================================================================
-- Migration: V195_1__candidate_rejection_withdrawal_cancellation_and_early_termination.sql
-- Module 35: Candidate Rejection, Withdrawal, Cancellation & Early Termination Handling
-- Phase 4 — Resume Intelligence & Recruitment Pipeline Integration
-- =============================================================================

-- 1. CREATE RECRUITMENT OUTCOMES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_recruitment_outcomes (
    id BIGSERIAL PRIMARY KEY,
    target_entity_type VARCHAR(32) NOT NULL,
    target_entity_id BIGINT NOT NULL,
    job_application_id BIGINT NOT NULL,
    referral_submission_id BIGINT,
    company_id BIGINT NOT NULL,
    candidate_user_id BIGINT NOT NULL,
    outcome_category VARCHAR(64) NOT NULL,
    previous_state VARCHAR(64) NOT NULL,
    resulting_state VARCHAR(64) NOT NULL,
    outcome_source VARCHAR(64) NOT NULL DEFAULT 'RECRUITER',
    reason_category VARCHAR(64) NOT NULL DEFAULT 'OTHER',
    reason_details TEXT,
    policy_version VARCHAR(32) NOT NULL DEFAULT 'v1',
    effective_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verification_status VARCHAR(40) NOT NULL DEFAULT 'VERIFIED',
    evidence_reference VARCHAR(255),
    referral_impact_status VARCHAR(64) NOT NULL DEFAULT 'NONE',
    actor_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    is_correction BOOLEAN NOT NULL DEFAULT FALSE,
    corrected_outcome_id BIGINT,
    idempotency_key VARCHAR(128) UNIQUE,
    correlation_id VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_rec_out_app ON referral_recruitment_outcomes(job_application_id);
CREATE INDEX IF NOT EXISTS idx_ref_rec_out_sub ON referral_recruitment_outcomes(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_rec_out_comp_cat ON referral_recruitment_outcomes(company_id, outcome_category);
CREATE INDEX IF NOT EXISTS idx_ref_rec_out_target ON referral_recruitment_outcomes(target_entity_type, target_entity_id);
CREATE INDEX IF NOT EXISTS idx_ref_rec_out_idem ON referral_recruitment_outcomes(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_ref_rec_out_created ON referral_recruitment_outcomes(created_at);

-- 2. CREATE EARLY TERMINATIONS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_early_terminations (
    id BIGSERIAL PRIMARY KEY,
    job_application_id BIGINT NOT NULL,
    referral_submission_id BIGINT NOT NULL REFERENCES referral_submissions(id) ON DELETE CASCADE,
    joining_confirmation_id BIGINT NOT NULL REFERENCES referral_joining_confirmations(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL,
    candidate_user_id BIGINT NOT NULL,
    joining_date DATE NOT NULL,
    termination_date DATE NOT NULL,
    days_employed INT NOT NULL,
    required_retention_days INT NOT NULL DEFAULT 90,
    retention_period_met BOOLEAN NOT NULL DEFAULT FALSE,
    termination_reason_category VARCHAR(64) NOT NULL DEFAULT 'EARLY_RESIGNATION',
    termination_details TEXT,
    evidence_reference VARCHAR(255),
    verification_status VARCHAR(40) NOT NULL DEFAULT 'REQUIRES_REVIEW',
    reward_policy_impact VARCHAR(64) NOT NULL DEFAULT 'RETENTION_FAILED_REVIEW_REQUESTED',
    reported_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reviewed_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    review_notes TEXT,
    idempotency_key VARCHAR(128) UNIQUE,
    correlation_id VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ref_early_term_joining UNIQUE (joining_confirmation_id)
);

CREATE INDEX IF NOT EXISTS idx_ref_early_term_app ON referral_early_terminations(job_application_id);
CREATE INDEX IF NOT EXISTS idx_ref_early_term_sub ON referral_early_terminations(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_early_term_comp_status ON referral_early_terminations(company_id, verification_status);
CREATE INDEX IF NOT EXISTS idx_ref_early_term_idem ON referral_early_terminations(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_ref_early_term_created ON referral_early_terminations(created_at);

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
    32,
    'V195_1__candidate_rejection_withdrawal_cancellation_and_early_termination.sql',
    35,
    'Module 35 — Candidate Rejection, Withdrawal, Cancellation & Early Termination Handling schema',
    'sha256_v195_candidate_rejection_withdrawal',
    'SYSTEM',
    0,
    TRUE
) ON CONFLICT (version_rank) DO UPDATE SET
    version_script = EXCLUDED.version_script,
    module_number = EXCLUDED.module_number,
    description = EXCLUDED.description,
    success = EXCLUDED.success;

