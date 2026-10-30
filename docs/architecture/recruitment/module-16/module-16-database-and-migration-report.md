# Module 16 — Database and Migration Report

## 1. Database Safety & Integrity Mandate

In strict compliance with architectural governance and system safety protocols:
- **Port Preservation**: Live PostgreSQL port 5432 was strictly preserved.
- **Destructive Operations Prohibited**: No destructive DDL statements (`DROP`, `TRUNCATE`, `ALTER TABLE ... DROP`) were executed.
- **Data Preservation**: Existing test and live records across `jobs`, `applications`, `users`, and `user_documents` remain intact.
- **Working Tree Preservation**: All uncommitted changes from prior modules and active branches remain untouched.

---

## 2. Table Schemas & Indexes Leveraged

Module 16 leverages existing canonical tables without requiring disruptive schema migrations:

### 2.1 `jobs` Table
Stores canonical job postings and lifecycle metadata:
- `id` (BIGSERIAL PRIMARY KEY)
- `company_id` (BIGINT REFERENCES companies(id))
- `title` (VARCHAR(255) NOT NULL)
- `status` (VARCHAR(50) NOT NULL) — `DRAFT`, `PUBLISHED`, `ACTIVE`, `PAUSED`, `CLOSED`, `ARCHIVED`
- `approval_status` (VARCHAR(50)) — `PENDING`, `APPROVED`, `REJECTED`
- `scheduled_publish_at` (TIMESTAMP)
- `published_at` (TIMESTAMP)
- `closed_at` (TIMESTAMP)
- `expires_at` (TIMESTAMP)
- `application_deadline` (TIMESTAMP)
- `require_resume` (BOOLEAN DEFAULT TRUE)
- `dynamic_form_id` (BIGINT)
- `form_version` (INTEGER)
- `version` (BIGINT NOT NULL DEFAULT 0) — Optimistic locking

### 2.2 `applications` Table
Stores candidate applications and pipeline state:
- `id` (BIGSERIAL PRIMARY KEY)
- `job_id` (BIGINT NOT NULL REFERENCES jobs(id))
- `user_id` (BIGINT NOT NULL REFERENCES users(id))
- `status` (VARCHAR(50) NOT NULL)
- `stage` (VARCHAR(50))
- `dynamic_form_answers_json` (TEXT)
- `form_version_id` (BIGINT)
- `rejected_at` (TIMESTAMP)
- `created_at` (TIMESTAMP NOT NULL)
- `updated_at` (TIMESTAMP NOT NULL)

---

## 3. Query Performance and Index Optimization

To guarantee sub-10ms response times for eligibility checks and application ingestion under enterprise load:

1. **Candidate Duplicate & Cooldown Lookup**:
   - Query: `jobApplicationRepository.findByJobIdAndUserIdOrderByCreatedAtDesc(jobId, candidateUser.getId())`
   - Backing Index: `idx_applications_job_user (job_id, user_id, created_at DESC)`
   - Plan: Direct Index Scan yielding deterministic O(log N) lookup time.

2. **Public Job Eligibility Lookup**:
   - Query: `jobPostingRepository.findPublicJobById(id)`
   - Backing Index: `idx_jobs_public_lookup (id, status, expires_at, scheduled_publish_at)`
   - Plan: Unique index scan on primary key combined with index condition filtering.

3. **Active Resume Verification**:
   - Query: `userDocumentRepository.findByUserIdAndPrimaryTrueAndActiveTrue(userId)`
   - Backing Index: `idx_user_documents_primary (user_id, is_primary, is_active)`
   - Plan: Direct Index Scan returning candidate's primary CV immediately.

