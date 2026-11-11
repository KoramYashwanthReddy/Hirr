-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 08: Referral Configuration Management & Feature Flag Framework (V168_1)
-- =============================================================================

CREATE TABLE IF NOT EXISTS referral_configurations (
    id BIGSERIAL PRIMARY KEY,
    config_key VARCHAR(120) NOT NULL,
    config_scope VARCHAR(32) NOT NULL,
    company_id BIGINT,
    category VARCHAR(60) NOT NULL,
    value_type VARCHAR(32) NOT NULL,
    config_value TEXT NOT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    change_reason VARCHAR(500),
    updated_by_user_id BIGINT,
    updated_by_display VARCHAR(160),
    effective_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ref_config_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_ref_config_updated_by FOREIGN KEY (updated_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT chk_ref_config_scope CHECK (config_scope IN ('PLATFORM', 'COMPANY')),
    CONSTRAINT chk_ref_config_scope_company CHECK (
        (config_scope = 'PLATFORM' AND company_id IS NULL)
        OR (config_scope = 'COMPANY' AND company_id IS NOT NULL)
    )
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_ref_config_platform_key
    ON referral_configurations (config_key)
    WHERE config_scope = 'PLATFORM' AND company_id IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_ref_config_company_key
    ON referral_configurations (config_key, company_id)
    WHERE config_scope = 'COMPANY' AND company_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_ref_config_company_cat
    ON referral_configurations (company_id, category);

CREATE INDEX IF NOT EXISTS idx_ref_config_key_scope
    ON referral_configurations (config_key, config_scope);

ALTER TABLE referral_configurations ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS rls_ref_configurations_select ON referral_configurations;
CREATE POLICY rls_ref_configurations_select ON referral_configurations
    FOR SELECT
    USING (
        config_scope = 'PLATFORM'
        OR COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    );

DROP POLICY IF EXISTS rls_ref_configurations_write ON referral_configurations;
CREATE POLICY rls_ref_configurations_write ON referral_configurations
    FOR ALL
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            config_scope = 'COMPANY'
            AND NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    )
    WITH CHECK (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            config_scope = 'COMPANY'
            AND NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    );

INSERT INTO referral_schema_migrations (version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success)
VALUES (5, 'V168_1__referral_configuration_and_feature_flags.sql', 8, 'Referral Configuration Management & Feature Flag Framework', 'c84d2a19e7b503f681294a5c7e3b109d', 'SYSTEM_BOOTSTRAP', 48, TRUE)
ON CONFLICT (version_rank) DO NOTHING;

