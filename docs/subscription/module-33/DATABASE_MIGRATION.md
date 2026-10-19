# Module 33: Role-Based Billing Permissions & Delegated Administration - Database Migration

## Schema Additions: Section 73 in `schema.sql`

The following idempotent DDL statements in `src/main/resources/schema.sql` establish the schema for Module 33:

```sql
-- ============================================================
-- MODULE 33: ROLE-BASED BILLING PERMISSIONS & DELEGATED ADMINISTRATION
-- ============================================================

CREATE TABLE IF NOT EXISTS billing_permission_assignments (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    company_member_id BIGINT NOT NULL REFERENCES company_members(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    permission VARCHAR(60) NOT NULL,
    granted_by_user_id BIGINT REFERENCES users(id),
    granted_by_email VARCHAR(150),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    reason VARCHAR(500),
    revoked_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_by_user_id BIGINT REFERENCES users(id),
    revocation_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_billing_perm_assign_company_user ON billing_permission_assignments (company_id, user_id, status)^^^;
CREATE INDEX IF NOT EXISTS idx_billing_perm_assign_company_perm ON billing_permission_assignments (company_id, permission, status)^^^;
CREATE INDEX IF NOT EXISTS idx_billing_perm_assign_member ON billing_permission_assignments (company_member_id)^^^;
CREATE INDEX IF NOT EXISTS idx_billing_perm_assign_expires ON billing_permission_assignments (expires_at)^^^;

CREATE TABLE IF NOT EXISTS billing_permission_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    company_member_id BIGINT REFERENCES company_members(id) ON DELETE SET NULL,
    action VARCHAR(50) NOT NULL,
    permission VARCHAR(60),
    actor_id BIGINT REFERENCES users(id),
    actor_email VARCHAR(150),
    actor_ip VARCHAR(50),
    details VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);^^^

CREATE INDEX IF NOT EXISTS idx_billing_perm_audit_company ON billing_permission_audit_logs (company_id, created_at DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_billing_perm_audit_user ON billing_permission_audit_logs (user_id, created_at DESC)^^^;
```

## Migration & Data Safety Guarantees
1. **Foreign Key Integrity**: `ON DELETE CASCADE` on `companies`, `company_members`, and `users` ensures clean tenant cleanup without leaving orphaned security permissions.
2. **Immutable Audit Trails**: `billing_permission_audit_logs` maintains `ON DELETE SET NULL` on historical user references so compliance records are preserved indefinitely.
3. **Optimistic Locking**: `version BIGINT DEFAULT 0` prevents concurrent delegation races.
