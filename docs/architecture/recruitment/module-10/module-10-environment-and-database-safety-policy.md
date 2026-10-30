# HirrApp Module 10 — Environment & Database Safety Policy

**Document Reference:** `docs/architecture/recruitment/module-10/module-10-environment-and-database-safety-policy.md`  
**Module ID:** Module 10  
**Module Name:** Recruitment Reliability, Integration & Implementation Governance  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Database Architect & Site Reliability Engineering (SRE) Lead  

---

## 1. Non-Negotiable Environmental Safety Commandments

The HirrApp recruitment platform operates on a live PostgreSQL database instance running on standard local and cloud development environments. 

All coding agents, engineers, and automated CI/CD runners must adhere to these **Ten Environmental Commandments**:

```
+-----------------------------------------------------------------------------------+
| THE TEN ENVIRONMENTAL SAFETY COMMANDMENTS                                         |
|                                                                                   |
| 1. PRESERVE POSTGRESQL PORT 5432: Port 5432 must remain untouched and connected. |
| 2. ZERO DATABASE DROPS: DROP DATABASE, DROP SCHEMA, and TRUNCATE are FORBIDDEN.   |
| 3. NO DESTRUCTIVE DDL: Renaming or dropping active columns is prohibited.         |
| 4. NO BLIND MIGRATIONS: Migrations must be reviewed and forward-compatible.      |
| 5. PRESERVE WORKING TREE: Never overwrite unrelated user code or uncommitted work|
| 6. ZERO GIT FORCE-PUSH: git push --force and git rebase are strictly forbidden.   |
| 7. ZERO SECRET COMMITS: Passwords, API keys, and JWT secrets must never be logged.|
| 8. ISOLATED TEST DATA: Tests must use synthetic test fixtures with clean teardown. |
| 9. STRICT STOP CONDITIONS: If an operation risks data loss, STOP and report.      |
| 10. REVERSIBLE CHANGES: Every schema modification must have a tested rollback.    |
+-----------------------------------------------------------------------------------+
```

---

## 2. PostgreSQL DDL Migration Protocol (Expand & Contract)

To ensure zero downtime and prevent database corruption during the execution of Modules 11–45:

### 2.1 Pre-Migration Verification Checklist
Before applying any Flyway migration (e.g. `V91_1__recruitment_foundation.sql`):
1. **Schema Inspection:** Inspect the live database schema using non-destructive queries (`\d`, `information_schema.tables`). Confirm table does not already exist.
2. **Column Nullability:** New columns added to existing tables (`job_applications`, `interviews`) MUST be declared as `NULLABLE` or define an explicit safe default (`DEFAULT 'PENDING'`).
3. **Locking Risk Assessment:** Adding foreign keys or non-concurrent indexes on large tables can acquire exclusive table locks (`ACCESS EXCLUSIVE`). Indexes must be created with `CONCURRENTLY` where supported.
4. **Target Environment Validation:** Confirm target database is development/test (`careertrack`), not a shared staging/production database without change control approval.

### 2.2 Reversible DDL Templates
```sql
-- EXPAND: Add new columns safely without breaking active instances
ALTER TABLE job_applications 
    ADD COLUMN IF NOT EXISTS current_stage_id BIGINT,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1;

-- NON-BLOCKING INDEX CREATION
CREATE INDEX CONCURRENTLY IF NOT EXISTS idx_job_app_company_stage 
    ON job_applications (company_id, current_stage_id);
```

---

## 3. Explicit Hard STOP Conditions

A coding agent or developer must **HALT EXECUTION IMMEDIATELY** and document a formal blocker if any of the following conditions occur:

1. **Stop Condition 1 (Unresolved Ambiguity):** A task requires an architectural or business decision that is currently `PENDING_APPROVAL` (e.g. implementing data retention erasure without legal approval).
2. **Stop Condition 2 (Destructive Database Requirement):** A requirement appears to demand dropping a production table or executing `TRUNCATE`.
3. **Stop Condition 3 (Port 5432 Unavailability):** PostgreSQL connection on port 5432 fails or returns connection refused.
4. **Stop Condition 4 (Uncommitted Working Tree Conflict):** The workspace contains uncommitted changes that would be overwritten by an automated script.
5. **Stop Condition 5 (Production Secret Exposure):** Real production credentials or API keys are detected in application logs, test fixtures, or configuration files.

---

**Next Artifact:** `module-10-observability-and-incident-readiness-plan.md`

