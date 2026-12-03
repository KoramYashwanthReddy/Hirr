-- Module 45: Centralized Separation of Duties (SoD), Conflict Matrix & Maker-Checker Dual Control.
-- Unclassified sensitive actions remain blocked; approval alone never executes an action;
-- canonical-person separation and fail-closed governance checks apply.

CREATE TABLE IF NOT EXISTS iam_sod_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_code VARCHAR(64) NOT NULL UNIQUE,
    rule_type VARCHAR(32) NOT NULL,
    subject_a VARCHAR(180) NOT NULL,
    subject_b VARCHAR(180) NOT NULL,
    scope_type VARCHAR(20) NOT NULL,
    tenant_id BIGINT REFERENCES companies(id),
    enforcement_mode VARCHAR(20) NOT NULL DEFAULT 'BLOCK',
    policy_version VARCHAR(40) NOT NULL,
    approval_reference VARCHAR(160) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT NOT NULL REFERENCES users(id),
    approved_by BIGINT REFERENCES users(id),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_sod_rule_type CHECK (rule_type IN ('STATIC_ROLE', 'STATIC_PERMISSION', 'DYNAMIC_SESSION', 'HISTORICAL_TRANSACTION')),
    CONSTRAINT chk_sod_rule_subjects CHECK (lower(trim(subject_a)) <> lower(trim(subject_b))),
    CONSTRAINT chk_sod_rule_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_sod_rule_mode CHECK (enforcement_mode IN ('BLOCK', 'INVESTIGATE')),
    CONSTRAINT chk_sod_rule_status CHECK (status IN ('DRAFT', 'ACTIVE', 'SUSPENDED', 'REVOKED')),
    CONSTRAINT chk_sod_rule_sep CHECK (approved_by IS NULL OR approved_by <> created_by)
);

CREATE INDEX IF NOT EXISTS idx_sod_rules_status_scope ON iam_sod_rules (status, scope_type, tenant_id);

CREATE TABLE IF NOT EXISTS iam_sensitive_action_classifications (
    id BIGSERIAL PRIMARY KEY,
    action_code VARCHAR(80) NOT NULL UNIQUE,
    action_name VARCHAR(160) NOT NULL,
    classification VARCHAR(20) NOT NULL,
    required_approvers INTEGER NOT NULL,
    requires_security_governance BOOLEAN NOT NULL,
    policy_version VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_sod_action_class CHECK (classification IN ('STANDARD', 'SENSITIVE', 'PRIVILEGED')),
    CONSTRAINT chk_sod_action_quorum CHECK (
        (classification = 'STANDARD' AND required_approvers >= 1)
        OR (classification IN ('SENSITIVE', 'PRIVILEGED') AND required_approvers >= 2 AND requires_security_governance = TRUE)
    ),
    CONSTRAINT chk_sod_action_status CHECK (status IN ('ACTIVE', 'SUSPENDED'))
);

INSERT INTO iam_sensitive_action_classifications
(action_code, action_name, classification, required_approvers, requires_security_governance, policy_version, status)
VALUES
    ('ROLE_CHANGE', 'Assign or Modify Canonical Role', 'SENSITIVE', 2, TRUE, 'V1.0.0', 'ACTIVE'),
    ('PERMISSION_CHANGE', 'Grant or Modify Direct Permission', 'SENSITIVE', 2, TRUE, 'V1.0.0', 'ACTIVE'),
    ('POLICY_PUBLISH', 'Publish Authorization Policy Version', 'PRIVILEGED', 2, TRUE, 'V1.0.0', 'ACTIVE'),
    ('PRIVILEGED_ELEVATION', 'Activate JIT or Break-Glass Elevation', 'PRIVILEGED', 2, TRUE, 'V1.0.0', 'ACTIVE'),
    ('GOVERNANCE_ENROLLMENT', 'Enroll or Modify Governance Authority', 'PRIVILEGED', 2, TRUE, 'V1.0.0', 'ACTIVE'),
    ('OWNERSHIP_TRANSFER', 'Transfer Company Ownership', 'PRIVILEGED', 2, TRUE, 'V1.0.0', 'ACTIVE')
ON CONFLICT (action_code) DO NOTHING;

