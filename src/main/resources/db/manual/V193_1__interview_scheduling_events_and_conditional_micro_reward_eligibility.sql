-- =============================================================================
-- Migration: V193_1__interview_scheduling_events_and_conditional_micro_reward_eligibility.sql
-- Module 33: Interview Scheduling Events & Conditional Micro-Reward Eligibility
-- Phase 4 — Resume Intelligence & Recruitment Pipeline Integration
-- =============================================================================

-- 1. CREATE REFERRAL INTERVIEW REWARD ELIGIBILITIES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_interview_reward_eligibilities (
    id BIGSERIAL PRIMARY KEY,
    referral_submission_id BIGINT NOT NULL REFERENCES referral_submissions(id) ON DELETE CASCADE,
    job_application_id BIGINT NOT NULL,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    candidate_user_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    job_id BIGINT,
    qualifying_milestone VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_VALIDATION',
    decision_reason TEXT NOT NULL,
    rule_id BIGINT REFERENCES referral_bounty_rules(id) ON DELETE SET NULL,
    rule_version INT NOT NULL DEFAULT 1,
    reward_amount NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    source_event_id VARCHAR(128),
    idempotency_key VARCHAR(128),
    correlation_id VARCHAR(128),
    review_notes TEXT,
    reviewed_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ref_int_rew_milestone UNIQUE (referral_submission_id, interview_id, qualifying_milestone)
);

CREATE INDEX IF NOT EXISTS idx_ref_int_rew_sub ON referral_interview_reward_eligibilities(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_int_rew_app ON referral_interview_reward_eligibilities(job_application_id);
CREATE INDEX IF NOT EXISTS idx_ref_int_rew_interview ON referral_interview_reward_eligibilities(interview_id);
CREATE INDEX IF NOT EXISTS idx_ref_int_rew_company_status ON referral_interview_reward_eligibilities(company_id, status);
CREATE INDEX IF NOT EXISTS idx_ref_int_rew_candidate ON referral_interview_reward_eligibilities(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_int_rew_idem ON referral_interview_reward_eligibilities(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_ref_int_rew_created ON referral_interview_reward_eligibilities(created_at);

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
    30,
    'V193_1__interview_scheduling_events_and_conditional_micro_reward_eligibility.sql',
    33,
    'Module 33 — Interview Scheduling Events & Conditional Micro-Reward Eligibility schema',
    'sha256_v193_interview_scheduling_events',
    'SYSTEM',
    0,
    TRUE
) ON CONFLICT (version_rank) DO UPDATE SET
    version_script = EXCLUDED.version_script,
    module_number = EXCLUDED.module_number,
    description = EXCLUDED.description,
    success = EXCLUDED.success;

