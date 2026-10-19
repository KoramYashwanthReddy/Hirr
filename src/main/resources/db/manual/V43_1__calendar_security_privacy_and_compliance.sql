-- ============================================================================
-- V43_1__calendar_security_privacy_and_compliance.sql
-- HirrApp Calendar Module 24 — Enterprise Security, Privacy & Compliance
-- Enterprise security settings, privacy request tracking, and audit indexing
-- ============================================================================

CREATE TABLE IF NOT EXISTS calendar_security_settings (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT UNIQUE REFERENCES companies(id) ON DELETE CASCADE,
    data_retention_days INT NOT NULL DEFAULT 365,
    anonymize_candidate_after_days INT NOT NULL DEFAULT 180,
    enforce_private_masking BOOLEAN NOT NULL DEFAULT TRUE,
    restrict_external_sync_providers BOOLEAN NOT NULL DEFAULT FALSE,
    allowed_meeting_providers VARCHAR(255) NOT NULL DEFAULT 'GOOGLE_MEET,MICROSOFT_TEAMS,ZOOM',
    require_webhook_signature_verification BOOLEAN NOT NULL DEFAULT TRUE,
    audit_log_retention_days INT NOT NULL DEFAULT 365,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(150)
);

CREATE INDEX IF NOT EXISTS idx_cal_sec_settings_company
    ON calendar_security_settings (company_id);

CREATE TABLE IF NOT EXISTS calendar_privacy_requests (
    id BIGSERIAL PRIMARY KEY,
    request_type VARCHAR(50) NOT NULL,
    target_email VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'COMPLETED',
    requested_by VARCHAR(255) NOT NULL,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    records_affected INT NOT NULL DEFAULT 0,
    notes VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_cal_priv_requests_email
    ON calendar_privacy_requests (target_email);

CREATE INDEX IF NOT EXISTS idx_cal_priv_requests_company
    ON calendar_privacy_requests (company_id);
