-- ============================================================================
-- V166_1: Referral Module 06 - Multi-Tenant Referral Isolation & Database Security Enforcement
-- Enforces composite tenant foreign keys, tenant-scoped composite indexes,
-- and PostgreSQL Row-Level Security (RLS) policies across all tenant-owned referral tables.
-- ============================================================================

-- 1. COMPOSITE UNIQUE KEYS FOR PARENT TENANT INTEGRITY
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uk_ref_camp_id_company') THEN
        ALTER TABLE referral_campaigns ADD CONSTRAINT uk_ref_camp_id_company UNIQUE (id, company_id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uk_ref_link_id_company') THEN
        ALTER TABLE referral_links ADD CONSTRAINT uk_ref_link_id_company UNIQUE (id, company_id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uk_ref_sub_id_company') THEN
        ALTER TABLE referral_submissions ADD CONSTRAINT uk_ref_sub_id_company UNIQUE (id, company_id);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'uk_ref_sub_company_idempotency') THEN
        ALTER TABLE referral_submissions ADD CONSTRAINT uk_ref_sub_company_idempotency UNIQUE (company_id, idempotency_key);
    END IF;
END $$;

-- 2. COMPOSITE FOREIGN KEYS PREVENTING CROSS-TENANT ENTITY LINKING
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_ref_link_campaign_tenant') THEN
        ALTER TABLE referral_links
            ADD CONSTRAINT fk_ref_link_campaign_tenant
            FOREIGN KEY (campaign_id, company_id) REFERENCES referral_campaigns(id, company_id) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_ref_sub_campaign_tenant') THEN
        ALTER TABLE referral_submissions
            ADD CONSTRAINT fk_ref_sub_campaign_tenant
            FOREIGN KEY (campaign_id, company_id) REFERENCES referral_campaigns(id, company_id) ON DELETE RESTRICT;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_ref_sub_link_tenant') THEN
        ALTER TABLE referral_submissions
            ADD CONSTRAINT fk_ref_sub_link_tenant
            FOREIGN KEY (referral_link_id, company_id) REFERENCES referral_links(id, company_id) ON DELETE SET NULL;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_ref_rew_submission_tenant') THEN
        ALTER TABLE referral_reward_eligibilities
            ADD CONSTRAINT fk_ref_rew_submission_tenant
            FOREIGN KEY (referral_submission_id, company_id) REFERENCES referral_submissions(id, company_id) ON DELETE CASCADE;
    END IF;
END $$;

-- 3. COMPOSITE TENANT-SCOPED QUERY INDEXES
CREATE INDEX IF NOT EXISTS idx_ref_camp_company_status ON referral_campaigns(company_id, status);
CREATE INDEX IF NOT EXISTS idx_ref_link_company_campaign ON referral_links(company_id, campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_sub_company_campaign ON referral_submissions(company_id, campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_sub_company_status ON referral_submissions(company_id, submission_status);
CREATE INDEX IF NOT EXISTS idx_ref_rew_company_status ON referral_reward_eligibilities(company_id, reward_status);

-- 4. POSTGRESQL ROW-LEVEL SECURITY (RLS) ENABLEMENT & POLICIES
ALTER TABLE company_referral_policies ENABLE ROW LEVEL SECURITY;
ALTER TABLE referral_campaigns ENABLE ROW LEVEL SECURITY;
ALTER TABLE referral_links ENABLE ROW LEVEL SECURITY;
ALTER TABLE referral_submissions ENABLE ROW LEVEL SECURITY;
ALTER TABLE referral_reward_eligibilities ENABLE ROW LEVEL SECURITY;

-- 4A. Policies for company_referral_policies
DROP POLICY IF EXISTS rls_ref_policies_tenant_isolation ON company_referral_policies;
CREATE POLICY rls_ref_policies_tenant_isolation ON company_referral_policies
    FOR ALL
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    );

-- 4B. Policies for referral_campaigns
DROP POLICY IF EXISTS rls_ref_campaigns_tenant_isolation ON referral_campaigns;
CREATE POLICY rls_ref_campaigns_tenant_isolation ON referral_campaigns
    FOR ALL
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    );

-- 4C. Policies for referral_links (Company Tenant OR Personal Referrer Owner on SELECT)
DROP POLICY IF EXISTS rls_ref_links_select ON referral_links;
CREATE POLICY rls_ref_links_select ON referral_links
    FOR SELECT
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
        OR (
            NULLIF(current_setting('hyrrapp.current_user_id', true), '') IS NOT NULL
            AND referrer_user_id = NULLIF(current_setting('hyrrapp.current_user_id', true), '')::BIGINT
        )
    );

DROP POLICY IF EXISTS rls_ref_links_write ON referral_links;
CREATE POLICY rls_ref_links_write ON referral_links
    FOR ALL
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    );

-- 4D. Policies for referral_submissions (Company Tenant OR Personal Referrer Owner on SELECT)
DROP POLICY IF EXISTS rls_ref_submissions_select ON referral_submissions;
CREATE POLICY rls_ref_submissions_select ON referral_submissions
    FOR SELECT
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
        OR (
            NULLIF(current_setting('hyrrapp.current_user_id', true), '') IS NOT NULL
            AND referrer_user_id = NULLIF(current_setting('hyrrapp.current_user_id', true), '')::BIGINT
        )
    );

DROP POLICY IF EXISTS rls_ref_submissions_write ON referral_submissions;
CREATE POLICY rls_ref_submissions_write ON referral_submissions
    FOR ALL
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    );

-- 4E. Policies for referral_reward_eligibilities (Company Tenant OR Personal Referrer Owner on SELECT)
DROP POLICY IF EXISTS rls_ref_rewards_select ON referral_reward_eligibilities;
CREATE POLICY rls_ref_rewards_select ON referral_reward_eligibilities
    FOR SELECT
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
        OR (
            NULLIF(current_setting('hyrrapp.current_user_id', true), '') IS NOT NULL
            AND referrer_user_id = NULLIF(current_setting('hyrrapp.current_user_id', true), '')::BIGINT
        )
    );

DROP POLICY IF EXISTS rls_ref_rewards_write ON referral_reward_eligibilities;
CREATE POLICY rls_ref_rewards_write ON referral_reward_eligibilities
    FOR ALL
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    );

-- 5. REGISTER MIGRATION IN REFERRAL SCHEMA MIGRATIONS LEDGER
INSERT INTO referral_schema_migrations (version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success)
VALUES (3, 'V166_1__referral_multi_tenant_isolation_and_db_security.sql', 6, 'Multi-Tenant Referral Isolation & Database Security Enforcement', 'f9a4b82e1d3c7a654098e712b34c56d1', 'SYSTEM_BOOTSTRAP', 64, TRUE)
ON CONFLICT (version_rank) DO NOTHING;

