ALTER TABLE iam_role_assignments
    ADD COLUMN activated_at TIMESTAMPTZ,
    ADD COLUMN suspended_at TIMESTAMPTZ,
    ADD COLUMN revoked_at TIMESTAMPTZ,
    ADD COLUMN expired_at TIMESTAMPTZ,
    ADD COLUMN security_revision BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_iam_role_assignment_security_revision CHECK (security_revision >= 0);

ALTER TABLE iam_direct_permission_grants
    ADD COLUMN activated_at TIMESTAMPTZ,
    ADD COLUMN suspended_at TIMESTAMPTZ,
    ADD COLUMN revoked_at TIMESTAMPTZ,
    ADD COLUMN expired_at TIMESTAMPTZ,
    ADD COLUMN security_revision BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_iam_permission_grant_security_revision CHECK (security_revision >= 0);

CREATE INDEX idx_iam_role_assignments_principal_revision ON iam_role_assignments (principal_id, security_revision DESC);
CREATE INDEX idx_iam_permission_grants_principal_revision ON iam_direct_permission_grants (principal_id, security_revision DESC);
