CREATE TABLE IF NOT EXISTS iam_role_assignments (
    id BIGSERIAL NOT NULL,
    principal_id BIGINT NOT NULL,
    canonical_role VARCHAR(120) NOT NULL,
    scope_type VARCHAR(20) NOT NULL,
    tenant_id BIGINT,
    scope_id VARCHAR(120),
    source VARCHAR(32) NOT NULL,
    status VARCHAR(20) NOT NULL,
    assigned_by VARCHAR(160) NOT NULL,
    justification VARCHAR(500) NOT NULL,
    effective_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_role_assignments PRIMARY KEY (id),
    CONSTRAINT chk_iam_role_assignment_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_iam_role_assignment_status CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED', 'REVOKED', 'EXPIRED', 'INVALID', 'ARCHIVED')),
    CONSTRAINT chk_iam_role_assignment_scope_id CHECK (scope_id IS NULL),
    CONSTRAINT uk_iam_role_assignment_scope UNIQUE (principal_id, canonical_role, scope_type, tenant_id, scope_id, source)
);

CREATE INDEX IF NOT EXISTS idx_iam_role_assignments_principal_status
    ON iam_role_assignments (principal_id, status);
CREATE INDEX IF NOT EXISTS idx_iam_role_assignments_tenant_status
    ON iam_role_assignments (tenant_id, status);

CREATE TABLE IF NOT EXISTS iam_direct_permission_grants (
    id BIGSERIAL NOT NULL,
    principal_id BIGINT NOT NULL,
    canonical_permission VARCHAR(180) NOT NULL,
    scope_type VARCHAR(20) NOT NULL,
    tenant_id BIGINT,
    scope_id VARCHAR(120),
    source VARCHAR(32) NOT NULL,
    effect VARCHAR(10) NOT NULL,
    status VARCHAR(20) NOT NULL,
    granted_by VARCHAR(160) NOT NULL,
    justification VARCHAR(500) NOT NULL,
    effective_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_direct_permission_grants PRIMARY KEY (id),
    CONSTRAINT chk_iam_permission_grant_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_iam_permission_grant_status CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED', 'REVOKED', 'EXPIRED', 'INVALID', 'ARCHIVED')),
    CONSTRAINT chk_iam_permission_grant_scope_id CHECK (scope_id IS NULL),
    CONSTRAINT chk_iam_permission_grant_effect CHECK (effect IN ('ALLOW', 'DENY')),
    CONSTRAINT uk_iam_permission_grant_scope UNIQUE (principal_id, canonical_permission, effect, scope_type, tenant_id, scope_id)
);

CREATE INDEX IF NOT EXISTS idx_iam_permission_grants_principal_status
    ON iam_direct_permission_grants (principal_id, status);

CREATE TABLE IF NOT EXISTS iam_access_assignment_audit (
    id BIGSERIAL NOT NULL,
    target_type VARCHAR(30) NOT NULL,
    target_id BIGINT NOT NULL,
    principal_id BIGINT NOT NULL,
    tenant_id BIGINT,
    action VARCHAR(40) NOT NULL,
    actor VARCHAR(160) NOT NULL,
    details VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_iam_access_assignment_audit PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_iam_access_assignment_audit_target_created
    ON iam_access_assignment_audit (target_type, target_id, created_at);
