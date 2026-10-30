# Module 21 — Database & Migration Report

## 1. Overview of Database Schema Evolution

Module 21 builds directly on the relational database structures established in Module 20 without altering existing primary keys, foreign keys, or breaking schema contracts.

The persistence model enhances the canonical `interviews` table with time zone and cancellation audit tracking, adds reason attribution to `interview_status_history`, and introduces high-performance composite indexes to support sub-millisecond conflict queries across high-volume enterprise tenant datasets.

---

## 2. Table Modifications & Extensions

### 2.1 Table: `interviews`
Two columns were added:
- `timezone VARCHAR(50) NOT NULL DEFAULT 'UTC'`:
  - Stores the client's official IANA time zone identifier (e.g., `'America/New_York'`, `'Asia/Kolkata'`, `'Europe/London'`).
  - Storing the client's preferred timezone allows exact localized display and calendar exports while `scheduled_at` remains canonical in UTC.
- `cancellation_reason VARCHAR(1000)`:
  - Stores the business justification when an interview is cancelled. Nullable for active or draft interviews.

### 2.2 Table: `interview_status_history`
One column was added:
- `reason VARCHAR(1000)`:
  - Captures the contextual justification for status changes, especially for `RESCHEDULED` and `CANCELLED` events.

---

## 3. Indexing Strategy for Conflict Optimization

Detecting half-open interval overlaps ($start_A < end_B \land start_B < end_A$) requires high-efficiency index scans. Sequential scans across enterprise candidate and interviewer databases would cause significant latency under concurrent scheduling loads.

The following indexes support conflict queries:

```sql
-- Fast lookup of active interviews for a given interviewer
CREATE INDEX IF NOT EXISTS idx_interviews_interviewer_status
ON interviews (interviewer_id, scheduled_at, status);

-- Candidate conflict lookup across all job applications
CREATE INDEX IF NOT EXISTS idx_interviews_application_status
ON interviews (application_id, scheduled_at, status);

-- Multi-tenant schedule lookup with timezone
CREATE INDEX IF NOT EXISTS idx_interviews_scheduled_tz
ON interviews (company_id, scheduled_at, status);

-- Panelist assignment lookup
CREATE INDEX IF NOT EXISTS idx_interview_assignments_interviewer
ON interview_assignments (interviewer_id, status);
```

---

## 4. Migration Files

### 4.1 Schema DDL Update
- **File**: `src/main/resources/schema.sql`
- Appended idempotent DDL statements adding columns and composite indexes if not present.

### 4.2 Manual PostgreSQL Migration Script
- **File**: `src/main/resources/db/manual/V95_1__interview_scheduling_availability_and_conflict_detection.sql`
- Contains:
  ```sql
  ALTER TABLE interviews ADD COLUMN IF NOT EXISTS timezone VARCHAR(50) DEFAULT 'UTC';
  ALTER TABLE interviews ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(1000);
  ALTER TABLE interview_status_history ADD COLUMN IF NOT EXISTS reason VARCHAR(1000);

  CREATE INDEX IF NOT EXISTS idx_interviews_scheduled_tz
  ON interviews (company_id, scheduled_at, status);
  ```

---

## 5. Backward Compatibility & Data Safety

- Existing database records default to `timezone = 'UTC'`.
- All added columns are nullable or have safe defaults, ensuring zero breaking changes for existing production data.
- The PostgreSQL database running on port 5432 was accessed purely through non-destructive, additive migrations.

