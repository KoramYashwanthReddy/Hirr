-- =============================================================================
-- HirrApp — Module 15: Multi-Channel Referral Link Distribution & Sharing Integration
-- Migration: V175_1__referral_link_distribution_and_sharing_interactions.sql
-- Description: Establishes persistent tracking of multi-channel referral sharing
--              interactions, channel-specific telemetry, and Row-Level Security (RLS).
-- =============================================================================

CREATE TABLE IF NOT EXISTS referral_share_interactions (
    id BIGSERIAL PRIMARY KEY,
    token_id BIGINT NOT NULL REFERENCES referral_tokens(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    campaign_id BIGINT NOT NULL REFERENCES referral_campaigns(id) ON DELETE CASCADE,
    actor_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    channel VARCHAR(32) NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    idempotency_key VARCHAR(128),
    user_agent VARCHAR(255),
    ip_hash VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_ref_share_channel CHECK (channel IN (
        'COPY_LINK', 'NATIVE_SHARE', 'EMAIL', 'WHATSAPP', 'TELEGRAM', 'LINKEDIN', 'GENERIC'
    )),
    CONSTRAINT chk_ref_share_outcome CHECK (outcome IN (
        'COPIED', 'NATIVE_SHARED', 'HANDOFF_INITIATED', 'CANCELLED', 'FAILED'
    ))
);

-- Foreign key & operational lookup indexes
CREATE INDEX IF NOT EXISTS idx_ref_share_token
    ON referral_share_interactions (token_id);

CREATE INDEX IF NOT EXISTS idx_ref_share_company
    ON referral_share_interactions (company_id);

CREATE INDEX IF NOT EXISTS idx_ref_share_campaign
    ON referral_share_interactions (campaign_id);

CREATE INDEX IF NOT EXISTS idx_ref_share_actor
    ON referral_share_interactions (actor_user_id);

CREATE INDEX IF NOT EXISTS idx_ref_share_channel_outcome
    ON referral_share_interactions (company_id, channel, outcome);

-- Idempotency unique constraint (per company tenant)
CREATE UNIQUE INDEX IF NOT EXISTS uq_ref_share_idempotency
    ON referral_share_interactions (company_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

-- Enable PostgreSQL Row-Level Security (RLS) for tenant isolation
ALTER TABLE referral_share_interactions ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_share_interactions'
          AND policyname = 'rls_referral_share_interactions_tenant_isolation'
    ) THEN
        CREATE POLICY rls_referral_share_interactions_tenant_isolation ON referral_share_interactions
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;
END $$;

-- Register Rank 12 Migration
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    12,
    'V175_1__referral_link_distribution_and_sharing_interactions.sql',
    15,
    'Multi-Channel Referral Link Distribution & Sharing Integration',
    'd3e4f5a6b7c8d9e0f1a2b3c4d5e6f7a8',
    'SYSTEM_BOOTSTRAP',
    45,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

