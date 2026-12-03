-- Forward-only integrity remediation. Existing duplicates/orphans deliberately
-- fail migration; investigate them before deployment rather than deleting history.
CREATE UNIQUE INDEX uk_iam_role_assignment_live_scope
    ON iam_role_assignments (principal_id, canonical_role, scope_type, tenant_id, scope_id, source)
    NULLS NOT DISTINCT WHERE status IN ('PENDING', 'ACTIVE', 'SUSPENDED');

CREATE UNIQUE INDEX uk_iam_permission_grant_live_scope
    ON iam_direct_permission_grants (principal_id, canonical_permission, effect, scope_type, tenant_id, scope_id)
    NULLS NOT DISTINCT WHERE status IN ('PENDING', 'ACTIVE', 'SUSPENDED');

ALTER TABLE iam_role_assignments
    ADD CONSTRAINT fk_iam_role_assignments_principal FOREIGN KEY (principal_id) REFERENCES users(id),
    ADD CONSTRAINT fk_iam_role_assignments_tenant FOREIGN KEY (tenant_id) REFERENCES companies(id),
    ADD CONSTRAINT chk_iam_role_assignments_version CHECK (version >= 0),
    ADD CONSTRAINT chk_iam_role_assignments_source CHECK (source IN
        ('SYSTEM_MANAGED', 'ADMINISTRATIVE', 'MEMBERSHIP', 'INVITATION', 'APPROVED_PROVISIONING', 'LEGACY_COMPATIBILITY', 'MACHINE_CONFIGURATION'));

ALTER TABLE iam_direct_permission_grants
    ADD CONSTRAINT fk_iam_permission_grants_principal FOREIGN KEY (principal_id) REFERENCES users(id),
    ADD CONSTRAINT fk_iam_permission_grants_tenant FOREIGN KEY (tenant_id) REFERENCES companies(id),
    ADD CONSTRAINT chk_iam_permission_grants_version CHECK (version >= 0),
    ADD CONSTRAINT chk_iam_permission_grants_source CHECK (source IN
        ('SYSTEM_MANAGED', 'ADMINISTRATIVE', 'MEMBERSHIP', 'INVITATION', 'APPROVED_PROVISIONING', 'LEGACY_COMPATIBILITY', 'MACHINE_CONFIGURATION'));

CREATE INDEX idx_iam_permission_grants_tenant_status ON iam_direct_permission_grants (tenant_id, status);

CREATE FUNCTION reject_iam_assignment_audit_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'IAM assignment audit is append-only' USING ERRCODE = '42501';
END;
$$;

CREATE TRIGGER trg_iam_assignment_audit_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_access_assignment_audit
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_assignment_audit_mutation();
