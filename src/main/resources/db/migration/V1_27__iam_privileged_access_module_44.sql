-- Module 44: Enterprise Privileged Access Management (PAM), JIT Elevation & Break-Glass.
-- Eligibility never grants permissions independently; canonical-person separation,
-- independent approval quorum, bound step-up auth, and fail-closed authority gates apply.

CREATE TABLE IF NOT EXISTS iam_privileged_eligibilities (
    id BIGSERIAL PRIMARY KEY,
    principal_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    scope_type VARCHAR(20) NOT NULL,
    resource_type VARCHAR(64),
    resource_id VARCHAR(120),
    target_type VARCHAR(20) NOT NULL,
    canonical_identifier VARCHAR(180) NOT NULL,
    allowed_mode VARCHAR(20) NOT NULL,
    max_duration_minutes INTEGER NOT NULL,
    requires_step_up BOOLEAN NOT NULL DEFAULT TRUE,
    required_approvers INTEGER NOT NULL DEFAULT 2,
    requires_security_governance BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    valid_from TIMESTAMPTZ NOT NULL,
    valid_until TIMESTAMPTZ,
    granted_by BIGINT NOT NULL REFERENCES users(id),
    approval_reference VARCHAR(160) NOT NULL,
    justification VARCHAR(500) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_pam_elig_scope CHECK (
        (scope_type = 'PLATFORM' AND tenant_id IS NULL)
        OR (scope_type IN ('COMPANY', 'RESOURCE') AND tenant_id IS NOT NULL)
    ),
    CONSTRAINT chk_pam_elig_resource CHECK (
        (scope_type = 'RESOURCE' AND resource_type IS NOT NULL AND resource_id IS NOT NULL)
        OR (scope_type <> 'RESOURCE')
    ),
    CONSTRAINT chk_pam_elig_target CHECK (target_type IN ('ROLE', 'PERMISSION')),
    CONSTRAINT chk_pam_elig_mode CHECK (allowed_mode IN ('JIT_ELEVATION', 'BREAK_GLASS', 'BOTH')),
    CONSTRAINT chk_pam_elig_duration CHECK (
        max_duration_minutes >= 1
        AND ((allowed_mode = 'BREAK_GLASS' AND max_duration_minutes <= 60) OR (allowed_mode IN ('JIT_ELEVATION', 'BOTH') AND max_duration_minutes <= 240))
    ),
    CONSTRAINT chk_pam_elig_quorum CHECK (required_approvers >= 2),
    CONSTRAINT chk_pam_elig_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'REVOKED', 'EXPIRED')),
    CONSTRAINT chk_pam_elig_window CHECK (valid_until IS NULL OR valid_until > valid_from),
    CONSTRAINT chk_pam_elig_self CHECK (principal_id <> granted_by)
);

CREATE INDEX IF NOT EXISTS idx_pam_elig_principal_status
    ON iam_privileged_eligibilities (principal_id, status, valid_until);
CREATE INDEX IF NOT EXISTS idx_pam_elig_tenant_status
    ON iam_privileged_eligibilities (tenant_id, status);

