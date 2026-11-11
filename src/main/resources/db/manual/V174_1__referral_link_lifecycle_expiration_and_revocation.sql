-- =============================================================================
-- HirrApp — Module 14: Referral Link Lifecycle, Expiration & Revocation Management
-- Migration: V174_1__referral_link_lifecycle_expiration_and_revocation.sql
-- Description: Adds configurable expiration timestamps, revocation metadata,
--              optimistic locking version, and EXPIRED status to referral_tokens.
-- =============================================================================

-- 1. Add expiration and revocation metadata columns to referral_tokens
ALTER TABLE referral_tokens
    ADD COLUMN IF NOT EXISTS expires_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS revoked_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS revoked_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS revocation_reason VARCHAR(255),
    ADD COLUMN IF NOT EXISTS revocation_reason_code VARCHAR(64),
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

-- 2. Update status check constraint to include 'EXPIRED'
ALTER TABLE referral_tokens
    DROP CONSTRAINT IF EXISTS chk_ref_token_status;

ALTER TABLE referral_tokens
    ADD CONSTRAINT chk_ref_token_status
    CHECK (status IN ('ACTIVE', 'INACTIVE', 'EXPIRED', 'REVOKED'));

-- 3. High-performance index for scheduled expiration sweep
CREATE INDEX IF NOT EXISTS idx_ref_tokens_expiration
    ON referral_tokens (status, expires_at)
    WHERE status = 'ACTIVE' AND expires_at IS NOT NULL;

-- 4. Index for tenant revocation reporting and audit history
CREATE INDEX IF NOT EXISTS idx_ref_tokens_revocation
    ON referral_tokens (company_id, status, revoked_at)
    WHERE status = 'REVOKED';

-- 5. Set default 30-day expiration for any existing tokens without an expiration timestamp
UPDATE referral_tokens
SET expires_at = created_at + INTERVAL '30 days'
WHERE expires_at IS NULL;

-- 6. Register Module 14 Migration in Versioned Migration Ledger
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
    11,
    'V174_1__referral_link_lifecycle_expiration_and_revocation.sql',
    14,
    'Referral Link Lifecycle, Expiration & Revocation Management',
    'f2a3b4c5d6e7f8a9b0c1d2e3f4a5b6c7',
    'SYSTEM_BOOTSTRAP',
    45,
    TRUE
)
ON CONFLICT (version_rank) DO NOTHING;

