-- =============================================================================
-- HIRRAPP MODULE 74: Referral Link Creation, Sharing Drawer & Campaign Discovery UI
-- Version: V220_13
-- Module: 74 of 99 (Phase 8 — Advanced Referral User Experiences)
-- Description:
--   1. Performance composite index on referral_links for fast candidate-specific
--      link retrieval and duplicate prevention.
--   2. Performance index on referral_campaigns for active campaign discovery
--      and date-boundary evaluation.
--   3. Schema migration registry entry for Module 74 (V220_13).
-- =============================================================================

CREATE INDEX IF NOT EXISTS idx_ref_links_referrer_camp_status
    ON referral_links(referrer_user_id, campaign_id, status);

CREATE INDEX IF NOT EXISTS idx_ref_campaigns_status_active_dates
    ON referral_campaigns(status, start_date, end_date);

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
    70,
    'V220_13',
    74,
    'Referral Link Creation, Sharing Drawer & Campaign Discovery UI',
    'V220_13__referral_link_creation_sharing_drawer_and_campaign_discovery.sql',
    'SHA256:V220_13_REFERRAL_LINK_CREATION_SHARING_DRAWER_MODULE_74',
    CURRENT_USER,
    25,
    TRUE
) ON CONFLICT (version_code) DO NOTHING;

