-- =============================================================================
-- HIRRAPP MODULE 75: Referral Progress Tracker & Candidate Lifecycle Visualization
-- Version: V220_14
-- Module: 75 of 99 (Phase 8 — Advanced Referral User Experiences)
-- Description:
--   1. Performance index on referral_lifecycle_history for timeline generation
--      and milestone progression ordering.
--   2. Schema migration registry entry for Module 75 (V220_14).
-- =============================================================================

CREATE INDEX IF NOT EXISTS idx_ref_lifecycle_sub_occurred
    ON referral_lifecycle_history(referral_submission_id, occurred_at ASC);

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
    71,
    'V220_14',
    75,
    'Referral Progress Tracker & Candidate Lifecycle Visualization',
    'V220_14__referral_progress_tracker_and_lifecycle_visualization.sql',
    'SHA256:V220_14_REFERRAL_PROGRESS_TRACKER_LIFECYCLE_MODULE_75',
    CURRENT_USER,
    25,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

