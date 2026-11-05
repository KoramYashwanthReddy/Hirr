-- =========================================================================
-- HIRRAPP MODULE 18: BILLING DATA ENCRYPTION, PII PROTECTION & KEY MANAGEMENT
-- Flyway / Manual Database Migration V145_1
-- =========================================================================

-- Expand column lengths for transparent AES-256-GCM encrypted envelopes
ALTER TABLE billing_accounts 
    ALTER COLUMN billing_phone TYPE VARCHAR(255),
    ALTER COLUMN tax_id TYPE VARCHAR(255);

ALTER TABLE billing_invoices 
    ALTER COLUMN customer_tax_id TYPE VARCHAR(255);

-- Ensure key_version and encryption columns exist on billing_settings
ALTER TABLE billing_settings 
    ADD COLUMN IF NOT EXISTS is_secret BOOLEAN DEFAULT false,
    ADD COLUMN IF NOT EXISTS is_encrypted BOOLEAN DEFAULT false,
    ADD COLUMN IF NOT EXISTS key_version VARCHAR(20) DEFAULT 'v1';

-- Create index on key_version for fast batch re-encryption queries
CREATE INDEX IF NOT EXISTS idx_billing_settings_key_version 
    ON billing_settings (key_version, is_encrypted);

-- Add retention and purge tracking columns for webhook events
ALTER TABLE billing_webhook_events
    ADD COLUMN IF NOT EXISTS payload_purged_at TIMESTAMP WITHOUT TIME ZONE;

CREATE INDEX IF NOT EXISTS idx_bwh_purged_created 
    ON billing_webhook_events (status, created_at, payload_purged_at);