CREATE TABLE IF NOT EXISTS iam_privileged_sessions (
    id BIGSERIAL PRIMARY KEY,
    eligibility_id BIGINT NOT NULL REFERENCES iam_privileged_eligibilities(id),
    principal_id BIGINT NOT NULL REFERENCES users(id),
    requester_id BIGINT NOT NULL REFERENCES users(id),
    issuer_id BIGINT REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    scope_type VARCHAR(20) NOT NULL,
    resource_type VARCHAR(64),
    resource_id VARCHAR(120),
    target_type VARCHAR(20) NOT NULL,
    canonical_identifier VARCHAR(180) NOT NULL,
    access_mode VARCHAR(20) NOT NULL,
    status VARCHAR(32) NOT NULL,
    requested_duration_minutes INTEGER NOT NULL,
    effective_from TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    justification VARCHAR(500) NOT NULL,
    incident_reference VARCHAR(120),
    intent_digest VARCHAR(128) NOT NULL,
    required_approvals INTEGER NOT NULL DEFAULT 2,
    security_governance_approved BOOLEAN NOT NULL DEFAULT FALSE,
    step_up_token VARCHAR(64),
    step_up_verified_at TIMESTAMPTZ,
    activated_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    revoked_by BIGINT REFERENCES users(id),
    revocation_reason VARCHAR(500),
    expired_at TIMESTAMPTZ,
    review_status VARCHAR(24) NOT NULL DEFAULT 'NOT_REQUIRED',
    reviewed_by BIGINT REFERENCES users(id),
    reviewed_at TIMESTAMPTZ,
    review_findings VARCHAR(1000),
    linked_temporal_access_id BIGINT REFERENCES iam_temporal_access_requests(id),
    security_revision BIGINT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(120),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_pam_sess_mode CHECK (access_mode IN ('JIT_ELEVATION', 'BREAK_GLASS')),
    CONSTRAINT chk_pam_sess_duration CHECK (
        (access_mode = 'JIT_ELEVATION' AND requested_duration_minutes BETWEEN 1 AND 240)
        OR (access_mode = 'BREAK_GLASS' AND requested_duration_minutes BETWEEN 1 AND 60)
    ),
    CONSTRAINT chk_pam_sess_incident CHECK (
        (access_mode = 'BREAK_GLASS' AND incident_reference IS NOT NULL AND length(trim(incident_reference)) > 0)
        OR (access_mode = 'JIT_ELEVATION')
    ),
    CONSTRAINT chk_pam_sess_scope CHECK (
        (scope_type = 'PLATFORM' AND tenant_id IS NULL)
        OR (scope_type IN ('COMPANY', 'RESOURCE') AND tenant_id IS NOT NULL)
    ),
    CONSTRAINT chk_pam_sess_status CHECK (status IN (
        'PENDING_APPROVAL', 'APPROVED_AWAITING_STEP_UP', 'ACTIVATION_BLOCKED',
        'ACTIVE', 'EXPIRED', 'REVOKED', 'REJECTED', 'CANCELLED'
    )),
    CONSTRAINT chk_pam_sess_review_status CHECK (review_status IN (
        'NOT_REQUIRED', 'PENDING_REVIEW', 'UNDER_INVESTIGATION', 'REVIEWED_APPROVED', 'REVIEWED_FLAGGED'
    )),
    CONSTRAINT chk_pam_sess_quorum CHECK (required_approvals >= 2),
    CONSTRAINT chk_pam_sess_window CHECK (expires_at IS NULL OR effective_from IS NULL OR expires_at > effective_from),
    CONSTRAINT chk_pam_sess_person_sep CHECK (principal_id <> requester_id),
    CONSTRAINT chk_pam_sess_revision CHECK (security_revision >= 0 AND version >= 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_pam_sess_idempotency
    ON iam_privileged_sessions (idempotency_key)
    WHERE idempotency_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_pam_sess_lifecycle
    ON iam_privileged_sessions (status, expires_at);
CREATE INDEX IF NOT EXISTS idx_pam_sess_tenant_status
    ON iam_privileged_sessions (tenant_id, status, expires_at);
CREATE INDEX IF NOT EXISTS idx_pam_sess_review
    ON iam_privileged_sessions (access_mode, review_status);

CREATE TABLE IF NOT EXISTS iam_privileged_approvals (
    id BIGSERIAL PRIMARY KEY,
    session_id BIGINT NOT NULL REFERENCES iam_privileged_sessions(id),
    approver_id BIGINT NOT NULL REFERENCES users(id),
    approver_role VARCHAR(40) NOT NULL,
    is_security_governance BOOLEAN NOT NULL DEFAULT FALSE,
    decision VARCHAR(16) NOT NULL,
    justification VARCHAR(500) NOT NULL,
    intent_digest VARCHAR(128) NOT NULL,
    decided_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_pam_approval_decision CHECK (decision IN ('APPROVE', 'REJECT')),
    CONSTRAINT uk_pam_approval_session_approver UNIQUE (session_id, approver_id)
);

CREATE TABLE IF NOT EXISTS iam_privileged_activity_history (
    id BIGSERIAL PRIMARY KEY,
    session_id BIGINT REFERENCES iam_privileged_sessions(id),
    eligibility_id BIGINT REFERENCES iam_privileged_eligibilities(id),
    principal_id BIGINT NOT NULL REFERENCES users(id),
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

CREATE INDEX IF NOT EXISTS idx_pam_history_session
    ON iam_privileged_activity_history (session_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_pam_history_tenant
    ON iam_privileged_activity_history (tenant_id, created_at DESC);

CREATE OR REPLACE FUNCTION reject_iam_pam_history_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'IAM privileged activity history is append-only' USING ERRCODE = '42501';
END;
$$;

DROP TRIGGER IF EXISTS trg_iam_pam_history_append_only ON iam_privileged_activity_history;
CREATE TRIGGER trg_iam_pam_history_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_privileged_activity_history
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_pam_history_mutation();
