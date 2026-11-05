# Hirr Unified Search Platform (HUSP) — Module 01: Database & Domain Model Audit

## 1. Audit Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 01: Search Platform Repository Audit and Architecture Discovery
* **Status**: Complete & Verified
* **Target Path**: `docs/husp/module-01/MODULE_01_DATABASE_AND_DOMAIN_AUDIT.md`

---

## 2. Database Infrastructure & Schema Governance

The HirrApp relational persistence architecture is governed by the following verified components:

* **RDBMS Engine**: PostgreSQL 16 (runs on port 5432 in standard compose; port 5433 in microservices compose).
* **Master Schema**: `src/main/resources/schema.sql` (513,179 bytes, 9,617 lines) containing complete DDL for 410 entities.
* **Initialization Mechanism**: Spring Boot SQL initialization (`spring.sql.init.mode=always`, `spring.sql.init.separator=^^^`, `spring.jpa.hibernate.ddl-auto=validate`).
* **Versioned Migration Scripts**: `src/main/resources/db/manual/` containing versioned migrations from `V100_1...` to `V134_1...`.
* **Connection Pooling**: HikariCP configured with 20 maximum connections, 5 minimum idle, 30s connection timeout.
* **Audit Triggers**: PostgreSQL updated-at triggers and audit columns (`created_at`, `updated_at`, `version`).

---

## 3. Canonical Domain Entities Inventory for Search

The technical audit identified four primary business domains and eight secondary recruitment domains that serve as the authoritative sources of truth for HUSP:

```
+----------------------------------------------------------------------------------------------------+
|                                    AUTHORITATIVE DOMAINS (OLTP)                                     |
+----------------------------------------------------------------------------------------------------+
|  1. JOBS & REQUISITIONS        2. TALENT & PROFILES        3. COMPANIES & ORGS     4. RECRUITMENT  |
|  - JobPosting                  - UserProfile               - Company               - JobApplication|
|  - JobRequisition              - User                      - CompanyProfile        - Interview     |
|  - JobRequirement              - UserSkill / Skill         - CompanyVerification   - Scorecard     |
|  - JobSkill                    - Experience / Education    - CompanyLocation       - JobOffer      |
+----------------------------------------------------------------------------------------------------+
                                                  |
                                (Outbox / Kafka Domain Events)
                                                  v
+----------------------------------------------------------------------------------------------------+
|                               NON-AUTHORITATIVE SEARCH PROJECTIONS                                  |
|  - JobSearchProjection       (Tokenized title, skills, company, salary, location, facets)          |
|  - CompanySearchProjection   (Verified brand, industry, size, active job counts)                    |
|  - CandidateSearchProjection (Public headline, skills, years of exp - PII strictly excluded)        |
+----------------------------------------------------------------------------------------------------+
```

---

## 4. Deep Domain Entity Audit

### 4.1 Jobs Domain (Authoritative: Jobs Service / `modules.jobs`)

| Entity Class | `com.hyrrapp.modules.jobs.entity.JobPosting` |
|---|---|
| **Database Table** | `job_postings` |
| **Primary Key** | `id` (BIGINT, auto-generated) |
| **Tenant Ownership** | `company_id` (BIGINT, Foreign Key to `companies.id`), `created_by` (BIGINT to `users.id`) |
| **Lifecycle Status** | `status` enum: `DRAFT`, `PENDING_APPROVAL`, `ACTIVE`, `PAUSED`, `CLOSED`, `ARCHIVED` |
| **Audit Timestamps** | `created_at`, `updated_at`, `posted_at`, `expires_at` |
| **Deletion Behavior** | Soft deletion via `status = 'CLOSED'` / `status = 'ARCHIVED'`. Rows are retained for reporting. |
| **Searchable Fields** | `title`, `description`, `department`, `location`, `work_mode` (`REMOTE`, `HYBRID`, `ON_SITE`), `employment_type` (`FULL_TIME`, `PART_TIME`, `CONTRACT`), `experience_level` (`ENTRY`, `MID`, `SENIOR`, `LEAD`, `EXECUTIVE`), `salary_min`, `salary_max`, `currency`, `skills` (joined collection). |
| **Visibility Invariant** | Public search **must only index or return jobs where `status = 'ACTIVE'`** and current timestamp `< expires_at`. |
| **Existing Indexes** | `idx_job_postings_status`, `idx_job_postings_company`, `idx_job_postings_created_at`, `idx_job_postings_location`. |

### 4.2 Candidate & User Profile Domain (Authoritative: Profile Service / `modules.candidate`, `modules.user`)

| Entity Class | `com.hyrrapp.modules.user.entity.UserProfile`, `com.hyrrapp.modules.auth.entity.User` |
|---|---|
| **Database Tables** | `user_profiles`, `users`, `user_skills`, `skills`, `user_experiences`, `user_educations` |
| **Primary Key** | `user_profiles.id`, `users.id` (BIGINT) |
| **Tenant Ownership** | Sovereign candidate ownership (`user_id`). Not tied to a single company. |
| **Lifecycle Status** | `users.status` (`ACTIVE`, `INACTIVE`, `SUSPENDED`), `user_profiles.is_searchable` (BOOLEAN), `user_profiles.is_public_profile` (BOOLEAN). |
| **Audit Timestamps** | `created_at`, `updated_at` |
| **Deletion Behavior** | GDPR "Right to be Forgotten" supported via anonymization script (`V106_1`, `V37_1`). |
| **Searchable Fields (Public/Talent)** | `first_name`, `last_name`, `headline`, `location`, `bio`, `years_of_experience`, `skills` (names), `current_company`, `current_title`. |
| **PROTECTED / SENSITIVE FIELDS (CRITICAL)** | `email`, `phone_number`, `residential_address`, `resume_file_path`, `salary_expectation`, `password_hash`, `internal_recruiter_notes`. **MUST NEVER be indexed in public or talent search projections.** |
| **Visibility Invariant** | Candidate profiles may only be indexed if `users.status = 'ACTIVE'` AND `user_profiles.is_searchable = TRUE` AND `user_profiles.is_public_profile = TRUE`. |
| **Existing Indexes** | `idx_user_profiles_user_id`, `idx_user_skills_user_id`, `idx_user_skills_skill_id`. |

