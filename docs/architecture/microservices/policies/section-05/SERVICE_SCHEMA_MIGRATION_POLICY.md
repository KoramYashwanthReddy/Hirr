# Service Schema Migration Policy

## Flyway Migration Governance, Naming Conventions, Immutability & Safe DDL Rules

**Platform:** HirrApp Enterprise Talent Platform  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  
**Module:** 17 of 50 — Per-Service Database & Migration Strategy  

---

### 1. Migration File Standards

1. **Naming Convention:** All migration files must strictly match `V{major}_{minor}__{description}.sql` (e.g. `V74_1__cumulative_job_application_submission_ledger.sql`).
2. **Version Monotonicity:** Major and minor version numbers must increase monotonically with zero duplicate version identifiers.
3. **Immutability:** Once merged into the main branch or applied to any shared environment, a migration file is immutable. Any corrective action must be applied via a forward-fixing migration.

### 2. Zero-Destructive DDL Policy

1. **Prohibited Operations:** Direct execution of `DROP TABLE`, `DROP COLUMN`, or `TRUNCATE` is strictly prohibited in forward migration scripts.
2. **Expand-and-Contract Evolution:**
   - **Phase 1 (Expand):** Add new columns/tables as nullable or with defaults. Deploy application code reading both, writing both.
   - **Phase 2 (Migrate):** Backfill historical records.
   - **Phase 3 (Contract):** Stop writing to old columns/tables. Mark deprecated in schema.
   - **Phase 4 (Cleanup):** Drop deprecated columns only after 2 release cycles and verified zero-traffic.
