-- HIAM Module 53: Identity Access Explorer, Effective Permissions Analysis & Governed Access Assignments
-- Reuses canonical users, company_members, iam_role_assignments, and iam_direct_permission_grants.

CREATE TABLE IF NOT EXISTS iam_m53_assignment_requests (
    id BIGSERIAL PRIMARY KEY,
    request_code VARCHAR(64) NOT NULL UNIQUE,
    request_kind VARCHAR(32) NOT NULL,
    target_principal_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    scope_type VARCHAR(16) NOT NULL DEFAULT 'PLATFORM',
    resource_scope VARCHAR(160),
    target_role_or_permission VARCHAR(180) NOT NULL,
    payload_json TEXT NOT NULL,
    impact_summary VARCHAR(1000) NOT NULL,
    sod_warnings_json TEXT NOT NULL DEFAULT '[]',
    grant_boundary_status VARCHAR(40) NOT NULL DEFAULT 'UNVERIFIED_NO_GO',
    justification VARCHAR(500) NOT NULL,
    expires_at TIMESTAMPTZ,
    requested_state VARCHAR(24) NOT NULL DEFAULT 'REQUESTED',
    approved_state VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    provisioning_state VARCHAR(32) NOT NULL DEFAULT 'NOT_PROVISIONED',
    effective_state VARCHAR(24) NOT NULL DEFAULT 'NOT_EFFECTIVE',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_APPROVAL',
    requester_id BIGINT NOT NULL REFERENCES users(id),
    approver_id BIGINT REFERENCES users(id),
    executor_id BIGINT REFERENCES users(id),
    decision_reason VARCHAR(500),
    execution_blocker_reason VARCHAR(500),
    correlation_id VARCHAR(120) NOT NULL,
    requested_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at TIMESTAMPTZ,
    executed_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_iam_m53_req_kind CHECK (request_kind IN ('ROLE_ASSIGNMENT', 'PERMISSION_GRANT', 'BULK_ASSIGNMENT', 'RENEWAL', 'REVOCATION')),
    CONSTRAINT chk_iam_m53_req_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_iam_m53_req_status CHECK (status IN ('PENDING_APPROVAL', 'APPROVED', 'ACTIVE', 'PROVISIONING_BLOCKED', 'EXPIRED', 'REVOKED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT chk_iam_m53_no_self_approve CHECK (approver_id IS NULL OR approver_id <> requester_id),
    CONSTRAINT chk_iam_m53_no_self_execute CHECK (executor_id IS NULL OR (executor_id <> requester_id AND (approver_id IS NULL OR executor_id <> approver_id))),
    CONSTRAINT chk_iam_m53_req_version CHECK (version >= 0)
);

CREATE INDEX IF NOT EXISTS idx_iam_m53_req_principal
    ON iam_m53_assignment_requests (target_principal_id, status, requested_at DESC);
CREATE INDEX IF NOT EXISTS idx_iam_m53_req_tenant_status
    ON iam_m53_assignment_requests (tenant_id, status, requested_at DESC);

CREATE TABLE IF NOT EXISTS iam_m53_audit_history (
    id BIGSERIAL PRIMARY KEY,
    event_code VARCHAR(64) NOT NULL UNIQUE,
    tenant_id BIGINT REFERENCES companies(id),
    actor_id BIGINT NOT NULL REFERENCES users(id),
    actor_role VARCHAR(64) NOT NULL,
    action_type VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_id VARCHAR(180) NOT NULL,
    outcome VARCHAR(24) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    correlation_id VARCHAR(120) NOT NULL,
    metadata_json TEXT NOT NULL DEFAULT '{}',
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_iam_m53_audit_outcome CHECK (outcome IN ('SUCCESS', 'DENIED', 'BLOCKED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_iam_m53_audit_occurred
    ON iam_m53_audit_history (occurred_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_iam_m53_audit_target
    ON iam_m53_audit_history (target_type, target_id, occurred_at DESC);

CREATE OR REPLACE FUNCTION reject_iam_m53_audit_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'iam_m53_audit_history is append-only' USING ERRCODE = '42501';
END;
$$;

DROP TRIGGER IF EXISTS trg_iam_m53_audit_immutable ON iam_m53_audit_history;
CREATE TRIGGER trg_iam_m53_audit_immutable
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_m53_audit_history
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_m53_audit_mutation();
