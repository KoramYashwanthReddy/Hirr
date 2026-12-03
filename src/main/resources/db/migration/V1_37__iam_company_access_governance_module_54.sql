-- HIAM Module 54: Company Access Governance, Custom Roles & Organization Governance
-- Reuses canonical companies, company_members, company_ownership_transfers, and departments.

CREATE TABLE IF NOT EXISTS iam_m54_org_units (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL REFERENCES companies(id),
    parent_unit_id BIGINT REFERENCES iam_m54_org_units(id),
    unit_type VARCHAR(24) NOT NULL,
    unit_code VARCHAR(64) NOT NULL,
    name VARCHAR(160) NOT NULL,
    description VARCHAR(500) NOT NULL DEFAULT '',
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_iam_m54_org_unit_code UNIQUE (tenant_id, unit_code),
    CONSTRAINT chk_iam_m54_org_unit_type CHECK (unit_type IN ('DEPARTMENT', 'TEAM', 'BRANCH', 'WORKSPACE')),
    CONSTRAINT chk_iam_m54_org_unit_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'ARCHIVED')),
    CONSTRAINT chk_iam_m54_no_self_parent CHECK (parent_unit_id IS NULL OR parent_unit_id <> id),
    CONSTRAINT chk_iam_m54_org_version CHECK (version >= 0)
);

CREATE INDEX IF NOT EXISTS idx_iam_m54_org_units_tenant
    ON iam_m54_org_units (tenant_id, unit_type, status);

CREATE TABLE IF NOT EXISTS iam_m54_org_unit_members (
    id BIGSERIAL PRIMARY KEY,
    org_unit_id BIGINT NOT NULL REFERENCES iam_m54_org_units(id) ON DELETE CASCADE,
    tenant_id BIGINT NOT NULL REFERENCES companies(id),
    principal_id BIGINT NOT NULL REFERENCES users(id),
    org_role VARCHAR(64) NOT NULL DEFAULT 'MEMBER',
    status VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
    assigned_by BIGINT REFERENCES users(id),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_iam_m54_org_member UNIQUE (org_unit_id, principal_id),
    CONSTRAINT chk_iam_m54_org_member_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'REMOVED')),
    CONSTRAINT chk_iam_m54_org_member_version CHECK (version >= 0)
);

CREATE TABLE IF NOT EXISTS iam_m54_company_custom_roles (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL REFERENCES companies(id),
    role_code VARCHAR(80) NOT NULL,
    name VARCHAR(160) NOT NULL,
    classification VARCHAR(64) NOT NULL DEFAULT 'COMPANY',
    description VARCHAR(1000) NOT NULL,
    permission_keys_json TEXT NOT NULL DEFAULT '[]',
    source_role_code VARCHAR(80),
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    created_by BIGINT REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_iam_m54_company_role UNIQUE (tenant_id, role_code),
    CONSTRAINT chk_iam_m54_custom_role_status CHECK (status IN ('DRAFT', 'APPROVED', 'PUBLISHED', 'RETIRED')),
    CONSTRAINT chk_iam_m54_custom_role_version CHECK (version >= 0)
);

CREATE TABLE IF NOT EXISTS iam_m54_company_governance_requests (
    id BIGSERIAL PRIMARY KEY,
    request_code VARCHAR(64) NOT NULL UNIQUE,
    tenant_id BIGINT NOT NULL REFERENCES companies(id),
    request_kind VARCHAR(32) NOT NULL,
    target_identifier VARCHAR(180) NOT NULL,
    payload_json TEXT NOT NULL,
    impact_summary VARCHAR(1000) NOT NULL,
    justification VARCHAR(500) NOT NULL,
    requested_state VARCHAR(24) NOT NULL DEFAULT 'REQUESTED',
    approved_state VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    execution_state VARCHAR(32) NOT NULL DEFAULT 'NOT_EXECUTED',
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
    CONSTRAINT chk_iam_m54_req_kind CHECK (request_kind IN ('CUSTOM_ROLE_CREATE', 'CUSTOM_ROLE_CLONE', 'CUSTOM_ROLE_UPDATE', 'CUSTOM_ROLE_RETIRE', 'MEMBERSHIP_SUSPEND', 'MEMBERSHIP_REVOKE', 'OWNERSHIP_TRANSFER', 'ORG_RESTRUCTURE')),
    CONSTRAINT chk_iam_m54_req_status CHECK (status IN ('PENDING_APPROVAL', 'APPROVED', 'EXECUTED', 'EXECUTION_BLOCKED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT chk_iam_m54_no_self_approve CHECK (approver_id IS NULL OR approver_id <> requester_id),
    CONSTRAINT chk_iam_m54_no_self_execute CHECK (executor_id IS NULL OR (executor_id <> requester_id AND (approver_id IS NULL OR executor_id <> approver_id))),
    CONSTRAINT chk_iam_m54_req_version CHECK (version >= 0)
);

CREATE INDEX IF NOT EXISTS idx_iam_m54_req_tenant
    ON iam_m54_company_governance_requests (tenant_id, status, requested_at DESC);

CREATE TABLE IF NOT EXISTS iam_m54_audit_history (
    id BIGSERIAL PRIMARY KEY,
    event_code VARCHAR(64) NOT NULL UNIQUE,
    tenant_id BIGINT NOT NULL REFERENCES companies(id),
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
    CONSTRAINT chk_iam_m54_audit_outcome CHECK (outcome IN ('SUCCESS', 'DENIED', 'BLOCKED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_iam_m54_audit_tenant
    ON iam_m54_audit_history (tenant_id, occurred_at DESC, id DESC);

CREATE OR REPLACE FUNCTION reject_iam_m54_audit_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'iam_m54_audit_history is append-only' USING ERRCODE = '42501';
END;
$$;

DROP TRIGGER IF EXISTS trg_iam_m54_audit_immutable ON iam_m54_audit_history;
CREATE TRIGGER trg_iam_m54_audit_immutable
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_m54_audit_history
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_m54_audit_mutation();
