# HirrApp Recruitment Architecture — Module 11
## Database Integrity, Relational Constraints & Schema Hardening

### 1. Overview of Database Hardening
Module 11 executes targeted, non-destructive schema hardening to enforce relational integrity, eliminate cross-tenant leakage vulnerabilities, prevent conflicting states, and ensure high query throughput.

All changes are authored as forward-compatible migration `V91_1__recruitment_domain_foundation_and_integrity.sql` and mirrored in `src/main/resources/schema.sql`.

---

### 2. Remediated Database Vulnerabilities

| Risk ID | Target Table | Defect Description | Remediation Implemented |
|---|---|---|---|
| **AUD-RISK-001** | `job_offers` | Complete absence of offer tracking table in database | Created `job_offers`, `offer_terms`, and `offer_negotiations` tables with comprehensive FKs and non-negative constraints |
| **AUD-RISK-005** | `interviews` | Missing explicit `company_id` column; queries required expensive cross-table joins and lacked index-backed tenant scoping | Added `company_id BIGINT`, backfilled existing records, added FK `fk_interviews_company`, and created compound tenant indexes |
| **AUD-RISK-004** | `job_applications` | Missing partial unique constraint allowing candidates to submit multiple concurrent active applications for the same job | Added partial unique index `uk_active_job_application` excluding terminal statuses (`REJECTED`, `WITHDRAWN`, `HIRED`, `ARCHIVED`) |
| **AUD-RISK-006** | `interviews`, `hiring_decisions` | Missing optimistic concurrency version columns | Added `version BIGINT NOT NULL DEFAULT 1` to both tables and mapped `@Version` in JPA entities |

---

### 3. Detailed DDL Specifications

#### 3.1 Interview Tenant Hardening
```sql
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS company_id BIGINT;
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1;

-- Backfill existing rows from application
UPDATE interviews i
SET company_id = ja.company_id
FROM job_applications ja
WHERE i.application_id = ja.id
  AND i.company_id IS NULL
  AND ja.company_id IS NOT NULL;

-- Foreign key constraint
ALTER TABLE interviews
    ADD CONSTRAINT fk_interviews_company
    FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE;

-- Compound acceleration indexes
CREATE INDEX IF NOT EXISTS idx_interviews_company_id ON interviews(company_id);
CREATE INDEX IF NOT EXISTS idx_interviews_comp_status ON interviews(company_id, status);
CREATE INDEX IF NOT EXISTS idx_interviews_comp_scheduled ON interviews(company_id, scheduled_at);
CREATE INDEX IF NOT EXISTS idx_interviews_comp_app_id ON interviews(company_id, application_id);
```

#### 3.2 Job Offers Domain Tables
```sql
CREATE TABLE IF NOT EXISTS job_offers (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    base_salary NUMERIC(15, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    variable_compensation NUMERIC(15, 2) DEFAULT 0.00,
    equity_grant_details VARCHAR(1000),
    sign_on_bonus NUMERIC(15, 2) DEFAULT 0.00,
    benefits_summary TEXT,
    special_conditions TEXT,
    offer_letter_document_id BIGINT,
    extended_at TIMESTAMP WITHOUT TIME ZONE,
    expiration_date TIMESTAMP WITHOUT TIME ZONE,
    decision_date TIMESTAMP WITHOUT TIME ZONE,
    created_by_user_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_offers_application FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_creator FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT chk_job_offers_base_salary_non_negative CHECK (base_salary >= 0),
    CONSTRAINT chk_job_offers_var_comp_non_negative CHECK (variable_compensation IS NULL OR variable_compensation >= 0),
    CONSTRAINT chk_job_offers_sign_on_non_negative CHECK (sign_on_bonus IS NULL OR sign_on_bonus >= 0)
);
```

#### 3.3 Active Application Uniqueness & 90-Day Cooldown Acceleration
```sql
-- Ensure only one non-terminal application per candidate per job
CREATE UNIQUE INDEX IF NOT EXISTS uk_active_job_application 
    ON job_applications (job_id, user_id) 
    WHERE status NOT IN ('REJECTED', 'WITHDRAWN', 'HIRED', 'ARCHIVED') 
      AND job_id IS NOT NULL 
      AND user_id IS NOT NULL;

-- Accelerate 90-day cooldown evaluation (REC-001)
CREATE INDEX IF NOT EXISTS idx_job_applications_cooldown_check 
    ON job_applications (job_id, user_id, created_at DESC);

-- Compound tenant candidate lookup
CREATE INDEX IF NOT EXISTS idx_job_applications_comp_user 
    ON job_applications (company_id, user_id);
```
