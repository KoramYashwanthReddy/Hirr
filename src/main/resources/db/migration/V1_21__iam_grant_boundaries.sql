-- Boundaries are evidence only. No boundary is seeded or activated by this migration.
CREATE TABLE iam_grant_boundaries (
    id BIGSERIAL PRIMARY KEY,
    actor_id BIGINT NOT NULL REFERENCES users(id),
    target_id BIGINT NOT NULL REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    scope_type VARCHAR(20) NOT NULL,
    operation VARCHAR(40) NOT NULL,
    canonical_identifier VARCHAR(180) NOT NULL,
    status VARCHAR(20) NOT NULL,
    valid_from TIMESTAMPTZ NOT NULL,
    valid_until TIMESTAMPTZ NOT NULL,
    approval_reference VARCHAR(160) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_grant_boundary_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_grant_boundary_operation CHECK (operation IN ('ASSIGN_ROLE','ASSIGN_DIRECT_PERMISSION','REVOKE_ROLE','REVOKE_DIRECT_PERMISSION')),
    CONSTRAINT chk_grant_boundary_status CHECK (status IN ('DRAFT','ACTIVE','SUSPENDED','REVOKED','EXPIRED')),
    CONSTRAINT chk_grant_boundary_window CHECK (valid_until > valid_from),
    CONSTRAINT chk_grant_boundary_approval CHECK (length(trim(approval_reference)) > 0)
);
CREATE INDEX idx_grant_boundary_actor_scope ON iam_grant_boundaries (actor_id, scope_type, tenant_id, status, valid_until);
