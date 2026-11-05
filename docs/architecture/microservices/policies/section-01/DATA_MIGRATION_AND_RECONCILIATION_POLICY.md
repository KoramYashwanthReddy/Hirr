# Data Migration & Continuous Reconciliation Policy
## Standards for Database-per-Service Separation, Expand-and-Contract Schema Evolution, and Data Parity Verification

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** DATA-MIGRATION-RECONCILIATION-04  
**Module:** 04 of 50 — Migration Control Plane & Rollback Strategy  
**Phase:** Phase A — Architecture, Planning & Migration Safety  
**Status:** Architecture Approved  

---

## 1. Single-Writer Authority & Dual-Write Prohibition

> **The Single-Writer Invariant:**
> At any point in the migration lifecycle, exactly ONE service owns the authoritative write lock on a given business aggregate. The monolith and an extracted microservice must NEVER execute uncoordinated, independent writes to the same data.

### 1.1 The Dual-Write Trap
Attempting to write to both the monolith database and a microservice database within the same application workflow inevitably leads to distributed data corruption whenever a partial network failure or database timeout occurs. HirrApp strictly bans application-level dual-writes.

---

## 2. The Expand-and-Contract Database Evolution Pattern

All database schema extractions follow the five-step Expand-and-Contract lifecycle:

```mermaid
stateDiagram-v2
    [*] --> Phase1_Expand: Step 1. Additive Schema Migration
    Phase1_Expand --> Phase2_Coexist: Step 2. Dual-Reading / Backfill
    Phase2_Coexist --> Phase3_Reconcile: Step 3. Verification & Parity Assertions
    Phase3_Reconcile --> Phase4_Cutover: Step 4. Write Lock Transfer to Microservice
    Phase4_Cutover --> Phase5_Contract: Step 5. Drop Deprecated Columns / Tables
    Phase5_Contract --> [*]
```

1. **Step 1 (Expand):** Deploy additive, backward-compatible Flyway migrations to the microservice's isolated database (port 5433).
2. **Step 2 (Coexist & Backfill):** Execute offline read-only ETL/backfill streaming historical records from the source to the target database.
3. **Step 3 (Continuous Reconciliation):** Run automated parity checkers comparing source and target records until 100% data parity is achieved.
4. **Step 4 (Cutover & Write Transfer):** Promote the microservice database to the sole authoritative writer. The monolith switches to reading from the microservice via internal REST APIs or Kafka event projections.
5. **Step 5 (Contract):** After 30 days of verified stable operation (`STABILIZED` state), drop the deprecated tables in the legacy monolith schema.

---

## 3. The 6-Dimensional Data Reconciliation Engine

Before any cutover is approved, the continuous reconciliation worker executes the following six verification dimensions:

| Dimension | Verification Method | Pass Threshold | Failure Action |
|---|---|---|---|
| **1. Record Count Parity** | `SELECT COUNT(*)` comparison grouped by tenant/status | Parity = 100.00% ($\Delta = 0$) | Halt cutover; identify missing records |
| **2. Primary Key Coverage** | Left anti-join between Monolith ID set and Microservice ID set | Discrepancies = 0 | Backfill missing IDs |
| **3. Payload Hash Checksum** | MD5/SHA-256 hash comparison across normalized core attributes | Mismatch Ratio = 0.00% | Flag divergent rows for inspection |
| **4. Referential Integrity** | Verify all scalar foreign keys (`userId`, `companyId`, `jobId`) exist | Broken References = 0 | Re-sequence backfill stream |
| **5. Status Distribution Parity** | Aggregate status enum counts (e.g. `APPLIED`, `INTERVIEWING`) | Distribution $\Delta = 0$ | Audit in-flight transaction logs |
| **6. Event Outbox / Lag Parity** | Verify all committed outbox events are acknowledged in Kafka | Unsent Events = 0, Lag $< 100$ | Drain outbox relay before cutover |

---

## 4. Protected Database Safety Protocols (Port 5432)

Host PostgreSQL on port 5432 is strictly protected:
1. **Zero Write Access:** CI/CD runners, automated test suites, and migration scripts are barred from possessing `INSERT`, `UPDATE`, `DELETE`, or `DDL` credentials against port 5432.
2. **Isolated Staging Environment:** All schema migration tests, backfills, and reconciliation dry-runs execute strictly against isolated PostgreSQL containers on port 5433 (`hyrrapp_services`).
3. **Read-Only Logical Dumps:** For pre-production validation, data is exported using `pg_dump --data-only --exclude-table=user_passwords` into an isolated staging sandbox.

---

## 5. Dynamic Job Form Engine & Historical Candidate Answer Preservation

The Dynamic Job Form Engine requires specialized data migration governance:
1. **Schema Version Immutability:** When `job_forms` and `job_form_versions` are extracted to `hyrrapp_job` database:
   - Historical rows in `job_form_versions` must be imported as read-only.
   - Any database user account assigned to the application runtime possesses strictly `SELECT` privileges on historical version rows.
2. **Candidate Submission Immutability:** When `job_applications` is extracted to `hyrrapp_application` database:
   - The candidate's `form_answers_json` text column and `form_version_id` scalar foreign key are preserved exactly as submitted.
   - The application database never joins to `job_form_versions`; it treats `form_version_id` as an immutable snapshot key.
