-- ============================================================================
-- V164_1: Referral Module 01 - Enterprise Referral Architecture & Existing-System Integration Audit
-- ============================================================================

CREATE TABLE IF NOT EXISTS referral_audit_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_code VARCHAR(50) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    category VARCHAR(50) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    affected_component VARCHAR(150) NOT NULL,
    description TEXT NOT NULL,
    supporting_evidence TEXT,
    remediation_plan TEXT,
    assigned_owner VARCHAR(100),
    verified_by VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verified_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_finding_code ON referral_audit_findings(finding_code);
CREATE INDEX IF NOT EXISTS idx_ref_finding_status ON referral_audit_findings(status);
CREATE INDEX IF NOT EXISTS idx_ref_finding_severity ON referral_audit_findings(severity);
CREATE INDEX IF NOT EXISTS idx_ref_finding_category ON referral_audit_findings(category);
CREATE INDEX IF NOT EXISTS idx_ref_finding_created ON referral_audit_findings(created_at DESC);

CREATE TABLE IF NOT EXISTS referral_audit_histories (
    id BIGSERIAL PRIMARY KEY,
    finding_id BIGINT NOT NULL REFERENCES referral_audit_findings(id) ON DELETE CASCADE,
    action VARCHAR(50) NOT NULL,
    actor_username VARCHAR(100) NOT NULL,
    details TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_history_finding_id ON referral_audit_histories(finding_id);
CREATE INDEX IF NOT EXISTS idx_ref_history_created ON referral_audit_histories(created_at DESC);

