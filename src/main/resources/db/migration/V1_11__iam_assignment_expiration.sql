-- Additive lifecycle support. NULL is an explicitly permanent assignment.
ALTER TABLE iam_role_assignments ADD COLUMN expires_at TIMESTAMPTZ;
ALTER TABLE iam_direct_permission_grants ADD COLUMN expires_at TIMESTAMPTZ;

ALTER TABLE iam_role_assignments
    ADD CONSTRAINT chk_iam_role_assignment_expiration
    CHECK (expires_at IS NULL OR expires_at > effective_at);

ALTER TABLE iam_direct_permission_grants
    ADD CONSTRAINT chk_iam_permission_grant_expiration
    CHECK (expires_at IS NULL OR expires_at > effective_at);

CREATE INDEX idx_iam_role_assignments_expiration
    ON iam_role_assignments (expires_at) WHERE status = 'ACTIVE' AND expires_at IS NOT NULL;

CREATE INDEX idx_iam_permission_grants_expiration
    ON iam_direct_permission_grants (expires_at) WHERE status = 'ACTIVE' AND expires_at IS NOT NULL;
