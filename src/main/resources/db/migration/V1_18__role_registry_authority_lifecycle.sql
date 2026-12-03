-- Module 11 governed authority.  Nothing in this migration grants an authority.
ALTER TABLE iam_role_registry_governance_requests DROP CONSTRAINT chk_role_governance_status;
ALTER TABLE iam_role_registry_governance_requests ADD CONSTRAINT chk_role_governance_status
    CHECK (status IN ('PENDING','APPROVED','ACTIVATED','REVOKED','EXPIRED','REJECTED','CANCELLED','INVALIDATED'));
CREATE TABLE iam_role_registry_governance_approvals (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT NOT NULL UNIQUE REFERENCES iam_role_registry_governance_requests(id),
    approver_id BIGINT NOT NULL REFERENCES users(id),
    request_version BIGINT NOT NULL,
    approved_expires_at TIMESTAMPTZ NOT NULL,
    justification VARCHAR(500) NOT NULL,
    evidence_ref VARCHAR(160) NOT NULL,
    approved_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    consumed_at TIMESTAMPTZ,
    CONSTRAINT chk_role_registry_approval_expiry CHECK (approved_expires_at > approved_at)
);
CREATE INDEX idx_role_registry_approval_approver ON iam_role_registry_governance_approvals(approver_id, approved_at DESC);

-- Provisioned only through the separately controlled operator runbook; no eligibility is seeded.
CREATE TABLE iam_role_registry_approver_eligibilities (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    operation_scope VARCHAR(32) NOT NULL,
    status VARCHAR(20) NOT NULL,
    valid_from TIMESTAMPTZ NOT NULL,
    valid_until TIMESTAMPTZ NOT NULL,
    evidence_ref VARCHAR(160) NOT NULL,
    revoked_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_role_registry_eligibility_scope CHECK (operation_scope IN ('CREATE_DRAFT','UPDATE_METADATA','TRANSITION_LIFECYCLE','MANAGE_MAPPING')),
    CONSTRAINT chk_role_registry_eligibility_status CHECK (status IN ('ACTIVE','SUSPENDED','REVOKED','EXPIRED')),
    CONSTRAINT chk_role_registry_eligibility_window CHECK (valid_until > valid_from),
    CONSTRAINT chk_role_registry_eligibility_revoke CHECK ((status = 'REVOKED') = (revoked_at IS NOT NULL))
);
CREATE INDEX idx_role_registry_eligibility_lookup ON iam_role_registry_approver_eligibilities(user_id, tenant_id, operation_scope, status, valid_until);

CREATE TABLE iam_role_registry_authorities (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT NOT NULL UNIQUE REFERENCES iam_role_registry_governance_requests(id),
    requester_id BIGINT NOT NULL REFERENCES users(id),
    approver_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    operation_scope VARCHAR(32) NOT NULL,
    status VARCHAR(20) NOT NULL,
    valid_from TIMESTAMPTZ NOT NULL,
    valid_until TIMESTAMPTZ NOT NULL,
    activated_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    revoked_by BIGINT REFERENCES users(id),
    revocation_reason VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_role_registry_authority_scope CHECK (operation_scope IN ('CREATE_DRAFT','UPDATE_METADATA','TRANSITION_LIFECYCLE','MANAGE_MAPPING')),
    CONSTRAINT chk_role_registry_authority_status CHECK (status IN ('APPROVED','ACTIVE','SUSPENDED','EXPIRED','REVOKED','CANCELLED','INVALIDATED')),
    CONSTRAINT chk_role_registry_authority_window CHECK (valid_until > valid_from AND valid_until <= valid_from + INTERVAL '24 hours'),
    CONSTRAINT chk_role_registry_authority_revocation CHECK ((status = 'REVOKED') = (revoked_at IS NOT NULL))
);
CREATE INDEX idx_role_registry_authority_lookup ON iam_role_registry_authorities(requester_id, tenant_id, operation_scope, status, valid_until);

ALTER TABLE iam_canonical_roles
    ADD COLUMN modified_at TIMESTAMPTZ,
    ADD COLUMN modified_by BIGINT REFERENCES users(id),
    ADD COLUMN current_revision BIGINT NOT NULL DEFAULT 1,
    ADD CONSTRAINT chk_canonical_role_current_revision CHECK (current_revision > 0);
ALTER TABLE iam_canonical_roles DROP CONSTRAINT chk_canonical_role_lifecycle;
ALTER TABLE iam_canonical_roles ADD CONSTRAINT chk_canonical_role_lifecycle
    CHECK (lifecycle IN ('DRAFT','REVIEWED','ACTIVE','SUSPENDED','DEPRECATED','RETIRED','ARCHIVED'));

ALTER TABLE iam_legacy_role_mappings
    ADD COLUMN lifecycle VARCHAR(20) NOT NULL DEFAULT 'PROPOSED',
    ADD COLUMN approval_id BIGINT REFERENCES iam_role_registry_governance_approvals(id),
    ADD COLUMN modified_at TIMESTAMPTZ,
    ADD CONSTRAINT chk_legacy_role_mapping_lifecycle CHECK (lifecycle IN ('PROPOSED','REVIEWED','ACTIVE','SUSPENDED','REJECTED','RETIRED'));
