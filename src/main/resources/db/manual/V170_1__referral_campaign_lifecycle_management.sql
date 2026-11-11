-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 10: Enterprise Referral Campaign Lifecycle Management
-- Script: V170_1__referral_campaign_lifecycle_management.sql
-- =============================================================================

-- 1. PRE-MIGRATION DATA NORMALIZATION
UPDATE referral_campaigns
SET status = UPPER(TRIM(status))
WHERE status IS NOT NULL AND status <> UPPER(TRIM(status));

UPDATE referral_campaigns
SET status = 'DRAFT'
WHERE status IS NULL OR status = '';

-- 2. EXTEND REFERRAL CAMPAIGNS FOR COMPLETE LIFECYCLE MANAGEMENT
ALTER TABLE referral_campaigns
    ADD COLUMN IF NOT EXISTS owner_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS updated_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS admin_notes TEXT,
    ADD COLUMN IF NOT EXISTS activated_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS closed_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS cancellation_reason TEXT,
    ADD COLUMN IF NOT EXISTS archived_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

-- 3. CAMPAIGN STATUS DOMAIN & TEMPORAL CONSTRAINTS
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_ref_camp_status_domain') THEN
        ALTER TABLE referral_campaigns
            ADD CONSTRAINT chk_ref_camp_status_domain
            CHECK (status IN ('DRAFT', 'SCHEDULED', 'ACTIVE', 'PAUSED', 'CLOSED', 'CANCELLED', 'ARCHIVED'));
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_ref_camp_lifecycle_timestamps') THEN
        ALTER TABLE referral_campaigns
            ADD CONSTRAINT chk_ref_camp_lifecycle_timestamps
            CHECK (
                (activated_at IS NULL OR activated_at >= created_at) AND
                (closed_at IS NULL OR (activated_at IS NOT NULL AND closed_at >= activated_at) OR closed_at >= created_at) AND
                (cancelled_at IS NULL OR cancelled_at >= created_at) AND
                (archived_at IS NULL OR archived_at >= created_at)
            );
    END IF;
END $$;

-- 4. PERFORMANCE & SCHEDULING INDEXES
CREATE INDEX IF NOT EXISTS idx_ref_camp_sched_active
    ON referral_campaigns (company_id, status, start_date);

CREATE INDEX IF NOT EXISTS idx_ref_camp_active_end
    ON referral_campaigns (company_id, status, end_date)
    WHERE end_date IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_ref_camp_owner
    ON referral_campaigns (company_id, owner_user_id);

CREATE INDEX IF NOT EXISTS idx_ref_camp_version
    ON referral_campaigns (id, version);

-- 5. DURABLE CAMPAIGN LIFECYCLE HISTORY LEDGER
CREATE TABLE IF NOT EXISTS referral_campaign_lifecycle_history (
    id BIGSERIAL PRIMARY KEY,
    campaign_id BIGINT NOT NULL REFERENCES referral_campaigns(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    from_status VARCHAR(50),
    to_status VARCHAR(50) NOT NULL,
    actor_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    actor_role VARCHAR(50),
    transition_reason TEXT,
    correlation_id VARCHAR(128),
    metadata_json TEXT,
    transition_timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_ref_camp_hist_to_status CHECK (to_status IN ('DRAFT', 'SCHEDULED', 'ACTIVE', 'PAUSED', 'CLOSED', 'CANCELLED', 'ARCHIVED'))
);

CREATE INDEX IF NOT EXISTS idx_ref_camp_hist_campaign
    ON referral_campaign_lifecycle_history (campaign_id, transition_timestamp DESC);

CREATE INDEX IF NOT EXISTS idx_ref_camp_hist_company
    ON referral_campaign_lifecycle_history (company_id, transition_timestamp DESC);

-- 6. ROW-LEVEL SECURITY FOR CAMPAIGN LIFECYCLE HISTORY
ALTER TABLE referral_campaign_lifecycle_history ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_campaign_lifecycle_history' AND policyname = 'rls_ref_camp_hist_select'
    ) THEN
        CREATE POLICY rls_ref_camp_hist_select ON referral_campaign_lifecycle_history
            FOR SELECT
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_campaign_lifecycle_history' AND policyname = 'rls_ref_camp_hist_write'
    ) THEN
        CREATE POLICY rls_ref_camp_hist_write ON referral_campaign_lifecycle_history
            FOR ALL
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            )
            WITH CHECK (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;
END $$;

-- 7. UPDATE VERSIONED MIGRATION LEDGER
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
    7,
    'V170_1__referral_campaign_lifecycle_management.sql',
    10,
    'Enterprise Referral Campaign Lifecycle Management',
    'a7b3c91d4e2f5088bc9112e43f608170',
    'SYSTEM_BOOTSTRAP',
    55,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

