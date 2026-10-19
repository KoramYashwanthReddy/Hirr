# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 03: RECOMMENDATION DATA PERSISTENCE, SCHEMA & REPOSITORIES
### DOCUMENT 02: DATABASE SCHEMA & MIGRATIONS SPECIFICATION

---

## 1. Migration Overview

In HirrApp, database migrations follow two complementary deployment mechanisms:
1. **Manual Versioned SQL Patches:** Located under `src/main/resources/db/manual/` following the pattern `V<N>_<Sub>__<description>.sql`.
2. **Master PostgreSQL DDL Schema:** Located at `src/main/resources/schema.sql` and evaluated at application startup with `spring.sql.init.mode: always` using `^^^` statement separators.
3. **Hibernate Validation:** Configured with `spring.jpa.hibernate.ddl-auto: validate`, requiring strict parity between Java JPA entities and table columns.

The new migration for Module 03 is:
`src/main/resources/db/manual/V45_1__recommendation_persistence_and_feedback.sql`

---

## 2. Table Definitions & DDL

### A. `job_postings`
Formalizes the DDL for the existing `com.hyrrapp.modules.superadmin.entity.JobPosting` entity (which was previously omitted from `schema.sql`):
```sql
CREATE TABLE IF NOT EXISTS job_postings (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    title VARCHAR(255) NOT NULL,
    subtitle VARCHAR(255),
    company VARCHAR(255) NOT NULL,
    company_domain VARCHAR(255),
    location VARCHAR(255),
    employment_type VARCHAR(100),
    department VARCHAR(100),
    experience_level VARCHAR(100),
    application_deadline VARCHAR(100),
    notification_email VARCHAR(255),
    require_resume BOOLEAN DEFAULT TRUE,
    auto_reply BOOLEAN DEFAULT TRUE,
    status VARCHAR(50) DEFAULT 'ACTIVE',
    applications_count INT DEFAULT 0,
    description VARCHAR(2000),
    salary_range VARCHAR(255),
    responsibilities VARCHAR(2000),
    posted_by VARCHAR(255),
    openings_count INT DEFAULT 2,
    contact_email VARCHAR(255),
    skills VARCHAR(1000),
    views_count INT DEFAULT 0,
    saved_count INT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
```

### B. `user_job_preferences` Column Alignment
Aligns missing fields present in `UserJobPreference.java`:
```sql
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS notice_period VARCHAR(50);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS expected_salary VARCHAR(50);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS start_date VARCHAR(50);
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS visibility VARCHAR(50) DEFAULT 'everyone';
```

### C. `user_saved_jobs`
Dedicated bookmarking table:
```sql
CREATE TABLE IF NOT EXISTS user_saved_jobs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_saved_jobs_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_saved_jobs_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_saved_jobs UNIQUE (user_id, job_id)
);
```

### D. `recommendation_feedback`
Stores active recommendation feedback per user:
```sql
CREATE TABLE IF NOT EXISTS recommendation_feedback (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    feedback_type VARCHAR(50) NOT NULL,
    reason VARCHAR(500),
    tracking_id VARCHAR(100),
    company_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_feedback_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_rec_feedback_user_cat_target UNIQUE (user_id, category, target_id)
);
```

### E. `recommendation_impressions`
Append-only log of recommendation delivery and render events:
```sql
CREATE TABLE IF NOT EXISTS recommendation_impressions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    tracking_id VARCHAR(100),
    source_placement VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_impressions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
```

---

## 3. Index Catalog and Query Justifications

| Index Name | Table | Columns | Query Pattern & Justification |
| :--- | :--- | :--- | :--- |
| `idx_job_postings_company_id` | `job_postings` | `company_id` | Fast lookup of postings by organization |
| `idx_job_postings_status` | `job_postings` | `status` | Active job filtering for recommendation scoring |
| `idx_job_postings_created_at` | `job_postings` | `created_at DESC` | Freshness and recency sorting |
| `idx_saved_jobs_user_created` | `user_saved_jobs` | `user_id, created_at DESC` | Paginated retrieval of user bookmarks |
| `idx_saved_jobs_job_id` | `user_saved_jobs` | `job_id` | Bookmark count resolution per job |
| `idx_rec_feedback_user_created` | `recommendation_feedback` | `user_id, created_at DESC` | User feedback history pagination |
| `idx_rec_feedback_target_cat` | `recommendation_feedback` | `category, target_id, feedback_type` | Aggregate positive/negative sentiment calculation |
| `idx_rec_feedback_user_type` | `recommendation_feedback` | `user_id, feedback_type` | Quick suppression lookup (e.g. all DISMISS/NOT_INTERESTED items) |
| `idx_rec_impressions_user_created` | `recommendation_impressions` | `user_id, created_at DESC` | User impression history queries |
| `idx_rec_impressions_user_cat_target` | `recommendation_impressions` | `user_id, category, target_id` | Suppression of recently shown recommendations |
| `idx_rec_impressions_tracking` | `recommendation_impressions` | `tracking_id` | Correlation tracing across analytics pipelines |

---

## 4. Rollback Plan

In the event of an operational need to roll back migration `V45_1`:
```sql
DROP TABLE IF EXISTS recommendation_impressions CASCADE;
DROP TABLE IF EXISTS recommendation_feedback CASCADE;
DROP TABLE IF EXISTS user_saved_jobs CASCADE;
-- Note: job_postings and user_job_preferences column additions should be preserved
-- if existing operational modules depend on them.
```
All DDL is non-destructive and creates new tables with `IF NOT EXISTS`.
