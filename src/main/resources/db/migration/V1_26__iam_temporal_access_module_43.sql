-- Module 43: Enterprise Temporary Access Management & Time-Bound Assignments.
-- PostgreSQL remains the authoritative durable store; frontend countdowns and schedulers
-- never substitute for decision-time UTC interval enforcement (effective_from <= now < expires_at).

CREATE TABLE IF NOT EXISTS iam_temporal_access_requests (
    id BIGSERIAL PRIMARY KEY,
    principal_id BIGINT NOT NULL REFERENCES users(id),
    requester_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    scope_type VARCHAR(20) NOT NULL,
    resource_type VARCHAR(64),
    resource_id VARCHAR(120),
    organization_unit VARCHAR(120),
    target_type VARCHAR(20) NOT NULL,
    canonical_identifier VARCHAR(180) NOT NULL,
    grant_effect VARCHAR(10) NOT NULL DEFAULT 'ALLOW',
    access_tier VARCHAR(20) NOT NULL,
    request_kind VARCHAR(20) NOT NULL DEFAULT 'NEW',
    parent_temporal_id BIGINT REFERENCES iam_temporal_access_requests(id),
    linked_access_request_id BIGINT REFERENCES iam_access_requests(id),
    linked_role_assignment_id BIGINT REFERENCES iam_role_assignments(id),
    linked_permission_grant_id BIGINT REFERENCES iam_direct_permission_grants(id),
    status VARCHAR(24) NOT NULL,
    effective_from TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    justification VARCHAR(500) NOT NULL,
    approval_reference VARCHAR(160),
    approver_id BIGINT REFERENCES users(id),
    approved_at TIMESTAMPTZ,
    activated_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    revoked_by BIGINT REFERENCES users(id),
    revocation_reason VARCHAR(500),
    expired_at TIMESTAMPTZ,
    cancelled_at TIMESTAMPTZ,
    reminder_sent_at TIMESTAMPTZ,
    security_revision BIGINT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(120),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_temporal_access_window CHECK (expires_at > effective_from),
    CONSTRAINT chk_temporal_access_tier CHECK (access_tier IN ('STANDARD', 'SENSITIVE', 'JIT_PROTECTED', 'BREAK_GLASS')),
    CONSTRAINT chk_temporal_access_max_duration CHECK (
        (access_tier = 'STANDARD' AND expires_at <= effective_from + INTERVAL '7 days')
        OR (access_tier = 'SENSITIVE' AND expires_at <= effective_from + INTERVAL '24 hours')
        OR (access_tier = 'JIT_PROTECTED' AND expires_at <= effective_from + INTERVAL '4 hours')
        OR (access_tier = 'BREAK_GLASS' AND expires_at <= effective_from + INTERVAL '60 minutes')
    ),
    CONSTRAINT chk_temporal_access_scope CHECK (
        (scope_type = 'PLATFORM' AND tenant_id IS NULL)
        OR (scope_type IN ('COMPANY', 'RESOURCE', 'ORGANIZATION') AND tenant_id IS NOT NULL)
    ),
    CONSTRAINT chk_temporal_access_resource CHECK (
        (scope_type = 'RESOURCE' AND resource_type IS NOT NULL AND resource_id IS NOT NULL)
        OR (scope_type <> 'RESOURCE')
    ),
    CONSTRAINT chk_temporal_access_org CHECK (
        (scope_type = 'ORGANIZATION' AND organization_unit IS NOT NULL)
        OR (scope_type <> 'ORGANIZATION')
    ),
    CONSTRAINT chk_temporal_access_target CHECK (target_type IN ('ROLE', 'PERMISSION')),
    CONSTRAINT chk_temporal_access_effect CHECK (grant_effect IN ('ALLOW', 'DENY')),
    CONSTRAINT chk_temporal_access_kind CHECK (request_kind IN ('NEW', 'RENEWAL', 'EXTENSION')),
    CONSTRAINT chk_temporal_access_status CHECK (status IN (
        'DRAFT', 'PENDING_APPROVAL', 'APPROVED', 'ACTIVATION_BLOCKED',
        'SCHEDULED', 'ACTIVE', 'EXPIRING_SOON', 'EXPIRED', 'REVOKED', 'CANCELLED', 'REJECTED'
    )),
    CONSTRAINT chk_temporal_access_revision CHECK (security_revision >= 0 AND version >= 0)
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_iam_temporal_access_idempotency
    ON iam_temporal_access_requests (idempotency_key)
    WHERE idempotency_key IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_iam_temporal_access_lifecycle
    ON iam_temporal_access_requests (status, effective_from, expires_at);

CREATE INDEX IF NOT EXISTS idx_iam_temporal_access_tenant_status
    ON iam_temporal_access_requests (tenant_id, status, expires_at);

CREATE INDEX IF NOT EXISTS idx_iam_temporal_access_principal_status
    ON iam_temporal_access_requests (principal_id, status, expires_at);

CREATE INDEX IF NOT EXISTS idx_iam_temporal_access_reminder
    ON iam_temporal_access_requests (status, expires_at, reminder_sent_at);

CREATE TABLE IF NOT EXISTS iam_temporal_access_history (
    id BIGSERIAL PRIMARY KEY,
    temporal_access_id BIGINT NOT NULL REFERENCES iam_temporal_access_requests(id),
    principal_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    event_type VARCHAR(48) NOT NULL,
    previous_status VARCHAR(24),
    new_status VARCHAR(24) NOT NULL,
    actor_id BIGINT,
    actor_username VARCHAR(160) NOT NULL,
    details VARCHAR(500) NOT NULL,
    security_revision BIGINT NOT NULL,
    correlation_id VARCHAR(120),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_iam_temporal_access_history_item
    ON iam_temporal_access_history (temporal_access_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_iam_temporal_access_history_tenant
    ON iam_temporal_access_history (tenant_id, created_at DESC);

CREATE OR REPLACE FUNCTION reject_iam_temporal_history_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'IAM temporal access history is append-only' USING ERRCODE = '42501';
END;
$$;

DROP TRIGGER IF EXISTS trg_iam_temporal_access_history_append_only ON iam_temporal_access_history;
CREATE TRIGGER trg_iam_temporal_access_history_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_temporal_access_history
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_temporal_history_mutation();
