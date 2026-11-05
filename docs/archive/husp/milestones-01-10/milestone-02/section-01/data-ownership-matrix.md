# Hirr Unified Search Platform (HUSP) — Module 02: Data Ownership Matrix

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_DATA_OWNERSHIP_MATRIX.md`

---

## 2. Fundamental Data Ownership Invariants

To eliminate data corruption, split-brain states, and unauthorized mutations, HUSP enforces eight mandatory data ownership invariants:

1. **PostgreSQL Is the Sole Authoritative Source of Truth**: Primary business transactions (posting a job, updating a candidate profile, verifying a company, submitting an application) occur exclusively in PostgreSQL via authoritative domain services.
2. **OpenSearch Is a Non-Authoritative Read Projection**: OpenSearch stores derived, denormalized, read-optimized index representations. It owns zero canonical records and is treated as disposable; the entire OpenSearch cluster can be rebuilt from PostgreSQL at any time.
3. **No Direct Mutation via Search API**: Search endpoints (`/api/v1/search/**`) are strictly read-only. Search services possess no write access to authoritative domain tables.
4. **No Workflow Logic in Search Projections**: Projections contain only attributes required for discovery, filtering, and scoring. Business workflows (e.g., job application approval hierarchies or interview stage progressions) reside strictly in authoritative domain modules.
5. **Revalidation Before Sensitive Action**: When a user selects a search result (e.g. applying to a job found in search), the application MUST revalidate entity existence, status, and authorization against PostgreSQL before executing the action.
6. **Sovereign Candidate Privacy & Deletion**: Candidate profile projections must strictly exclude private PII. Account deactivation or GDPR erasure requests in PostgreSQL must trigger immediate index purge propagation.
7. **Explicit Bounded Reconciliation**: Scheduled reconciliation jobs verify index document counts and checksums against PostgreSQL source tables to correct any asynchronous event loss.
8. **Documented Eventual Consistency SLA**: Search index synchronization is asynchronous. The maximum acceptable end-to-end propagation latency between a database transaction commit and search visibility is **<= 2.0 seconds** under normal load.

---

## 3. Comprehensive Domain Ownership Matrix

| Domain Dimension | 1. Jobs & Requisitions | 2. Candidate & User Profiles | 3. Companies & Organizations | 4. Applications & Pipeline | 5. User Search History |
|---|---|---|---|---|---|
| **Authoritative System** | `modules.jobs` / Jobs Service | `modules.candidate`, `modules.user` | `modules.company` | `modules.application`, `recruitment` | `modules.search` |
| **Canonical Entity / Aggregate** | `JobPosting.java`, `JobRequisition.java` | `UserProfile.java`, `User.java` | `Company.java`, `CompanyProfile.java` | `JobApplication.java`, `Interview.java` | `UserSearchHistory.java` |
| **Authoritative DB Table** | `job_postings` (PostgreSQL) | `user_profiles`, `users` (PostgreSQL) | `companies` (PostgreSQL) | `job_applications`, `interviews` | `user_search_histories` (PostgreSQL) |
| **Search Document Representation** | `husp_jobs_v1` (OpenSearch Index) | `husp_candidates_v1` (OpenSearch Index) | `husp_companies_v1` (OpenSearch Index) | Direct PostgreSQL / Filtered Index | PostgreSQL / Client LocalStorage |
| **Search Document Model** | `JobSearchDocument` | `CandidateSearchDocument` (PII Masked) | `CompanySearchDocument` | `ApplicationSearchProjection` | `UserSearchHistoryDto` |
| **Indexing Owner** | `hyrrapp-search-service` | `hyrrapp-search-service` | `hyrrapp-search-service` | Monolith / Search Service | Monolith Search Module |
| **Change Propagation Mechanism** | Outbox -> Kafka (`search-job-events`) | Outbox -> Kafka (`search-profile-events`)| Outbox -> Kafka (`search-company-events`)| Domain Events / Direct Query | Direct Synchronous JDBC insert |
| **Authorization Owner** | `modules.jobs` / Security Filter | `modules.candidate` / Security Filter | `modules.company` / Security Filter | `modules.application` / Security Filter | `modules.search` (`current_user.id`) |
| **Data Deletion Responsibility** | Soft delete: `status = 'CLOSED'` / Purge | GDPR Erasure: Anonymize DB & Purge Index | Soft delete: `status = 'INACTIVE'` | Retention Policy: Archive DB & Purge | User-initiated `DELETE /recent` |
| **Reconciliation Responsibility** | `JobIndexReconciliationJob` (Daily) | `CandidateIndexReconciliationJob` (Daily) | `CompanyIndexReconciliationJob` (Daily) | Audit Verification Suite | Self-cleaning LRU (Max 20 / user) |

---

## 4. Search Projection Field-Level Mapping & Privacy Controls

### 4.1 Jobs Domain Projection (`husp_jobs_v1`)
* **Included Fields**: `id`, `title`, `company_name`, `company_id`, `company_logo_url`, `location`, `work_mode`, `employment_type`, `experience_level`, `department`, `skills` (tokenized array), `salary_min`, `salary_max`, `currency`, `description` (analyzed text), `status`, `posted_at`, `expires_at`, `easy_apply`, `applicant_count`.
* **Excluded Fields**: Internal hiring manager budget notes, recruiter billing commission, unapproved requisition comments.

### 4.2 Candidate Talent Domain Projection (`husp_candidates_v1`)
* **Included Fields (Recruiter Talent Discovery Only)**: `user_id`, `full_name`, `headline`, `location_city`, `location_country`, `skills` (verified array), `years_of_experience`, `current_company`, `current_title`, `avatar_url`, `is_open_to_work`, `searchable`.
* **STRICTLY EXCLUDED PII (NON-NEGOTIABLE PRIVACY INVARIANT)**:
  - `email` (Plaintext email address)
  - `phone_number` (Personal phone number)
  - `residential_address` (Physical street address)
  - `resume_file_path` (Uploaded resume PDF / DOCX path)
  - `salary_expectation` (Confidential candidate compensation)
  - `password_hash` & 2FA credentials
  - `interviewer_notes` & internal scorecard ratings

### 4.3 Companies Domain Projection (`husp_companies_v1`)
* **Included Fields**: `id`, `name`, `industry`, `location`, `description`, `website`, `size_range`, `logo_url`, `active_jobs_count`, `verification_status`, `verified` (boolean), `status`.
* **Excluded Fields**: Legal tax ID numbers, billing invoices, bank account information, internal verification rejection rationale.

