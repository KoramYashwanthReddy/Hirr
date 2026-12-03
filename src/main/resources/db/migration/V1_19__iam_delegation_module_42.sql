-- Module 42: delegation records are governed evidence and never direct permission grants.
CREATE TABLE IF NOT EXISTS iam_delegations (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT,
    delegator_id BIGINT NOT NULL REFERENCES users (id),
    recipient_id BIGINT NOT NULL REFERENCES users (id),
    parent_delegation_id BIGINT REFERENCES iam_delegations (id),
    root_delegation_id BIGINT,
    scope_type VARCHAR(20) NOT NULL,
    status VARCHAR(32) NOT NULL,
    justification VARCHAR(4000) NOT NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    security_revision BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_iam_delegation_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_iam_delegation_status CHECK (status IN ('DRAFT','PENDING_APPROVAL','APPROVED_GATED','ACTIVE','SUSPENDED','REVOKED','RELINQUISHED','EXPIRED','INVALIDATED')),
    CONSTRAINT chk_iam_delegation_distinct_participants CHECK (delegator_id <> recipient_id)
);
CREATE INDEX IF NOT EXISTS idx_iam_delegations_recipient_status ON iam_delegations (recipient_id, status, id);
CREATE INDEX IF NOT EXISTS idx_iam_delegations_parent ON iam_delegations (parent_delegation_id, id);

CREATE TABLE IF NOT EXISTS iam_delegation_permissions (
    id BIGSERIAL PRIMARY KEY,
    delegation_id BIGINT NOT NULL REFERENCES iam_delegations (id) ON DELETE CASCADE,
    canonical_permission VARCHAR(180) NOT NULL,
    CONSTRAINT uk_iam_delegation_permission UNIQUE (delegation_id, canonical_permission)
);
