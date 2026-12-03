CREATE TABLE iam_governance_enrollments (
 id BIGSERIAL PRIMARY KEY, principal_id BIGINT NOT NULL REFERENCES users(id), tenant_id BIGINT REFERENCES companies(id), authority_type VARCHAR(32) NOT NULL, scope_type VARCHAR(16) NOT NULL, policy_version VARCHAR(80) NOT NULL, approval_reference VARCHAR(160) NOT NULL, valid_from TIMESTAMPTZ NOT NULL, valid_until TIMESTAMPTZ, status VARCHAR(16) NOT NULL DEFAULT 'PENDING', revoked_at TIMESTAMPTZ, revoked_by BIGINT REFERENCES users(id), revocation_reason VARCHAR(500), version BIGINT NOT NULL DEFAULT 0,
 CONSTRAINT chk_iam_governance_enrollment_scope CHECK ((scope_type='PLATFORM' AND tenant_id IS NULL) OR (scope_type='COMPANY' AND tenant_id IS NOT NULL)),
 CONSTRAINT chk_iam_governance_enrollment_window CHECK (valid_until IS NULL OR valid_until > valid_from),
 CONSTRAINT chk_iam_governance_enrollment_type CHECK (authority_type IN ('PLATFORM_GOVERNANCE','IAM_GOVERNANCE','SECURITY_GOVERNANCE','COMPANY_GOVERNANCE')),
 CONSTRAINT chk_iam_governance_enrollment_status CHECK (status IN ('PENDING','ACTIVE','SUSPENDED','REVOKED','EXPIRED')),
 CONSTRAINT uk_iam_governance_enrollment_evidence UNIQUE (principal_id, authority_type, scope_type, tenant_id, approval_reference)
);
CREATE UNIQUE INDEX uk_iam_governance_enrollment_evidence_scope ON iam_governance_enrollments
 (principal_id, authority_type, scope_type, COALESCE(tenant_id, -1), approval_reference);
CREATE INDEX idx_iam_governance_enrollment_active ON iam_governance_enrollments (principal_id, authority_type, tenant_id, status, valid_until);
