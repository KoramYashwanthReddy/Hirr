-- Requests are not authority. No active authority or approver is seeded.
CREATE TABLE iam_role_registry_governance_requests (
    id BIGSERIAL PRIMARY KEY,
    requester_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    operation_scope VARCHAR(32) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reason VARCHAR(500) NOT NULL,
    correlation_id VARCHAR(120) NOT NULL,
    requested_at TIMESTAMPTZ NOT NULL,
    requested_expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_role_governance_operation CHECK (operation_scope = 'CREATE_DRAFT'),
    CONSTRAINT chk_role_governance_status CHECK (status IN ('PENDING', 'REVOKED', 'EXPIRED')),
    CONSTRAINT chk_role_governance_duration CHECK (requested_expires_at > requested_at AND requested_expires_at <= requested_at + INTERVAL '24 hours'),
    CONSTRAINT chk_role_governance_revocation CHECK ((status = 'REVOKED') = (revoked_at IS NOT NULL)),
    CONSTRAINT chk_role_governance_request_version CHECK (version >= 0)
);
CREATE INDEX idx_role_governance_request_actor ON iam_role_registry_governance_requests(requester_id, status, requested_at DESC, id DESC);
CREATE INDEX idx_role_governance_request_tenant ON iam_role_registry_governance_requests(tenant_id, status, id);
