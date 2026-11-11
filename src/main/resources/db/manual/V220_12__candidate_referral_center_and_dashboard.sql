-- =============================================================================
-- HIRRAPP MODULE 73: Candidate Referral Center & Personalized Referral Dashboard
-- Version: V220_12
-- Module: 73 of 99 (Phase 8 — Advanced Referral User Experiences)
-- Description:
--   1. Performance indexes on referral_submissions for candidate personal
--      referral center queries and status aggregation.
--   2. Schema migration registry entry for Module 73 (V220_12).
-- =============================================================================

CREATE INDEX IF NOT EXISTS idx_ref_sub_referrer_created
    ON referral_submissions(referrer_user_id, submitted_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_sub_referrer_status
    ON referral_submissions(referrer_user_id, submission_status, submitted_at DESC);

-- REGISTER MIGRATION IN REFERRAL_SCHEMA_MIGRATIONS
INSERT INTO referral_schema_migrations (
    version_rank,
    version_code,
    module_number,
    description,
    script_name,
    checksum,
    installed_by,
    execution_time_ms,
    success
) VALUES (
    69,
    'V220_12',
    73,
    'Candidate Referral Center and Personalized Referral Dashboard',
    'V220_12__candidate_referral_center_and_dashboard.sql',
    'SHA256:V220_12_CANDIDATE_REFERRAL_CENTER_DASHBOARD_MODULE_73',
    CURRENT_USER,
    25,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

