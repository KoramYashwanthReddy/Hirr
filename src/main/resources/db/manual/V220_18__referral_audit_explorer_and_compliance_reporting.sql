-- =============================================================================
-- HirrApp Enterprise Referral Governance & Audit Architecture
-- Module 88: Referral Audit Explorer, Administrative Access History & Compliance Reporting
-- Script: V220_18__referral_audit_explorer_and_compliance_reporting.sql
-- =============================================================================

-- 1. Extend referral_audit_events table with financial references and network telemetry
ALTER TABLE referral_audit_events 
    ADD COLUMN IF NOT EXISTS reward_id BIGINT,
    ADD COLUMN IF NOT EXISTS ledger_transaction_reference VARCHAR(128),
    ADD COLUMN IF NOT EXISTS dispute_id BIGINT,
    ADD COLUMN IF NOT EXISTS ip_address VARCHAR(64),
    ADD COLUMN IF NOT EXISTS user_agent VARCHAR(255);

-- 2. Performance indexes for audit exploration and correlation
CREATE INDEX IF NOT EXISTS idx_ref_audit_ledger_tx
    ON referral_audit_events (ledger_transaction_reference)
    WHERE ledger_transaction_reference IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_ref_audit_reward_id
    ON referral_audit_events (reward_id)
    WHERE reward_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_ref_audit_dispute_id
    ON referral_audit_events (dispute_id)
    WHERE dispute_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_ref_audit_type_time
    ON referral_audit_events (event_type, occurred_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_audit_actor_time
    ON referral_audit_events (actor_user_id, occurred_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_audit_action_cat_time
    ON referral_audit_events (action_category, occurred_at DESC);

-- 3. Compliance Reports Tracking Table (Append-only audit of generated compliance exports)
CREATE TABLE IF NOT EXISTS referral_compliance_reports (
    id BIGSERIAL PRIMARY KEY,
    report_reference VARCHAR(64) NOT NULL UNIQUE,
    report_type VARCHAR(64) NOT NULL,
    export_format VARCHAR(32) NOT NULL DEFAULT 'CSV',
    requesting_user_id BIGINT NOT NULL,
    requesting_user_email VARCHAR(255) NOT NULL,
    company_id BIGINT,
    filters_applied_json TEXT,
    record_count INT NOT NULL DEFAULT 0,
    file_checksum_sha256 VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    disclaimer_notes TEXT,
    generated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_comp_rep_user
    ON referral_compliance_reports (requesting_user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_comp_rep_comp
    ON referral_compliance_reports (company_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_comp_rep_type
    ON referral_compliance_reports (report_type, created_at DESC);

-- 4. Immutability trigger for referral_compliance_reports
CREATE OR REPLACE FUNCTION fn_prevent_compliance_report_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Compliance report audit records in referral_compliance_reports are immutable and append-only (operation % prohibited)', TG_OP
        USING ERRCODE = '42501';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_ref_compliance_reports_immutable ON referral_compliance_reports;
CREATE TRIGGER trg_ref_compliance_reports_immutable
    BEFORE UPDATE OR DELETE ON referral_compliance_reports
    FOR EACH ROW
    EXECUTE FUNCTION fn_prevent_compliance_report_mutation();

