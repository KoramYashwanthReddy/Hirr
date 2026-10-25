-- ==============================================================================
-- HirrApp Module 31: Audit, Compliance, and Security Event Service
-- Schema Hardening, Tamper-Evident Hash Chaining, Correlation, and Tenant Auditing
-- ==============================================================================

-- 1. Non-destructively add Module 31 compliance fields to super_admin_audit_logs
ALTER TABLE super_admin_audit_logs 
    ADD COLUMN IF NOT EXISTS event_ref VARCHAR(64),
    ADD COLUMN IF NOT EXISTS category VARCHAR(64),
    ADD COLUMN IF NOT EXISTS outcome VARCHAR(32),
    ADD COLUMN IF NOT EXISTS severity VARCHAR(32),
    ADD COLUMN IF NOT EXISTS tenant_id BIGINT,
    ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(64),
    ADD COLUMN IF NOT EXISTS sanitized_metadata VARCHAR(2000),
    ADD COLUMN IF NOT EXISTS integrity_hash VARCHAR(64),
    ADD COLUMN IF NOT EXISTS previous_hash VARCHAR(64);

-- 2. Performance and Investigation Indexes
CREATE INDEX IF NOT EXISTS idx_audit_event_ref ON super_admin_audit_logs(event_ref);
CREATE INDEX IF NOT EXISTS idx_audit_category ON super_admin_audit_logs(category);
CREATE INDEX IF NOT EXISTS idx_audit_severity ON super_admin_audit_logs(severity);
CREATE INDEX IF NOT EXISTS idx_audit_tenant_id ON super_admin_audit_logs(tenant_id);
CREATE INDEX IF NOT EXISTS idx_audit_correlation_id ON super_admin_audit_logs(correlation_id);
