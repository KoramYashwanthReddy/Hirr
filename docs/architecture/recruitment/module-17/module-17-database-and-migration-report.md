# Module 17 — Database and Migration Report

## 1. Database Safety & Integrity Mandate

In accordance with enterprise recruitment safety standards:
- **Port Preservation**: Live PostgreSQL port 5432 was strictly preserved.
- **Destructive Operations Prohibited**: No destructive DDL statements (`DROP`, `TRUNCATE`, `ALTER TABLE ... DROP`) were executed.
- **Data Preservation**: Existing test and live records across all tables remain intact.
- **Working Tree Preservation**: All uncommitted files from other modules in the working tree were strictly preserved.

---

## 2. Leveraged Table Schemas & Indexes

Module 17 leverages existing relational tables already provisioned in PostgreSQL `schema.sql`:

### 2.1 `job_screening_criteria` Table
- `id` (BIGSERIAL PRIMARY KEY)
- `job_id` (BIGINT REFERENCES job_postings(id) ON DELETE CASCADE)
- `company_id` (BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE)
- `version` (INT NOT NULL DEFAULT 1)
- `title` (VARCHAR(200) NOT NULL)
- `description` (VARCHAR(2000))
- `minimum_passing_score` (NUMERIC(5, 2) DEFAULT 70.0)
- `is_weighted` (BOOLEAN DEFAULT TRUE)
- `is_active` (BOOLEAN DEFAULT TRUE)
- `created_at`, `updated_at` (TIMESTAMP NOT NULL)
- **Constraint**: `uk_job_screening_criteria_job_version (job_id, version)`
- **Indexes**: `idx_jsc_job_id`, `idx_jsc_company_id`, `idx_jsc_job_active`

### 2.2 `job_screening_criterion_items` Table
- `id` (BIGSERIAL PRIMARY KEY)
- `criteria_id` (BIGINT NOT NULL REFERENCES job_screening_criteria(id) ON DELETE CASCADE)
- `name` (VARCHAR(200) NOT NULL)
- `category` (VARCHAR(50) NOT NULL)
- `description` (VARCHAR(1000))
- `evaluation_instructions` (VARCHAR(2000))
- `is_required` (BOOLEAN DEFAULT FALSE)
- `weight` (INT DEFAULT 20)
- `min_score` (INT DEFAULT 1)
- `max_score` (INT DEFAULT 5)
- `rule_type` (VARCHAR(50) DEFAULT 'RATING_SCALE')
- `display_order` (INT DEFAULT 0)
- **Index**: `idx_jsci_criteria_id`

### 2.3 `application_screening_assessments` Table
- `id` (BIGSERIAL PRIMARY KEY)
- `application_id` (BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE)
- `job_id` (BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE CASCADE)
- `company_id` (BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE)
- `reviewer_id` (BIGINT NOT NULL REFERENCES users(id))
- `reviewer_name` (VARCHAR(150))
- `reviewer_email` (VARCHAR(150))
- `criteria_version` (INT DEFAULT 1)
- `status` (VARCHAR(50) DEFAULT 'NOT_STARTED')
- `total_score` (NUMERIC(5, 2))
- `passed_criteria_count` (INT DEFAULT 0)
- `failed_criteria_count` (INT DEFAULT 0)
- `is_qualified` (BOOLEAN DEFAULT FALSE)
- `recommendation` (VARCHAR(50))
- `summary_notes` (TEXT)
- `is_second_review_requested` (BOOLEAN DEFAULT FALSE)
- `second_reviewer_id` (BIGINT REFERENCES users(id))
- `submitted_at`, `created_at`, `updated_at` (TIMESTAMP)
- **Indexes**: `idx_asa_app_id`, `idx_asa_job_id`, `idx_asa_company_id`, `idx_asa_reviewer_id`, `idx_asa_status`

### 2.4 `application_screening_item_assessments` Table
- `id` (BIGSERIAL PRIMARY KEY)
- `assessment_id` (BIGINT NOT NULL REFERENCES application_screening_assessments(id) ON DELETE CASCADE)
- `criterion_item_id` (BIGINT REFERENCES job_screening_criterion_items(id) ON DELETE SET NULL)
- `criterion_name` (VARCHAR(200) NOT NULL)
- `category` (VARCHAR(50))
- `score` (INT)
- `passed` (BOOLEAN DEFAULT TRUE)
- `notes` (VARCHAR(2000))
- **Index**: `idx_asia_assessment_id`

