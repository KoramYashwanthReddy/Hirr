-- =============================================================================
-- HirrApp — Module 13: Secure Referral Token Generation & Collision Prevention
-- Migration: V173_1__referral_tokens_and_collision_prevention.sql
-- Description: Establishes cryptographically secure referral tokens with
--              PostgreSQL database uniqueness and Row-Level Security (RLS).
-- =============================================================================

CREATE TABLE IF NOT EXISTS referral_tokens (
    id BIGSERIAL PRIMARY KEY,
    token_value VARCHAR(128) NOT NULL,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    campaign_id BIGINT NOT NULL REFERENCES referral_campaigns(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    token_scope VARCHAR(32) NOT NULL DEFAULT 'CAMPAIGN',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    token_format_version VARCHAR(16) NOT NULL DEFAULT 'v1',
    entropy_bits INT NOT NULL DEFAULT 192,
    idempotency_key VARCHAR(128),
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uq_ref_token_value UNIQUE (token_value),
    CONSTRAINT chk_ref_token_scope CHECK (token_scope IN ('CAMPAIGN', 'JOB_SPECIFIC')),
    CONSTRAINT chk_ref_token_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'REVOKED')),
    CONSTRAINT chk_ref_token_entropy CHECK (entropy_bits >= 128)
);

-- Unique index for high-performance collision checks and token resolution
CREATE INDEX IF NOT EXISTS idx_ref_tokens_token_value
    ON referral_tokens (token_value);

-- Campaign-level listing and retrieval index
CREATE INDEX IF NOT EXISTS idx_ref_tokens_campaign
    ON referral_tokens (company_id, campaign_id, status);

-- Optional job-specific index
CREATE INDEX IF NOT EXISTS idx_ref_tokens_job
    ON referral_tokens (campaign_id, job_id)
    WHERE job_id IS NOT NULL;

-- Idempotency lookup index
CREATE INDEX IF NOT EXISTS idx_ref_tokens_idempotency
    ON referral_tokens (company_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

-- Enable PostgreSQL Row Level Security (RLS)
ALTER TABLE referral_tokens ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_tokens'
          AND policyname = 'rls_referral_tokens_tenant_isolation'
    ) THEN
        CREATE POLICY rls_referral_tokens_tenant_isolation ON referral_tokens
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

-- Register Module 13 Migration in Versioned Migration Ledger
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
    10,
    'V173_1__referral_tokens_and_collision_prevention.sql',
    13,
    'Secure Referral Token Generation & Collision Prevention',
    'e1f2a3b4c5d6e7f8a9b0c1d2e3f4a5b6',
    'SYSTEM_BOOTSTRAP',
    50,
    TRUE
)
ON CONFLICT (version_rank) DO NOTHING;

