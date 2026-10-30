# HirrApp Recruitment Architecture — Module 11
## Database Migration & Data Safety Report

### 1. Migration Overview
- **Migration Script**: `src/main/resources/db/manual/V91_1__recruitment_domain_foundation_and_integrity.sql`
- **Schema Alignment**: `src/main/resources/schema.sql` (appended using `^^^` delimiter)
- **Preceding Migration**: `V90_1__job_database_integrity_and_tenant_security.sql`
- **Strategy**: Expand & Contract (non-destructive, zero-downtime, idempotent DDL)

---

### 2. Safety Invariant Verification
1. **Port 5432 & Service Preservation**:
   - PostgreSQL port 5432 was continuously preserved throughout all migration authoring and verification steps.
   - Zero `DROP TABLE`, `TRUNCATE`, or destructive operations were used.
2. **Idempotence & Guard Blocks**:
   - All `ALTER TABLE` operations use `ADD COLUMN IF NOT EXISTS`.
   - All constraints use `DO $$ BEGIN IF NOT EXISTS (...) THEN ALTER TABLE ... END IF; END $$;` blocks to ensure safe re-execution.
   - All table creations use `CREATE TABLE IF NOT EXISTS`.
   - All index creations use `CREATE INDEX IF NOT EXISTS`.
3. **Data Backfill Safety**:
   - The backfill of `company_id` onto `interviews` safely joins against `job_applications` without locks or data loss:
     ```sql
     UPDATE interviews i
     SET company_id = ja.company_id
     FROM job_applications ja
     WHERE i.application_id = ja.id
       AND i.company_id IS NULL
       AND ja.company_id IS NOT NULL;
     ```

---

### 3. Concurrency & Performance Impact Analysis
- **Table Locks**:
  - `ADD COLUMN IF NOT EXISTS ... DEFAULT ...` in PostgreSQL 11+ is metadata-only and executes instantaneously without rewriting table pages.
  - Partial unique index `uk_active_job_application` is scoped strictly to non-terminal applications, minimizing index bloat and maintenance overhead.
- **Rollback Safety**:
  - Because all additions are strictly additive, rolling back application code does not cause runtime failure in previous versions; older code simply ignores the new columns and tables.