CREATE TABLE IF NOT EXISTS iam_dual_control_requests (
    id BIGSERIAL PRIMARY KEY,
    action_code VARCHAR(80) NOT NULL,
    classification VARCHAR(20) NOT NULL,
    scope_type VARCHAR(20) NOT NULL,
    tenant_id BIGINT REFERENCES companies(id),
    resource_type VARCHAR(64),
    resource_id VARCHAR(120),
    maker_id BIGINT NOT NULL REFERENCES users(id),
    maker_person_key VARCHAR(160) NOT NULL,
    target_principal_id BIGINT REFERENCES users(id),
    target_person_key VARCHAR(160),
    issuer_id BIGINT REFERENCES users(id),
    parameters_json TEXT NOT NULL,
    intent_digest VARCHAR(128) NOT NULL,
    policy_version VARCHAR(40) NOT NULL,
    required_approvals INTEGER NOT NULL,
    requires_security_governance BOOLEAN NOT NULL,
    security_governance_approved BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(32) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    executed_at TIMESTAMPTZ,
    execution_result VARCHAR(500),
    idempotency_key VARCHAR(120),
    security_revision BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_dc_req_class CHECK (classification IN ('STANDARD', 'SENSITIVE', 'PRIVILEGED')),
    CONSTRAINT chk_dc_req_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type IN ('COMPANY', 'RESOURCE') AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_dc_req_status CHECK (status IN ('PENDING_APPROVAL', 'APPROVED_READY', 'EXECUTION_BLOCKED', 'EXECUTED', 'REJECTED', 'CANCELLED', 'EXPIRED')),
    CONSTRAINT chk_dc_req_sep CHECK (target_principal_id IS NULL OR maker_id <> target_principal_id),
    CONSTRAINT chk_dc_req_quorum CHECK (required_approvals >= 1),
    CONSTRAINT chk_dc_req_revision CHECK (security_revision >= 0 AND version >= 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_dc_req_idempotency
    ON iam_dual_control_requests (idempotency_key)
    WHERE idempotency_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_dc_req_tenant_status ON iam_dual_control_requests (tenant_id, status, expires_at);

CREATE TABLE IF NOT EXISTS iam_dual_control_approvals (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT NOT NULL REFERENCES iam_dual_control_requests(id),
    approver_id BIGINT NOT NULL REFERENCES users(id),
    canonical_person_key VARCHAR(160) NOT NULL,
    approver_role VARCHAR(40) NOT NULL,
    is_security_governance BOOLEAN NOT NULL DEFAULT FALSE,
    decision VARCHAR(16) NOT NULL,
    justification VARCHAR(500) NOT NULL,
    intent_digest VARCHAR(128) NOT NULL,
    decided_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_dc_app_decision CHECK (decision IN ('APPROVE', 'REJECT')),
    CONSTRAINT uk_dc_app_req_user UNIQUE (request_id, approver_id),
    CONSTRAINT uk_dc_app_req_person UNIQUE (request_id, canonical_person_key)
);

CREATE TABLE IF NOT EXISTS iam_sod_conflicts (
    id BIGSERIAL PRIMARY KEY,
    rule_id BIGINT REFERENCES iam_sod_rules(id),
    conflict_type VARCHAR(32) NOT NULL,
    principal_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    dual_control_request_id BIGINT REFERENCES iam_dual_control_requests(id),
    subject_a VARCHAR(180) NOT NULL,
    subject_b VARCHAR(180) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'OPEN',
    detected_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    investigator_id BIGINT REFERENCES users(id),
    remediation_notes VARCHAR(1000),
    resolved_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_sod_conf_type CHECK (conflict_type IN ('STATIC_ROLE', 'STATIC_PERMISSION', 'DYNAMIC_SESSION', 'HISTORICAL_TRANSACTION')),
    CONSTRAINT chk_sod_conf_status CHECK (status IN ('OPEN', 'UNDER_INVESTIGATION', 'REMEDIATED', 'WAIVED_BLOCKED'))
);

CREATE INDEX IF NOT EXISTS idx_sod_conflicts_status ON iam_sod_conflicts (tenant_id, status, detected_at DESC);

CREATE TABLE IF NOT EXISTS iam_sod_governance_history (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT REFERENCES iam_dual_control_requests(id),
    conflict_id BIGINT REFERENCES iam_sod_conflicts(id),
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

CREATE OR REPLACE FUNCTION reject_iam_sod_history_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'IAM SoD governance history is append-only' USING ERRCODE = '42501';
END;
$$;

DROP TRIGGER IF EXISTS trg_iam_sod_history_append_only ON iam_sod_governance_history;
CREATE TRIGGER trg_iam_sod_history_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_sod_governance_history
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_sod_history_mutation();
