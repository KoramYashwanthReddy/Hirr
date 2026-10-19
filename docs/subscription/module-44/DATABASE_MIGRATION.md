# Module 44: Database Migration Specification

## Section 84: Secrets Management & Encryption Schema Migration

### 1. Overview
The database migration adds encryption lifecycle columns to existing configuration tables and creates a dedicated audit ledger for secret rotation tracking.

### 2. DDL Specification (`schema.sql` Section 84)

```sql
-- ============================================================================
-- Section 84: Secrets Management, Data Protection & Sensitive-Field Redaction
-- ============================================================================

-- Alter billing_settings to support application-level encryption envelopes
ALTER TABLE billing_settings ADD COLUMN IF NOT EXISTS is_encrypted BOOLEAN DEFAULT FALSE;
ALTER TABLE billing_settings ADD COLUMN IF NOT EXISTS key_version VARCHAR(32) DEFAULT 'v1';

-- Create secret_rotation_history table for auditing credential lifecycles
CREATE TABLE IF NOT EXISTS secret_rotation_history (
    id VARCHAR(64) PRIMARY KEY,
    secret_key VARCHAR(128) NOT NULL,
    secret_category VARCHAR(64) NOT NULL,
    previous_key_version VARCHAR(32),
    new_key_version VARCHAR(32) NOT NULL,
    rotation_status VARCHAR(32) NOT NULL,
    failure_reason TEXT,
    rotated_by VARCHAR(128) NOT NULL,
    reason TEXT NOT NULL,
    client_ip VARCHAR(64),
    user_agent TEXT,
    rotated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_secret_rot_key ON secret_rotation_history(secret_key);
CREATE INDEX IF NOT EXISTS idx_secret_rot_status ON secret_rotation_history(rotation_status);
CREATE INDEX IF NOT EXISTS idx_secret_rot_at ON secret_rotation_history(rotated_at DESC);
```

### 3. Migration Safety & Zero-Downtime Strategy
- `ADD COLUMN IF NOT EXISTS` is non-blocking in PostgreSQL.
- Existing settings default `is_encrypted = FALSE`, allowing runtime decryption to read plaintext transparently while new and rotated settings are written as `is_encrypted = TRUE` with `ENC:v1:` envelopes.
