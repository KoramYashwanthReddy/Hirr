# Module 33 — Database Schema and Migration Safety

## 1. Migration Overview
Database changes for Module 33 were implemented via migration script `src/main/resources/db/manual/V106_1__recruitment_audit_privacy_retention_and_governance.sql` and registered in `src/main/resources/schema.sql` Section 96.

---

## 2. Table Structures and Composite Indexes

1. **`recruitment_audit_logs`:**
   - Primary Key: `id BIGSERIAL`
   - Unique Constraint: `event_ref VARCHAR(64)`
   - Composite Index: `idx_rec_audit_tenant_time` ON `(tenant_id, timestamp)`
   - Composite Index: `idx_rec_audit_resource` ON `(resource_type, resource_id)`
   - Index: `idx_rec_audit_event_type` ON `(event_type, timestamp)`
   - Index: `idx_rec_audit_correlation` ON `(correlation_id)`
2. **`recruitment_privacy_requests`:**
   - Primary Key: `id BIGSERIAL`
   - Unique Constraint: `request_ref VARCHAR(64)`
   - Composite Index: `idx_rec_privacy_candidate` ON `(candidate_id, status)`
   - Composite Index: `idx_rec_privacy_status_time` ON `(status, created_at)`
3. **`recruitment_retention_policies`:**
   - Primary Key: `id BIGSERIAL`
   - Unique Constraint: `data_category VARCHAR(64)`
4. **`recruitment_legal_holds`:**
   - Primary Key: `id BIGSERIAL`
   - Unique Constraint: `hold_ref VARCHAR(64)`
   - Composite Index: `idx_rec_legal_hold_scope_target` ON `(scope_type, target_id, status)`

---

## 3. Backward Compatibility and Migration Safety Invariants

- **Zero Breaking DDL:** No existing columns or tables were dropped or modified.
- **Idempotent Migration:** All DDL statements employ `CREATE TABLE IF NOT EXISTS` and `CREATE INDEX IF NOT EXISTS`.
- **Seed Data Safety:** Default retention policies use `ON CONFLICT (data_category) DO NOTHING` to prevent duplicate key errors on repeated runs.
- **Strict Port & Database Boundary:** Retains PostgreSQL on port 5432 without any destructive schema resets.

