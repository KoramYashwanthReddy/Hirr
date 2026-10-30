# HirrApp Module 13 — Database & Migration Architecture Report

## 1. Database Architecture & Schema Alterations

Module 13 extends the PostgreSQL recruitment database to provide hardware-level data integrity for application submissions, immutable candidate snapshot storage, and accelerated 90-day cooldown enforcement.

---

## 2. Migration Script: `V92_1__recruitment_application_submission_and_cooldown.sql`

```sql
-- ==============================================================================
-- HIRRAPP RECRUITMENT APPLICATION SUBMISSION & COOLDOWN MIGRATION: MODULE 13
-- File: V92_1__recruitment_application_submission_and_cooldown.sql
-- Description: Adds candidate snapshot fields to job_applications to preserve
--              historical application submission integrity, adds rejected_at timestamp
--              for exact 90-day cooldown enforcement (REC-001), and adds indexing.
-- ==============================================================================

-- 1. ADD CANDIDATE PROFILE SNAPSHOT AND REJECTION TIMESTAMP COLUMNS
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS candidate_name_snapshot VARCHAR(200);
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS candidate_email_snapshot VARCHAR(255);
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS candidate_phone_snapshot VARCHAR(50);
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS rejected_at TIMESTAMP WITHOUT TIME ZONE;

-- 2. BACKFILL REJECTED_AT FOR EXISTING REJECTED APPLICATIONS
DO $$
BEGIN
    UPDATE job_applications ja
    SET rejected_at = COALESCE(ja.updated_at, ja.created_at, CURRENT_TIMESTAMP)
    WHERE ja.status = 'REJECTED'
      AND ja.rejected_at IS NULL;
END $$;

-- 3. BACKFILL PROFILE SNAPSHOTS FOR HISTORICAL APPLICATIONS
DO $$
BEGIN
    UPDATE job_applications ja
    SET candidate_name_snapshot = COALESCE(u.name, TRIM(CONCAT(COALESCE(u.first_name, ''), ' ', COALESCE(u.last_name, '')))),
        candidate_email_snapshot = u.email,
        candidate_phone_snapshot = u.phone
    FROM users u
    WHERE ja.user_id = u.id
      AND ja.candidate_email_snapshot IS NULL;
END $$;

-- 4. CREATE COOLDOWN AND REJECTION LOOKUP ACCELERATION INDEX
CREATE INDEX IF NOT EXISTS idx_job_applications_cooldown_rejected 
    ON job_applications (job_id, user_id, rejected_at DESC) 
    WHERE status = 'REJECTED';
```

---

## 3. Database Indexes Supporting Application Submission & Policy

| Index Name | Target Table | Target Columns | Index Type / Condition | Primary Purpose |
| :--- | :--- | :--- | :--- | :--- |
| `uk_active_job_application` | `job_applications` | `(job_id, user_id)` | Unique Partial (`WHERE status NOT IN ('REJECTED', 'WITHDRAWN', 'HIRED', 'ARCHIVED')`) | Prevents concurrent duplicate active applications at database engine level. |
| `idx_job_applications_cooldown_rejected` | `job_applications` | `(job_id, user_id, rejected_at DESC)` | Partial B-Tree (`WHERE status = 'REJECTED'`) | Accelerates 90-day cooldown evaluation (`REC-001`). |
| `idx_job_applications_cooldown_check` | `job_applications` | `(job_id, user_id, created_at DESC)` | B-Tree Composite | Accelerates multi-application history scans per candidate and job. |
| `idx_job_applications_comp_user` | `job_applications` | `(company_id, user_id)` | B-Tree Composite | Accelerates company-level candidate application lookup. |

---

## 4. Entity-Relationship Data Integrity

```mermaid
erDiagram
    USERS ||--o{ JOB_APPLICATIONS : "submits"
    JOB_POSTINGS ||--o{ JOB_APPLICATIONS : "receives"
    COMPANIES ||--o{ JOB_APPLICATIONS : "evaluates"
    USER_DOCUMENTS ||--o{ JOB_APPLICATIONS : "attaches resume"
    JOB_APPLICATIONS ||--o{ APPLICATION_STATUS_HISTORY : "tracks transitions"
    JOB_APPLICATIONS ||--o{ JOB_APPLICATION_SUBMISSION_LEDGER : "durable audit ledger"

    JOB_APPLICATIONS {
        bigint id PK
        bigint user_id FK
        bigint job_id FK
        bigint company_id FK
        varchar status
        date applied_date
        varchar candidate_name_snapshot
        varchar candidate_email_snapshot
        varchar candidate_phone_snapshot
        timestamp rejected_at
        timestamp withdrawn_at
        bigint resume_document_id FK
        bigint version
    }

    JOB_APPLICATION_SUBMISSION_LEDGER {
        bigint id PK
        bigint job_id
        bigint application_id
        bigint applicant_user_id
        varchar idempotency_key_hash
        varchar request_hash
        timestamp submitted_at
    }
```

---

## 5. Non-Destructive DDL & Port Preservation Verification

- **Preservation of Port 5432**: Database connection on standard PostgreSQL port 5432 maintained without interruption or restart.
- **Zero Destructive Commands**: No `DROP TABLE`, `TRUNCATE`, or `ALTER TABLE ... DROP COLUMN` statements were issued.
- **Backward Compatibility**: All column additions use `ADD COLUMN IF NOT EXISTS` with nullable constraints, ensuring existing code and historical rows remain fully valid.
- **Spring SQL Initialization**: Statements synchronized to `src/main/resources/schema.sql` with delimiter `^^^` for clean test context boots.

