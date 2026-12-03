-- HIAM Module 52: Centralized Permission Catalog, Role Hierarchy Explorer & Role-Permission Matrix
-- Reuses canonical role and permission definitions; does not activate effective permissions under NO-GO.

CREATE TABLE IF NOT EXISTS iam_m52_permission_metadata (
    id BIGSERIAL PRIMARY KEY,
    permission_key VARCHAR(180) NOT NULL UNIQUE,
    lifecycle_status VARCHAR(24) NOT NULL DEFAULT 'REGISTERED',
    protected_permission BOOLEAN NOT NULL DEFAULT FALSE,
    non_delegable BOOLEAN NOT NULL DEFAULT TRUE,
    conditional_rule VARCHAR(300),
    dependency_keys TEXT NOT NULL DEFAULT '[]',
    conflict_keys TEXT NOT NULL DEFAULT '[]',
    description VARCHAR(1000) NOT NULL DEFAULT '',
    updated_by BIGINT REFERENCES users(id),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_iam_m52_perm_lifecycle CHECK (lifecycle_status IN ('DRAFT', 'REGISTERED', 'DEPRECATED', 'RETIRED', 'BLOCKED')),
    CONSTRAINT chk_iam_m52_perm_version CHECK (version >= 0)
);

CREATE TABLE IF NOT EXISTS iam_m52_permission_bundles (
    id BIGSERIAL PRIMARY KEY,
    bundle_code VARCHAR(80) NOT NULL UNIQUE,
    bundle_type VARCHAR(20) NOT NULL,
    name VARCHAR(160) NOT NULL,
    domain VARCHAR(60) NOT NULL,
    tenant_id BIGINT REFERENCES companies(id),
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    description VARCHAR(500) NOT NULL,
    created_by BIGINT REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_iam_m52_bundle_type CHECK (bundle_type IN ('BUNDLE', 'TEMPLATE')),
    CONSTRAINT chk_iam_m52_bundle_status CHECK (status IN ('DRAFT', 'ACTIVE', 'RETIRED', 'BLOCKED')),
    CONSTRAINT chk_iam_m52_bundle_version CHECK (version >= 0)
);

CREATE TABLE IF NOT EXISTS iam_m52_permission_bundle_items (
    id BIGSERIAL PRIMARY KEY,
    bundle_id BIGINT NOT NULL REFERENCES iam_m52_permission_bundles(id) ON DELETE CASCADE,
    permission_key VARCHAR(180) NOT NULL,
    effect VARCHAR(20) NOT NULL DEFAULT 'ALLOW',
    CONSTRAINT uk_iam_m52_bundle_item UNIQUE (bundle_id, permission_key),
    CONSTRAINT chk_iam_m52_bundle_effect CHECK (effect IN ('ALLOW', 'EXPLICIT_DENY'))
);

CREATE TABLE IF NOT EXISTS iam_m52_role_permission_mappings (
    id BIGSERIAL PRIMARY KEY,
    canonical_role_id VARCHAR(160) NOT NULL,
    permission_key VARCHAR(180) NOT NULL,
    tenant_id BIGINT REFERENCES companies(id),
    scope_type VARCHAR(16) NOT NULL DEFAULT 'PLATFORM',
    mapping_effect VARCHAR(20) NOT NULL DEFAULT 'ALLOW',
    conditional_expression VARCHAR(300),
    lifecycle_status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    governance_state VARCHAR(24) NOT NULL DEFAULT 'CONFIGURED_UNVERIFIED',
    created_by BIGINT REFERENCES users(id),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_iam_m52_map_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_iam_m52_map_effect CHECK (mapping_effect IN ('ALLOW', 'EXPLICIT_DENY')),
    CONSTRAINT chk_iam_m52_map_lifecycle CHECK (lifecycle_status IN ('DRAFT', 'APPROVED', 'PUBLISHED', 'RETIRED')),
    CONSTRAINT chk_iam_m52_map_version CHECK (version >= 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_iam_m52_mapping_platform
    ON iam_m52_role_permission_mappings (canonical_role_id, permission_key) WHERE tenant_id IS NULL;
CREATE UNIQUE INDEX IF NOT EXISTS uk_iam_m52_mapping_tenant
    ON iam_m52_role_permission_mappings (tenant_id, canonical_role_id, permission_key) WHERE tenant_id IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_iam_m52_mapping_role
    ON iam_m52_role_permission_mappings (canonical_role_id, lifecycle_status);

CREATE TABLE IF NOT EXISTS iam_m52_mapping_change_requests (
    id BIGSERIAL PRIMARY KEY,
    request_code VARCHAR(64) NOT NULL UNIQUE,
    request_kind VARCHAR(32) NOT NULL,
    tenant_id BIGINT REFERENCES companies(id),
    scope_type VARCHAR(16) NOT NULL DEFAULT 'PLATFORM',
    target_identifier VARCHAR(180) NOT NULL,
    payload_json TEXT NOT NULL,
    impact_summary VARCHAR(1000) NOT NULL,
    justification VARCHAR(500) NOT NULL,
    requested_state VARCHAR(24) NOT NULL DEFAULT 'REQUESTED',
    approved_state VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    published_state VARCHAR(24) NOT NULL DEFAULT 'NOT_PUBLISHED',
    effective_state VARCHAR(24) NOT NULL DEFAULT 'NOT_EFFECTIVE',
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING_APPROVAL',
    requester_id BIGINT NOT NULL REFERENCES users(id),
    approver_id BIGINT REFERENCES users(id),
    executor_id BIGINT REFERENCES users(id),
    decision_reason VARCHAR(500),
    execution_blocker_reason VARCHAR(500),
    correlation_id VARCHAR(120) NOT NULL,
    requested_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at TIMESTAMPTZ,
    published_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_iam_m52_req_kind CHECK (request_kind IN ('BULK_MATRIX_MAPPING', 'PERMISSION_METADATA', 'HIERARCHY_CHANGE', 'BUNDLE_CHANGE')),
    CONSTRAINT chk_iam_m52_req_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_iam_m52_req_status CHECK (status IN ('PENDING_APPROVAL', 'APPROVED', 'PUBLISHED', 'EXECUTION_BLOCKED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT chk_iam_m52_no_self_approve CHECK (approver_id IS NULL OR approver_id <> requester_id),
    CONSTRAINT chk_iam_m52_no_self_execute CHECK (executor_id IS NULL OR (executor_id <> requester_id AND (approver_id IS NULL OR executor_id <> approver_id))),
    CONSTRAINT chk_iam_m52_req_version CHECK (version >= 0)
);

CREATE INDEX IF NOT EXISTS idx_iam_m52_req_status
    ON iam_m52_mapping_change_requests (status, requested_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS iam_m52_audit_history (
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
    CONSTRAINT chk_iam_m52_audit_outcome CHECK (outcome IN ('SUCCESS', 'DENIED', 'BLOCKED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_iam_m52_audit_occurred
    ON iam_m52_audit_history (occurred_at DESC, id DESC);

CREATE OR REPLACE FUNCTION reject_iam_m52_audit_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'iam_m52_audit_history is append-only' USING ERRCODE = '42501';
END;
$$;

DROP TRIGGER IF EXISTS trg_iam_m52_audit_immutable ON iam_m52_audit_history;
CREATE TRIGGER trg_iam_m52_audit_immutable
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_m52_audit_history
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_m52_audit_mutation();
