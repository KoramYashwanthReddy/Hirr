-- ============================================================
-- Module 27: Verification Reporting, Export & Advanced Analytics
-- PostgreSQL 18.4 Migration Script
-- ============================================================

CREATE TABLE IF NOT EXISTS verification_report_exports (
    id BIGSERIAL PRIMARY KEY,
    export_id VARCHAR(64) NOT NULL UNIQUE,
    report_type VARCHAR(50) NOT NULL,
    export_format VARCHAR(20) NOT NULL DEFAULT 'CSV',
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    requested_by_user_id BIGINT,
    requested_by_email VARCHAR(100) NOT NULL,
    company_id BIGINT,
    filter_params_json TEXT,
    record_count INT NOT NULL DEFAULT 0,
    file_name VARCHAR(255),
    file_content BYTEA,
    failure_reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_verif_export_id ON verification_report_exports (export_id);
CREATE INDEX IF NOT EXISTS idx_verif_export_user ON verification_report_exports (requested_by_user_id);
CREATE INDEX IF NOT EXISTS idx_verif_export_company ON verification_report_exports (company_id);
CREATE INDEX IF NOT EXISTS idx_verif_export_status ON verification_report_exports (status);
CREATE INDEX IF NOT EXISTS idx_verif_export_created ON verification_report_exports (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_verif_export_expiry ON verification_report_exports (expires_at);
CREATE INDEX IF NOT EXISTS idx_verif_cases_submitted_at ON company_verification_cases (submitted_at);
CREATE INDEX IF NOT EXISTS idx_verif_cases_reviewer ON company_verification_cases (assigned_reviewer_user_id);
