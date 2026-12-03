-- Module 43: durable scheduler lookup paths and interval integrity.
-- PostgreSQL remains authoritative; schedulers only materialize lifecycle state.

ALTER TABLE iam_role_assignments
    DROP CONSTRAINT IF EXISTS chk_iam_role_assignment_validity;
ALTER TABLE iam_role_assignments
    ADD CONSTRAINT chk_iam_role_assignment_validity
        CHECK (expires_at IS NULL OR expires_at > effective_at);

ALTER TABLE iam_direct_permission_grants
    DROP CONSTRAINT IF EXISTS chk_iam_permission_grant_validity;
ALTER TABLE iam_direct_permission_grants
    ADD CONSTRAINT chk_iam_permission_grant_validity
        CHECK (expires_at IS NULL OR expires_at > effective_at);

CREATE INDEX IF NOT EXISTS idx_iam_role_assignments_lifecycle
    ON iam_role_assignments (status, effective_at, expires_at);
CREATE INDEX IF NOT EXISTS idx_iam_permission_grants_lifecycle
    ON iam_direct_permission_grants (status, effective_at, expires_at);
