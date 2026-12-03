-- HIAM Module 50: Centralized Access Remediation, Governance Exceptions & Risk Acceptance

CREATE TABLE IF NOT EXISTS iam_remediation_cases (
    id BIGSERIAL PRIMARY KEY,
    case_code VARCHAR(64) NOT NULL UNIQUE,
    source_type VARCHAR(32) NOT NULL,
    source_record_id BIGINT,
    principal_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    scope_type VARCHAR(20) NOT NULL,
    target_type VARCHAR(24) NOT NULL,
    target_record_id BIGINT,
    canonical_identifier VARCHAR(180) NOT NULL,
    severity VARCHAR(16) NOT NULL,
    owner_id BIGINT REFERENCES users(id),
    plan_summary VARCHAR(500),
    plan_approved_by BIGINT REFERENCES users(id),
    plan_approved_at TIMESTAMPTZ,
    executed_by BIGINT REFERENCES users(id),
    executed_at TIMESTAMPTZ,
    verified_by BIGINT REFERENCES users(id),
    verified_at TIMESTAMPTZ,
    due_at TIMESTAMPTZ NOT NULL,
    escalated_at TIMESTAMPTZ,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    residual_risk_notes VARCHAR(500),
    reopen_count INTEGER NOT NULL DEFAULT 0,
    snapshot_security_revision BIGINT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(120),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_remediation_case_scope CHECK (
        (scope_type = 'PLATFORM' AND tenant_id IS NULL)
        OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)
    ),
    CONSTRAINT chk_remediation_no_self_approve CHECK (
        plan_approved_by IS NULL OR plan_approved_by <> principal_id
    ),
    CONSTRAINT chk_remediation_no_self_verify CHECK (
        verified_by IS NULL OR executed_by IS NULL OR verified_by <> executed_by
    )
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_remediation_case_idempotency
    ON iam_remediation_cases (idempotency_key) WHERE idempotency_key IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_remediation_cases_tenant_status
    ON iam_remediation_cases (tenant_id, status, due_at);

CREATE TABLE IF NOT EXISTS iam_governance_exceptions (
    id BIGSERIAL PRIMARY KEY,
    exception_code VARCHAR(64) NOT NULL UNIQUE,
    remediation_case_id BIGINT REFERENCES iam_remediation_cases(id) ON DELETE SET NULL,
    policy_reference VARCHAR(120) NOT NULL,
    principal_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    scope_type VARCHAR(20) NOT NULL,
    target_type VARCHAR(24) NOT NULL,
    canonical_identifier VARCHAR(180) NOT NULL,
    resource_scope VARCHAR(180) NOT NULL,
    requester_id BIGINT NOT NULL REFERENCES users(id),
    business_justification VARCHAR(500) NOT NULL,
    compensating_control VARCHAR(500) NOT NULL,
    evidence_reference VARCHAR(180) NOT NULL,
    risk_level VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'REQUESTED',
    approved_by BIGINT REFERENCES users(id),
    approved_at TIMESTAMPTZ,
    revoked_by BIGINT REFERENCES users(id),
    revoked_at TIMESTAMPTZ,
    revocation_reason VARCHAR(300),
    effective_from TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    reassessment_due_at TIMESTAMPTZ,
    renewal_count INTEGER NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(120),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_exception_scope CHECK (
        (scope_type = 'PLATFORM' AND tenant_id IS NULL)
        OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)
    ),
    CONSTRAINT chk_exception_validity CHECK (expires_at > effective_from),
    CONSTRAINT chk_exception_no_self_approval CHECK (
        approved_by IS NULL OR (approved_by <> requester_id AND approved_by <> principal_id)
    )
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_governance_exception_idempotency
    ON iam_governance_exceptions (idempotency_key) WHERE idempotency_key IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_governance_exceptions_status_expires
    ON iam_governance_exceptions (status, expires_at);

CREATE TABLE IF NOT EXISTS iam_risk_acceptances (
    id BIGSERIAL PRIMARY KEY,
    acceptance_code VARCHAR(64) NOT NULL UNIQUE,
    remediation_case_id BIGINT REFERENCES iam_remediation_cases(id) ON DELETE SET NULL,
    exception_id BIGINT REFERENCES iam_governance_exceptions(id) ON DELETE SET NULL,
    principal_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    scope_type VARCHAR(20) NOT NULL,
    residual_risk_level VARCHAR(16) NOT NULL,
    business_justification VARCHAR(500) NOT NULL,
    compensating_control VARCHAR(500) NOT NULL,
    requested_by BIGINT NOT NULL REFERENCES users(id),
    approved_by BIGINT REFERENCES users(id),
    approved_at TIMESTAMPTZ,
    review_due_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_APPROVAL',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_risk_acceptance_scope CHECK (
        (scope_type = 'PLATFORM' AND tenant_id IS NULL)
        OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)
    ),
    CONSTRAINT chk_risk_acceptance_no_self_approval CHECK (
        approved_by IS NULL OR (approved_by <> requested_by AND approved_by <> principal_id)
    )
);

CREATE TABLE IF NOT EXISTS iam_remediation_history (
    id BIGSERIAL PRIMARY KEY,
    remediation_case_id BIGINT,
    exception_id BIGINT,
    risk_acceptance_id BIGINT,
    principal_id BIGINT,
    tenant_id BIGINT,
    event_type VARCHAR(48) NOT NULL,
    previous_status VARCHAR(32),
    new_status VARCHAR(32) NOT NULL,
    actor_id BIGINT,
    actor_username VARCHAR(160) NOT NULL,
    details VARCHAR(500) NOT NULL,
    correlation_id VARCHAR(120),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_remediation_history_case
    ON iam_remediation_history (remediation_case_id, created_at DESC, id DESC);

CREATE OR REPLACE FUNCTION iam_remediation_history_immutable_fn() RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'iam_remediation_history is append-only and immutable'
        USING ERRCODE = '42501';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_iam_remediation_history_immutable ON iam_remediation_history;
CREATE TRIGGER trg_iam_remediation_history_immutable
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_remediation_history
    FOR EACH STATEMENT EXECUTE FUNCTION iam_remediation_history_immutable_fn();
