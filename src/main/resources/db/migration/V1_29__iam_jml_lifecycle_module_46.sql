-- Module 46: Centralized Joiner-Mover-Leaver (JML) Access Lifecycle Management.
-- Enforces default-deny, obsolete access revocation before replacement provisioning,
-- fail-closed canonical authority checks, idempotency, and append-only audit history.

CREATE TABLE IF NOT EXISTS iam_jml_cases (
    id BIGSERIAL PRIMARY KEY,
    case_type VARCHAR(20) NOT NULL,
    principal_id BIGINT NOT NULL REFERENCES users(id),
    requester_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    scope_type VARCHAR(20) NOT NULL,
    identity_category VARCHAR(32) NOT NULL,
    department VARCHAR(120),
    team VARCHAR(120),
    workspace VARCHAR(120),
    current_roles_json TEXT NOT NULL DEFAULT '[]',
    proposed_roles_json TEXT NOT NULL DEFAULT '[]',
    current_permissions_json TEXT NOT NULL DEFAULT '[]',
    proposed_permissions_json TEXT NOT NULL DEFAULT '[]',
    removed_roles_json TEXT NOT NULL DEFAULT '[]',
    removed_permissions_json TEXT NOT NULL DEFAULT '[]',
    status VARCHAR(24) NOT NULL,
    effective_at TIMESTAMPTZ NOT NULL,
    approved_by BIGINT REFERENCES users(id),
    approved_at TIMESTAMPTZ,
    approval_reference VARCHAR(160),
    executed_at TIMESTAMPTZ,
    verified_by BIGINT REFERENCES users(id),
    verified_at TIMESTAMPTZ,
    reassignment_target_id BIGINT REFERENCES users(id),
    justification VARCHAR(500) NOT NULL,
    idempotency_key VARCHAR(120),
    event_sequence BIGINT NOT NULL DEFAULT 1,
    security_revision BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_jml_case_type CHECK (case_type IN ('JOINER', 'MOVER', 'LEAVER', 'REHIRE')),
    CONSTRAINT chk_jml_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_jml_category CHECK (identity_category IN ('EMPLOYEE', 'COMPANY_MEMBER', 'RECRUITER', 'SUPPORT_PERSONNEL', 'ADMINISTRATOR')),
    CONSTRAINT chk_jml_status CHECK (status IN (
        'DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'SCHEDULED', 'PROVISIONING_BLOCKED',
        'IN_PROGRESS', 'COMPLETED', 'PARTIAL_FAILURE', 'FAILED', 'VERIFIED', 'REJECTED', 'CANCELLED'
    )),
    CONSTRAINT chk_jml_approval_sep CHECK (approved_by IS NULL OR (approved_by <> principal_id AND approved_by <> requester_id)),
    CONSTRAINT chk_jml_verify_sep CHECK (verified_by IS NULL OR verified_by <> principal_id),
    CONSTRAINT chk_jml_seq_rev CHECK (event_sequence >= 1 AND security_revision >= 0 AND version >= 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_jml_case_idempotency
    ON iam_jml_cases (idempotency_key)
    WHERE idempotency_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_jml_cases_lifecycle ON iam_jml_cases (status, effective_at);
CREATE INDEX IF NOT EXISTS idx_jml_cases_tenant_status ON iam_jml_cases (tenant_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_jml_cases_principal ON iam_jml_cases (principal_id, created_at DESC);

CREATE TABLE IF NOT EXISTS iam_jml_provisioning_tasks (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES iam_jml_cases(id),
    task_order INTEGER NOT NULL,
    task_type VARCHAR(40) NOT NULL,
    target_identifier VARCHAR(180) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 3,
    last_error VARCHAR(500),
    executed_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_jml_task_type CHECK (task_type IN (
        'VERIFY_IDENTITY', 'VERIFY_MEMBERSHIP', 'SOD_CHECK', 'REVOKE_OBSOLETE_ACCESS',
        'PROVISION_ACCESS', 'REVOKE_TEMPORAL_ACCESS', 'REVOKE_PRIVILEGED_SESSIONS',
        'INVALIDATE_TOKENS', 'REASSIGN_OWNERSHIP', 'VERIFY_OFFBOARDING'
    )),
    CONSTRAINT chk_jml_task_status CHECK (status IN ('PENDING', 'BLOCKED', 'COMPLETED', 'FAILED', 'SKIPPED')),
    CONSTRAINT chk_jml_task_attempts CHECK (attempt_count >= 0 AND max_attempts >= 1),
    CONSTRAINT uk_jml_task_unique UNIQUE (case_id, task_order, task_type, target_identifier)
);

CREATE INDEX IF NOT EXISTS idx_jml_tasks_case ON iam_jml_provisioning_tasks (case_id, task_order);

CREATE TABLE IF NOT EXISTS iam_jml_execution_history (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES iam_jml_cases(id),
    principal_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    event_type VARCHAR(48) NOT NULL,
    previous_status VARCHAR(24),
    new_status VARCHAR(24) NOT NULL,
    actor_id BIGINT,
    actor_username VARCHAR(160) NOT NULL,
    details VARCHAR(500) NOT NULL,
    security_revision BIGINT NOT NULL DEFAULT 0,
    correlation_id VARCHAR(120),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_jml_history_case ON iam_jml_execution_history (case_id, created_at DESC);

CREATE OR REPLACE FUNCTION reject_iam_jml_history_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'IAM JML execution history is append-only' USING ERRCODE = '42501';
END;
$$;

DROP TRIGGER IF EXISTS trg_iam_jml_history_append_only ON iam_jml_execution_history;
CREATE TRIGGER trg_iam_jml_history_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_jml_execution_history
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_jml_history_mutation();
