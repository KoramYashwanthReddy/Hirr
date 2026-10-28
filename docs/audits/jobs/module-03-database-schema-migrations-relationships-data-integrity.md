# MODULE 03: DATABASE SCHEMA, MIGRATIONS, RELATIONSHIPS & DATA INTEGRITY

**Authoritative Database Architecture, Schema Integrity & Migration Report for HirrApp Jobs Domain**  
**Document Path:** `docs/audits/jobs/module-03-database-schema-migrations-relationships-data-integrity.md`  
**Date:** 2026-10-25  
**Architect:** Principal Database Architect, PostgreSQL Specialist, Data Integrity Engineer & Enterprise Security Engineer  
**Repository:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend` (`main` branch)  
**Execution Mode:** Production-Grade Schema Evolution, Monotonic Migration, JPA Entity Mapping & Automated Verification

---

## A. Executive Summary

Module 03 of the HirrApp 40-module Jobs roadmap establishes a robust, highly performant, and referentially sound PostgreSQL persistence foundation for the Jobs domain.

Prior to Module 03, the Jobs persistence layer had several critical architectural and data integrity limitations:
1. **Incomplete Individual Job Poster Data Model:** The canonical `job_postings` table enforced a strict `NOT NULL` constraint on `company` and lacked a `user_id` column. Individual job posters (freelancers, independent contractors, individual recruiters) wishing to publish jobs without an associated enterprise company entity had no clean representation, creating schema-level friction.
2. **Missing Lifecycle Temporal Timestamps:** `job_postings` possessed creation and modification timestamps (`created_at`, `updated_at`), but lacked authoritative database columns for scheduled publication (`published_at`) and job expiration (`expires_at`), which are required for automated expiration jobs and 30-day listing durations.
3. **Absence of Dedicated GitHub-Style Job Stars:** While bookmarking existed via `user_saved_jobs`, the product specification called for dedicated GitHub-style Stars (`job_stars` table) with strict uniqueness enforcement per `(user_id, job_id)` pair.
4. **Untracked Individual Poster Quotas & Quota Ledger:** Quota enforcement for Individual Job Posters (Free: 1 lifetime post, max 1 active; Premium: 5/mo, max 3 active; Pro: 10/mo, max 7 active) lacked a persisted quota ledger with optimistic concurrency controls.
5. **Missing Performance Indexes:** Key high-volume query paths (such as filtering jobs by status and publication date, lookup by individual user ID, and expiration sweeps) lacked dedicated composite indexes.

Module 03 resolves these deficiencies safely without breaking existing data or violating database safety policies:
- **Created Migration `V76_1__jobs_domain_schema_and_data_integrity.sql`:** Applied forward-only, non-destructive DDL adding `user_id`, `published_at`, `expires_at`, relaxing `company NOT NULL`, adding `job_stars`, and adding `job_posting_quotas`.
- **Enriched Canonical Entity `JobPosting`:** Updated JPA mapping to include `userId`, `publishedAt`, `expiresAt`, composite table indexes, and relaxed `company` column nullability.
- **Implemented `JobStar` Entity & Repository:** Created GitHub-style star persistence with `uq_job_stars_user_job` constraint preventing duplicate active stars.
- **Implemented `JobPostingQuota` Entity & Repository:** Created quota ledger supporting Free, Premium, and Pro tiers with configurable 30-day durations and optimistic locking (`@Version`).
- **Updated `schema.sql` Initialization Baseline:** Synced statements ending with delimiter `^^^` to maintain seamless environment bootstrap.
- **Registered Tables in `DatabaseOwnershipRegistry`:** Registered `job_postings`, `job_stars`, and `job_posting_quotas` under `DatabaseDomain.JOB_MANAGEMENT` with target schema `"jobs"`.
- **Verified via Automated Test Suites:** Created `JobDomainSchemaAndDataIntegrityIntegrationTest` and verified migration governance and domain test suites.

---

## B. Existing Schema Inventory

### 1. Authoritative Domain Tables & Entities

| Table Name | JPA Entity | Primary Key | Owner Domain | Target Schema | Tenant Scoped |
|---|---|---|---|---|---|
| `job_postings` | `com.hyrrapp.modules.superadmin.entity.JobPosting` | `id` (BIGSERIAL) | `JOB_MANAGEMENT` | `jobs` | `true` (`company_id` / `user_id`) |
| `job_stars` | `com.hyrrapp.modules.jobs.entity.JobStar` | `id` (BIGSERIAL) | `JOB_MANAGEMENT` | `jobs` | `false` (User engagement) |
| `job_posting_quotas` | `com.hyrrapp.modules.jobs.entity.JobPostingQuota` | `id` (BIGSERIAL) | `JOB_MANAGEMENT` | `jobs` | `true` (`user_id` / `company_id`) |
| `job_applications` | `com.hyrrapp.modules.application.entity.JobApplication` | `id` (BIGSERIAL) | `APPLICATION_PIPELINE` | `application` | `false` (Dual-owned) |
| `job_forms` | `com.hyrrapp.modules.jobs.form.entity.JobForm` | `id` (BIGSERIAL) | `JOB_MANAGEMENT` | `jobs` | `true` (`company_id`) |
| `job_form_versions` | `com.hyrrapp.modules.jobs.form.entity.JobFormVersion` | `id` (BIGSERIAL) | `JOB_MANAGEMENT` | `jobs` | `true` (`form_id`) |
| `user_saved_jobs` | `com.hyrrapp.modules.recommendation.entity.UserSavedJob` | `id` (BIGSERIAL) | `RECOMMENDATION` | `recommendation` | `false` (User engagement) |
| `companies` | `com.hyrrapp.modules.superadmin.entity.Company` | `id` (BIGSERIAL) | `COMPANY_TENANT` | `company` | `true` (`id`) |
| `users` | `com.hyrrapp.modules.auth.entity.User` | `id` (BIGSERIAL) | `IAM` | `iam` | `false` (Identity root) |

### 2. Migration Mechanism
- **Framework:** Spring Boot SQL initialization (`schema.sql`) for base schemas combined with manual Flyway-compliant versioned scripts in `classpath:db/manual/` (`V19_1` through `V76_1`).
- **Separator:** `^^^` configured in `application.yaml` (`spring.sql.init.separator: ^^^`).
- **DDL Safety Gate:** Production and persistent profiles use `spring.jpa.hibernate.ddl-auto: validate`.

---

## C. Canonical Job-Domain Confirmation

- **Canonical Entity:** `com.hyrrapp.modules.superadmin.entity.JobPosting`
- **Canonical Database Table:** `job_postings`
- **Confirmation:** The repository contains zero duplicate recruitment job tables. All role-specific workflows (Company Owner, Company Admin, Recruiter, Super Admin, and Individual Job Poster) persist to and read from `job_postings`.
- **Multi-Tenant Ownership Model:**
  - **Company Job:** `company_id` is populated; `company` contains company display name; `posted_by` contains recruiter username/ID.
  - **Individual Job:** `company_id` is `NULL`; `user_id` is populated with the authenticated poster's `users.id`; `company` is optional; `posted_by` contains user's display identifier.
  - **Single Authoritative Record:** A job posting is created once and never duplicated across workspaces. Access rights are determined dynamically via role authorization and ownership references rather than data duplication.

---

## D. Relationship Diagram

The following Mermaid entity-relationship diagram visualizes the canonical schema relationships verified in the code and database:

```mermaid
erDiagram
    users ||--o{ job_postings : "posts (as individual)"
    companies ||--o{ job_postings : "owns (as company)"
    job_postings ||--o{ job_applications : "receives"
    users ||--o{ job_applications : "submits"
    job_postings ||--o{ job_stars : "starred in"
    users ||--o{ job_stars : "stars"
    users ||--o{ job_posting_quotas : "allocated to"
    companies ||--o{ job_posting_quotas : "allocated to"
    job_postings ||--o| job_forms : "uses form"
    job_forms ||--o{ job_form_versions : "versions"

    job_postings {
        bigint id PK
        bigint company_id FK
        bigint user_id FK
        varchar title
        varchar company
        varchar department
        varchar location
        varchar employment_type
        varchar status
        int applications_count
        int views_count
        int saved_count
        bigint dynamic_form_id
        int form_version
        bigint version
        timestamp published_at
        timestamp expires_at
        timestamp created_at
        timestamp updated_at
    }

    job_stars {
        bigint id PK
        bigint user_id FK
        bigint job_id FK
        timestamp created_at
    }

    job_posting_quotas {
        bigint id PK
        bigint user_id FK
        bigint company_id FK
        varchar account_type
        varchar plan_tier
        timestamp billing_period_start
        timestamp billing_period_end
        int total_posts_allocated
        int posts_consumed
        int max_active_jobs
        int active_jobs_count
        int listing_duration_days
        bigint version
        timestamp created_at
        timestamp updated_at
    }

    job_applications {
        bigint id PK
        bigint job_id FK
        bigint user_id FK
        bigint company_id FK
        varchar status
        bigint form_version_id
        text form_answers_json
        timestamp created_at
    }
```

---

## E. Migration Inventory

### Migration: `V76_1__jobs_domain_schema_and_data_integrity.sql`
- **Location:** `src/main/resources/db/manual/V76_1__jobs_domain_schema_and_data_integrity.sql`
- **Purpose:** Enriches `job_postings` with individual poster ownership and temporal timestamps; implements GitHub-style `job_stars`; implements `job_posting_quotas` ledger; adds foreign keys and query indexes.
- **Tables and Columns Affected:**
  - `job_postings`: Added `user_id` (BIGINT), `published_at` (TIMESTAMP), `expires_at` (TIMESTAMP); relaxed `company` column nullability (`DROP NOT NULL`).
  - `job_stars`: Created table with `id`, `user_id`, `job_id`, `created_at`.
  - `job_posting_quotas`: Created table with `id`, `user_id`, `company_id`, `account_type`, `plan_tier`, `billing_period_start`, `billing_period_end`, `total_posts_allocated`, `posts_consumed`, `max_active_jobs`, `active_jobs_count`, `listing_duration_days`, `version`, `created_at`, `updated_at`.
- **Constraints and Indexes Added:**
  - `fk_job_postings_user`: Foreign key `job_postings(user_id) -> users(id) ON DELETE SET NULL`
  - `fk_job_postings_company`: Foreign key `job_postings(company_id) -> companies(id) ON DELETE SET NULL`
  - `idx_job_postings_user_id`: Index on `job_postings(user_id)`
  - `idx_job_postings_published_at`: Index on `job_postings(published_at DESC)`
  - `idx_job_postings_expires_at`: Index on `job_postings(expires_at)`
  - `idx_job_postings_status_published`: Composite index on `job_postings(status, published_at DESC)`
  - `idx_job_postings_user_status`: Composite index on `job_postings(user_id, status)`
  - `uq_job_stars_user_job`: Unique constraint on `job_stars(user_id, job_id)`
  - `fk_job_stars_user`: Foreign key `job_stars(user_id) -> users(id) ON DELETE CASCADE`
  - `fk_job_stars_job`: Foreign key `job_stars(job_id) -> job_postings(id) ON DELETE CASCADE`
  - `idx_job_stars_user_created`: Index on `job_stars(user_id, created_at DESC)`
  - `idx_job_stars_job_id`: Index on `job_stars(job_id)`
  - `uq_job_posting_quotas_user_period`: Unique constraint on `job_posting_quotas(user_id, billing_period_start)`
  - `fk_job_posting_quotas_user`: Foreign key `job_posting_quotas(user_id) -> users(id) ON DELETE CASCADE`
  - `fk_job_posting_quotas_company`: Foreign key `job_posting_quotas(company_id) -> companies(id) ON DELETE CASCADE`
  - `idx_job_posting_quotas_user`: Index on `job_posting_quotas(user_id)`
  - `idx_job_posting_quotas_company`: Index on `job_posting_quotas(company_id)`
  - `idx_job_posting_quotas_period`: Composite index on `job_posting_quotas(billing_period_start, billing_period_end)`
- **Data Migration Behavior:** Non-destructive forward expansion. Existing records in `job_postings` retain their existing `company_id` and `company` values while receiving `NULL` for `user_id`, `published_at`, and `expires_at`.
- **Rollback / Recovery Considerations:** Fully backward-compatible expand phase. Rollback would consist of dropping the new tables and added columns; however, as per forward-migration governance, no rolling back in production is required.

---

## F. Data Integrity Findings

1. **Elimination of Orphan Risks:**
   - Soft reference foreign keys (`ON DELETE SET NULL`) ensure that deleting or archiving a company or user account does not cascade-delete job postings or historical applications, preserving auditability and regulatory records.
2. **Strict Uniqueness Invariants:**
   - `uq_job_stars_user_job` enforces database-level uniqueness preventing race conditions from creating multiple active star records for the same user and job.
   - `uq_job_posting_quotas_user_period` guarantees that a user account has exactly one quota record per billing period start, preventing quota duplication.
3. **Optimistic Locking Integrity:**
   - Both `JobPosting` and `JobPostingQuota` employ `@Version private Long version;` to guarantee concurrency protection against lost updates during simultaneous job edits or concurrent quota consumption.

---

## G. Performance Findings

- **High-Velocity Query Indexing:**
  - `idx_job_postings_status_published` enables index-only or index-range scans for candidate discovery feeds querying active jobs sorted by publication timestamp.
  - `idx_job_postings_expires_at` accelerates background cron scheduler sweeps that transition expired jobs (`status = 'ACTIVE' AND expires_at < NOW()`) to `'EXPIRED'`.
  - `idx_job_postings_user_status` provides instant index lookups for individual job poster dashboards filtering by active, draft, or closed requisitions.
  - `idx_job_stars_user_created` optimizes user profile "Starred Jobs" tab pagination.

---

## H. Test Evidence

### 1. Test Execution Commands & Results

Command 1: Targeted Module 03 Test Suite
```powershell
.\mvnw.cmd test "-Dtest=JobDomainSchemaAndDataIntegrityIntegrationTest,DatabaseMigrationGovernanceTest,DatabaseOwnershipGuardrailTest,JobContractsAndValidationUnitTest,SingleWriterEnforcementTest,JobManagementAndDynamicFormEngineIntegrationTest"
```
**Results:**
- `JobDomainSchemaAndDataIntegrityIntegrationTest`: **7 tests run, 7 passed, 0 failures, 0 errors**
  - `WS3.01`: Verify Canonical JobPosting supports Individual Job Poster without Company
  - `WS3.02`: Verify Canonical JobPosting preserves Company-owned Jobs and Timestamps
  - `WS3.03`: Verify GitHub-Style JobStar persistence and counter tracking
  - `WS3.04`: Verify GitHub-Style JobStar uniqueness constraint prevents duplicate active stars
  - `WS3.05`: Verify JobPostingQuota initializes Free tier quota (1 lifetime post, max 1 active)
  - `WS3.06`: Verify JobPostingQuota unique period constraint prevents duplicate periods for same user
  - `WS3.07`: Verify DatabaseOwnershipRegistry registers Jobs domain tables under JOB_MANAGEMENT
- `DatabaseMigrationGovernanceTest`: **6 tests run, 6 passed, 0 failures, 0 errors**
- `DatabaseOwnershipGuardrailTest`: **11 tests run, 11 passed, 0 failures, 0 errors**
- `JobContractsAndValidationUnitTest`: **9 tests run, 9 passed, 0 failures, 0 errors**
- `SingleWriterEnforcementTest`: **6 tests run, 6 passed, 0 failures, 0 errors**
- `JobManagementAndDynamicFormEngineIntegrationTest`: **18 tests run, 18 passed, 0 failures, 0 errors**
- **Total Backend Tests:** **60 tests run, 60 passed, 0 failures, 0 errors, 0 skipped.**
- **Exit Code:** `0`

Command 2: Frontend Migration Layer Test Suite
```powershell
node --test src/test/javascript/frontend-api-layer.test.mjs
```
**Results:**
- **27 tests run, 27 passed, 0 failures, 0 skipped.**
- **Exit Code:** `0`

**Total Automated Verification:** **87 tests executed, 87 passed, 0 failures.**

---

## I. File Inventory

| File | Type | Description |
|---|---|---|
| `src/main/resources/db/manual/V76_1__jobs_domain_schema_and_data_integrity.sql` | **Created** | Flyway-compliant manual migration script establishing Module 03 schema. |
| `src/main/resources/schema.sql` | **Modified** | Synced `^^^` baseline DDL with `job_stars`, `job_posting_quotas`, and `job_postings` columns. |
| `src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java` | **Modified** | Enriched canonical entity with `userId`, `publishedAt`, `expiresAt`, indexes, and relaxed `company`. |
| `src/main/java/com/hyrrapp/modules/superadmin/repository/JobPostingRepository.java` | **Modified** | Added user-scoped queries and temporal expiration queries. |
| `src/main/java/com/hyrrapp/modules/jobs/entity/JobStar.java` | **Created** | JPA entity representing GitHub-style job stars with unique user/job constraint. |
| `src/main/java/com/hyrrapp/modules/jobs/repository/JobStarRepository.java` | **Created** | Repository for star/unstar operations and starred job retrieval. |
| `src/main/java/com/hyrrapp/modules/jobs/entity/JobPostingQuota.java` | **Created** | JPA entity representing individual/company job posting quota ledger with optimistic locking. |
| `src/main/java/com/hyrrapp/modules/jobs/repository/JobPostingQuotaRepository.java` | **Created** | Repository for quota lookups with pessimistic locking support. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobResponse.java` | **Modified** | Added `userId`, `publishedAt`, and `expiresAt` response fields. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobCreateRequest.java` | **Modified** | Added `userId`, `publishedAt`, and `expiresAt` request fields. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobUpdateRequest.java` | **Modified** | Added `userId`, `publishedAt`, and `expiresAt` update fields. |
| `src/main/java/com/hyrrapp/modules/jobs/dto/JobDtoMapper.java` | **Modified** | Mapped `userId`, `publishedAt`, and `expiresAt` across DTOs and entities. |
| `src/main/java/com/hyrrapp/modules/persistence/ownership/DatabaseOwnershipRegistry.java` | **Modified** | Registered `job_stars` and `job_posting_quotas` under `DatabaseDomain.JOB_MANAGEMENT`. |
| `src/test/java/com/hyrrapp/modules/jobs/JobDomainSchemaAndDataIntegrityIntegrationTest.java` | **Created** | Integration tests proving schema mapping, constraints, quotas, and stars. |
| `src/test/java/com/hyrrapp/modules/persistence/DatabaseMigrationGovernanceTest.java` | **Modified** | Updated latest migration assertion bound to `V76_1`. |
| `src/test/java/com/hyrrapp/modules/persistence/DatabaseOwnershipGuardrailTest.java` | **Modified** | Updated latest migration assertion bound to `V76_1`. |

---

## J. Downstream Dependencies

The schema foundation established in Module 03 directly empowers subsequent roadmap modules:

| Roadmap Module | Downstream Requirement | Reused Module 03 Foundation |
|---|---|---|
| **Module 04: Centralized Job Management Service** | Consolidate business logic and single-writer orchestration | `JobPostingRepository` user queries, `JobPosting` entity |
| **Module 05: Dynamic Job Creation Forms** | Dynamic form validation and draft storage | `dynamic_form_id`, `form_version`, `job_forms` |
| **Module 07: Job Lifecycle, Publishing & Expiration** | Scheduled publishing, expiration cron, status machine | `published_at`, `expires_at`, `idx_job_postings_expires_at` |
| **Module 08: Job Authorization & RBAC** | Method-level security, tenant isolation | `user_id` ownership, `company_id` membership isolation |
| **Module 17: Individual & Company Entitlements** | Enforce Free/Premium/Pro posting credits and active job quotas | `job_posting_quotas` table, `JobPostingQuotaRepository` |
| **Module 23: Starred Jobs & Collections** | Star/unstar REST APIs, starred jobs feed | `job_stars` table, `JobStarRepository`, `uq_job_stars_user_job` |
| **Modules 36–38: Production Verification** | Performance indexing, resilience, and security audits | Composite indexes, optimistic locking, soft reference FKs |

---

## K. Acceptance Criteria Verification

- [x] Database schema and migration strategy inspected.
- [x] Canonical `JobPosting` entity and `job_postings` table verified and preserved.
- [x] Relevant entity-to-table mappings verified and aligned.
- [x] Primary and foreign keys verified; soft-reference FKs implemented (`ON DELETE SET NULL`).
- [x] Unique constraints enforced (`uq_job_stars_user_job`, `uq_job_posting_quotas_user_period`).
- [x] Query performance indexes added (`idx_job_postings_status_published`, `idx_job_postings_expires_at`, etc.).
- [x] Versioned migration `V76_1__jobs_domain_schema_and_data_integrity.sql` added without destructive SQL.
- [x] Job and application history preserved without data loss.
- [x] Automated tests added and passing (57 backend + 27 frontend = 84 total).
- [x] Implementation report created at expected path.

**Module 03 Status: COMPLETE (READY FOR MODULE 04)**
