-- HIAM Module 51: Enterprise IAM Administration Console & Governed Role Lifecycle Workspace
-- Preserves authoritative iam_canonical_roles / iam_canonical_role_versions without duplication.
-- Does not seed governance enrollments, bypass NO-GO controls, or activate blocked mutations.

CREATE TABLE IF NOT EXISTS iam_admin_role_change_requests (
    id BIGSERIAL PRIMARY KEY,
    request_code VARCHAR(64) NOT NULL UNIQUE,
    request_type VARCHAR(32) NOT NULL,
    target_role_id BIGINT REFERENCES iam_canonical_roles(id),
    source_role_id BIGINT REFERENCES iam_canonical_roles(id),
    tenant_id BIGINT REFERENCES companies(id),
    scope_type VARCHAR(16) NOT NULL,
    namespace VARCHAR(60) NOT NULL,
    role_code VARCHAR(80) NOT NULL,
    classification VARCHAR(80) NOT NULL,
    owner VARCHAR(160) NOT NULL,
    provenance VARCHAR(500) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    protected_role BOOLEAN NOT NULL DEFAULT FALSE,
    target_lifecycle VARCHAR(20),
    justification VARCHAR(500) NOT NULL,
    impact_summary VARCHAR(1000) NOT NULL,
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
    expected_role_version BIGINT,
    requested_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at TIMESTAMPTZ,
    published_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_iam_m51_req_type CHECK (request_type IN ('CREATE_ROLE', 'CLONE_ROLE', 'UPDATE_METADATA', 'TRANSITION_LIFECYCLE')),
    CONSTRAINT chk_iam_m51_req_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_iam_m51_req_status CHECK (status IN ('PENDING_APPROVAL', 'APPROVED', 'PUBLISHED', 'EXECUTION_BLOCKED', 'REJECTED', 'CANCELLED')),
    CONSTRAINT chk_iam_m51_no_self_approve CHECK (approver_id IS NULL OR approver_id <> requester_id),
    CONSTRAINT chk_iam_m51_no_self_execute CHECK (executor_id IS NULL OR (executor_id <> requester_id AND (approver_id IS NULL OR executor_id <> approver_id))),
    CONSTRAINT chk_iam_m51_req_version CHECK (version >= 0)
);

CREATE INDEX IF NOT EXISTS idx_iam_m51_req_status_created
    ON iam_admin_role_change_requests (status, requested_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_iam_m51_req_tenant_status
    ON iam_admin_role_change_requests (tenant_id, status, requested_at DESC);
CREATE INDEX IF NOT EXISTS idx_iam_m51_req_target_role
    ON iam_admin_role_change_requests (target_role_id, requested_at DESC);

CREATE TABLE IF NOT EXISTS iam_admin_activity_history (
    id BIGSERIAL PRIMARY KEY,
    event_code VARCHAR(64) NOT NULL UNIQUE,
    tenant_id BIGINT REFERENCES companies(id),
    actor_id BIGINT NOT NULL REFERENCES users(id),
    actor_role VARCHAR(64) NOT NULL,
    action_type VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_id VARCHAR(160) NOT NULL,
    outcome VARCHAR(24) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    correlation_id VARCHAR(120) NOT NULL,
    metadata_json TEXT NOT NULL DEFAULT '{}',
    occurred_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_iam_m51_activity_outcome CHECK (outcome IN ('SUCCESS', 'DENIED', 'BLOCKED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_iam_m51_activity_occurred
    ON iam_admin_activity_history (occurred_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_iam_m51_activity_tenant
    ON iam_admin_activity_history (tenant_id, occurred_at DESC);
CREATE INDEX IF NOT EXISTS idx_iam_m51_activity_target
    ON iam_admin_activity_history (target_type, target_id, occurred_at DESC);

CREATE OR REPLACE FUNCTION reject_iam_m51_activity_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'iam_admin_activity_history is append-only' USING ERRCODE = '42501';
END;
$$;

DROP TRIGGER IF EXISTS trg_iam_m51_activity_immutable ON iam_admin_activity_history;
CREATE TRIGGER trg_iam_m51_activity_immutable
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_admin_activity_history
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_m51_activity_mutation();
