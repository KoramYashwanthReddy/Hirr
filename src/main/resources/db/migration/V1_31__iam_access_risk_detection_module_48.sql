-- Module 48: Centralized Access-Risk Detection, Telemetry Classification & Governed Remediation.
-- Findings never independently authorize permission changes; service/emergency accounts are excluded
-- from interactive inactivity classification; deduplication and append-only audit history apply.

CREATE TABLE IF NOT EXISTS iam_risk_detection_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(64) NOT NULL UNIQUE,
    risk_category VARCHAR(36) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    scope_type VARCHAR(20) NOT NULL,
    tenant_id BIGINT REFERENCES companies(id),
    inactivity_days INTEGER,
    max_roles_threshold INTEGER,
    exclude_service_accounts BOOLEAN NOT NULL DEFAULT TRUE,
    require_independent_approval BOOLEAN NOT NULL DEFAULT TRUE,
    auto_remediation_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT NOT NULL REFERENCES users(id),
    approved_by BIGINT REFERENCES users(id),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_risk_pol_cat CHECK (risk_category IN (
        'EXCESSIVE_PRIVILEGE', 'UNUSED_PERMISSION', 'INACTIVE_ACCOUNT', 'ORPHANED_ASSIGNMENT',
        'TERMINATED_MEMBERSHIP', 'PRIVILEGE_ACCUMULATION', 'UNNECESSARY_PRIVILEGED', 'EXPIRED_STALE_AUTHORITY'
    )),
    CONSTRAINT chk_risk_pol_sev CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_risk_pol_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_risk_pol_auto CHECK (auto_remediation_enabled = FALSE),
    CONSTRAINT chk_risk_pol_status CHECK (status IN ('DRAFT', 'ACTIVE', 'SUSPENDED'))
);

CREATE TABLE IF NOT EXISTS iam_access_risk_scans (
    id BIGSERIAL PRIMARY KEY,
    scan_code VARCHAR(64) NOT NULL UNIQUE,
    scope_type VARCHAR(20) NOT NULL,
    tenant_id BIGINT REFERENCES companies(id),
    triggered_by BIGINT,
    scan_mode VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    findings_detected INTEGER NOT NULL DEFAULT 0,
    findings_deduplicated INTEGER NOT NULL DEFAULT 0,
    started_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    error_message VARCHAR(500),
    idempotency_key VARCHAR(120),
    CONSTRAINT chk_risk_scan_mode CHECK (scan_mode IN ('SCHEDULED', 'ON_DEMAND')),
    CONSTRAINT chk_risk_scan_status CHECK (status IN ('RUNNING', 'COMPLETED', 'FAILED'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_risk_scan_idempotency
    ON iam_access_risk_scans (idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE TABLE IF NOT EXISTS iam_access_risk_findings (
    id BIGSERIAL PRIMARY KEY,
    scan_id BIGINT NOT NULL REFERENCES iam_access_risk_scans(id),
    policy_id BIGINT REFERENCES iam_risk_detection_policies(id),
    finding_fingerprint VARCHAR(128) NOT NULL,
    risk_category VARCHAR(36) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    principal_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    target_type VARCHAR(24) NOT NULL,
    source_record_id BIGINT,
    canonical_identifier VARCHAR(180) NOT NULL,
    telemetry_status VARCHAR(24) NOT NULL,
    evidence_json TEXT NOT NULL,
    recommended_action VARCHAR(160) NOT NULL,
    status VARCHAR(32) NOT NULL,
    assigned_to_id BIGINT REFERENCES users(id),
    approved_by BIGINT REFERENCES users(id),
    approved_at TIMESTAMPTZ,
    remediated_by BIGINT REFERENCES users(id),
    remediated_at TIMESTAMPTZ,
    verified_by BIGINT REFERENCES users(id),
    verified_at TIMESTAMPTZ,
    resolution_notes VARCHAR(1000),
    snapshot_security_revision BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_risk_find_telemetry CHECK (telemetry_status IN ('SUFFICIENT', 'INSUFFICIENT_TELEMETRY', 'NOT_APPLICABLE')),
    CONSTRAINT chk_risk_find_status CHECK (status IN (
        'SUSPECTED', 'VERIFIED', 'INVESTIGATING', 'REMEDIATION_PENDING',
        'REMEDIATION_APPROVED', 'REMEDIATION_BLOCKED', 'REMEDIATED', 'RESOLVED_FALSE_POSITIVE', 'REOPENED'
    )),
    CONSTRAINT chk_risk_find_no_self CHECK (approved_by IS NULL OR approved_by <> principal_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_risk_finding_open_fingerprint
    ON iam_access_risk_findings (finding_fingerprint)
    WHERE status IN ('SUSPECTED', 'VERIFIED', 'INVESTIGATING', 'REMEDIATION_PENDING', 'REMEDIATION_APPROVED', 'REMEDIATION_BLOCKED', 'REOPENED');

CREATE INDEX IF NOT EXISTS idx_risk_findings_tenant_status ON iam_access_risk_findings (tenant_id, status, severity);

CREATE TABLE IF NOT EXISTS iam_access_risk_history (
    id BIGSERIAL PRIMARY KEY,
    finding_id BIGINT REFERENCES iam_access_risk_findings(id),
    scan_id BIGINT REFERENCES iam_access_risk_scans(id),
    principal_id BIGINT,
    tenant_id BIGINT REFERENCES companies(id),
    event_type VARCHAR(48) NOT NULL,
    previous_status VARCHAR(32),
    new_status VARCHAR(32) NOT NULL,
    actor_id BIGINT,
    actor_username VARCHAR(160) NOT NULL,
    details VARCHAR(500) NOT NULL,
    security_revision BIGINT NOT NULL DEFAULT 0,
    correlation_id VARCHAR(120),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE OR REPLACE FUNCTION reject_iam_risk_history_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'IAM access risk history is append-only' USING ERRCODE = '42501';
END;
$$;

DROP TRIGGER IF EXISTS trg_iam_risk_history_append_only ON iam_access_risk_history;
CREATE TRIGGER trg_iam_risk_history_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_access_risk_history
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_risk_history_mutation();