### 4.3 Companies Domain (Authoritative: Company Service / `modules.company`)

| Entity Class | `com.hyrrapp.modules.company.entity.Company` |
|---|---|
| **Database Table** | `companies` |
| **Primary Key** | `id` (BIGINT) |
| **Tenant Ownership** | `owner_id` (BIGINT to `users.id`). Multi-member tenancy via `company_members`. |
| **Lifecycle Status** | `verification_status` (`VERIFIED`, `PENDING`, `REJECTED`, `SUSPENDED`), `status` (`ACTIVE`, `INACTIVE`). |
| **Audit Timestamps** | `created_at`, `updated_at` |
| **Deletion Behavior** | Soft deletion via `status = 'INACTIVE'`. |
| **Searchable Fields** | `name`, `industry`, `location`, `description`, `website`, `size_range`, `logo_url`, `founded_year`, `active_jobs_count`. |
| **Visibility Invariant** | Public search returns only companies where `status = 'ACTIVE'` AND `verification_status = 'VERIFIED'`. |
| **Existing Indexes** | `idx_companies_status`, `idx_companies_verified`, `idx_companies_name`. |

### 4.4 Recruitment Pipeline Domain (Authoritative: Applications / Interviews / Recruitment)

| Entity Classes | `JobApplication`, `Interview`, `CandidateEvaluation`, `JobOffer` |
|---|---|
| **Database Tables** | `job_applications`, `interviews`, `candidate_evaluations`, `job_offers` |
| **Tenant Ownership** | Dual ownership: Owned by candidate (`applicant_id`) and company (`company_id`). |
| **Lifecycle Status** | `job_applications.status`: `SUBMITTED`, `SCREENING`, `INTERVIEWING`, `OFFER_EXTENDED`, `HIRED`, `REJECTED`, `WITHDRAWN`. |
| **Visibility Invariant** | **Strictly Private**. Searchable only by the owning applicant or authorized company team members (`RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`). |
| **Search Needs** | Pipeline status filters, candidate name lookup within requisition, interview date ranges. |

---

## 5. Source of Truth & Data Ownership Invariants

To prevent split-brain states and data corruption, HUSP enforces strict data ownership rules:

1. **Non-Authoritative Invariant**:
   - The search platform (whether monolith search module or `hyrrapp-search-service`) is an **unauthoritative read-model projection**.
   - Search **never** mutates canonical database records.
   - Any attempt to update a job, company, or profile via a search endpoint is rejected.
2. **Event-Driven Projection Invariant**:
   - Projections in search storage (OpenSearch / projection tables) are updated strictly via verified domain events (`JobPostingPublishedEvent`, `JobPostingClosedEvent`, `CompanyUpdatedEvent`, `ProfileUpdatedEvent`).
3. **Eventual Consistency SLA**:
   - The acceptable latency between a database transaction commit in an authoritative service and index visibility in HUSP is **<= 2.0 seconds** under normal operating load.
4. **Idempotent Ingestion Invariant**:
   - Every indexing event carries a deterministic unique event ID and entity version number. Search projections verify event ordering and discard duplicate or stale deliveries.

---

## 6. Search-Specific Database Tables

The audit verified two existing search-specific tables in the repository:

1. **`user_search_histories` (`src/main/resources/schema.sql`, line 8693)**:
   ```sql
   CREATE TABLE IF NOT EXISTS user_search_histories (
       id         BIGSERIAL PRIMARY KEY,
       user_id    BIGINT       NOT NULL REFERENCES users(id),
       query      VARCHAR(255) NOT NULL,
       category   VARCHAR(255),
       created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL
   );
   CREATE INDEX IF NOT EXISTS idx_user_search_hist_user ON user_search_histories(user_id);
   ```
2. **`search_inbox_events` (`services/hyrrapp-search-service/src/main/resources/schema.sql`, line 63)**:
   ```sql
   CREATE TABLE IF NOT EXISTS search_inbox_events (
       id VARCHAR(100) PRIMARY KEY,
       event_type VARCHAR(100) NOT NULL,
       aggregate_id VARCHAR(100) NOT NULL,
       payload TEXT NOT NULL,
       processed_at TIMESTAMP NOT NULL,
       status VARCHAR(50) NOT NULL
   );
   ```

---

## 7. Database Migration Audit & Data Consistency Risks

1. **Index Scan Vulnerabilities**:
   - The monolith `JobSearchSpecification` executes queries using `LOWER(title) LIKE %?%`. B-Tree index `idx_job_postings_title` cannot optimize leading wildcards. PostgreSQL requires either `pg_trgm` (trigram index) or an external full-text search engine (OpenSearch).
2. **Missing Transactional Outbox for Search Synchronization**:
   - Authoritative services currently lack dedicated outbox tables specifically wired to search indexing topics. If a domain event fails to publish to Kafka, the search index permanently diverges from the database.
3. **Cascade Deletion Propagation**:
   - When a user requests account deletion under GDPR, or a company closes a job, deletion events must be guaranteed to propagate to OpenSearch to immediately purge or hide the corresponding documents.

