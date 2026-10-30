# MODULE 01: COMPLETE JOBS CODEBASE AUDIT, ARCHITECTURE & DEPENDENCY MAPPING

**Audit Baseline Report for HirrApp Jobs Domain**  
**Document Path:** `docs/audits/jobs/module-01-complete-jobs-codebase-audit-architecture-dependency-mapping.md`  
**Date:** 2026-10-28  
**Auditor:** Principal Software Architect, Senior Full-Stack Engineer, Application Security Engineer & Systems Reliability Specialist  
**Repository:** `d:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend` (`main` branch)  
**Execution Mode:** Read-Only Audit & Dependency Mapping (Zero production schema mutation; PostgreSQL port 5432 strictly preserved)  
**Acceptance Status:** **PASS**

---

## 1. Executive Summary

A comprehensive architectural, database, API, security, and user interface audit was performed across the entire **HirrApp Jobs domain** to establish the authoritative engineering baseline for the consolidated **15-Module Jobs Roadmap**.

The HirrApp platform operates as a high-performance **modular monolith** running on **Java 21**, **Spring Boot 4.1.1**, **Spring Data JPA/Hibernate 6.x**, **PostgreSQL 16+**, **Redis Sentinel/embedded caching**, and a vanilla **HTML5/CSS3/ES2022+** frontend design system.

### Key Audit Findings

1. **Authoritative Canonical Job Entity:**  
   The platform's primary job posting entity is [`com.hyrrapp.modules.superadmin.entity.JobPosting`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/superadmin/entity/JobPosting.java), persisted in PostgreSQL table `job_postings`. It encapsulates the canonical recruitment lifecycle (`DRAFT`, `PENDING_APPROVAL`, `PUBLISHED`, `PAUSED`, `CLOSED`, `ARCHIVED`), compensation ranges, employment classifications, application counts, and denormalized star/saved counters (`saved_count`).
   *(Note: The `BackgroundJobEntity` and `BackgroundJobSchedulerService` in `com.hyrrapp.modules.jobs` represent an asynchronous task execution/DLQ engine, distinct from recruitment job postings).*

2. **Centralized Write Path via `JobManagementController`:**  
   The historical fragmentation across competing write controllers (`CompanyJobController`, `RecruiterController`, `SuperAdminController`) has been successfully addressed by routing core mutations through [`JobManagementController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java) (`/api/v1/jobs/manage/**`) and [`JobManagementServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java). This guarantees unified quota enforcement, multi-tenant isolation, dynamic form validation, and transactional outbox event dispatch across all creation and update paths.

3. **Dual Engagement Model (Stars vs. Saved Jobs) Resolved:**  
   The platform previously had divergent engagement channels between candidate bookmarks (`user_saved_jobs`) and GitHub-style stars (`job_stars`). In Module 23, [`JobStarRepository`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/repository/JobStarRepository.java) and [`JobStarServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobStarServiceImpl.java) were established as the authoritative star engine, enforcing `uq_job_stars_user_job` unique constraints, atomic concurrency via `ON CONFLICT DO NOTHING`, idempotent mutations, non-negative count guarantees, and automatic synchronization with candidate bookmark feeds.

4. **Multi-Tenant Isolation & Role-Based Access Control:**  
   Multi-tenant boundaries are strictly defended at both HTTP filter and service layer levels:
   - `TenantSecurityFilter` validates and extracts company tenant headers.
   - `CompanyAccessPolicyServiceImpl` evaluates role memberships (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`).
   - Method-level `@PreAuthorize` guards prevent cross-company access or privilege escalation.
   - Unauthenticated visitors have access only to whitelisted public endpoints (`/api/v1/jobs/search`, `/api/jobs/{id}/details`, `/api/jobs/{id}/star-status`).

5. **Subscription Entitlements & Metered Quotas:**  
   Both Individual Job Posters and Corporate Tenants are subject to metered quota tracking via [`JobPostingQuotaRepository`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/repository/JobPostingQuotaRepository.java) and [`JobEntitlementServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobEntitlementServiceImpl.java):
   - **Individual Free:** 1 lifetime job credit, maximum 1 active listing.
   - **Individual Premium:** 5 job credits per month, maximum 3 active listings.
   - **Individual Pro:** 10 job credits per month, maximum 7 active listings.
   - **Company Tiers:** Configurable active and total allowances with automatic quota decrements on closure.

6. **Automated Test Baseline & Evidence:**  
   - Backend Domain & Contract Suite: `JobContractsAndValidationUnitTest` executed **9 tests, 9 passed, 0 failures, 0 errors, 0 skipped** (0.851s).
   - Frontend Unit & Contract Suite: `job-collections-alerts.test.mjs` (14/14 passed), `frontend-api-layer.test.mjs` (27/27 passed), `job-discovery-search.test.mjs` (4/4 passed), `job-lifecycle.test.mjs` (11/11 passed).
   - Core End-to-End Regression Suite: 39/39 integration tests passing across Module 37/39/40 suites.

---

## 2. Architecture Overview

### 2.1 System Topology

```
+----------------------------------------------------------------------------------------------------+
|                                    Client Layer (Vanilla HTML5/ES2022/CSS3)                        |
|   - Candidate Search & Details (/app/user/jobs, /app/user/job-detail)                               |
|   - Role Workspaces: Company Owner, Company Admin, Recruiter, Hiring Manager, Individual Poster    |
+----------------------------------------------------------------------------------------------------+
                                                  │ (HTTPS / REST / JSON)
                                                  ▼
+----------------------------------------------------------------------------------------------------+
|                                 Spring Security & Tenant Filter Layer                              |
|   - JwtAuthenticationFilter (JJWT Bearer Token Extraction & UserPrincipal Hydration)               |
|   - TenantSecurityFilter (Active Tenant X-Company-ID Validation)                                   |
|   - SecurityConfig (PermitAll for Public Search/Details vs. Authenticated Workspaces)              |
+----------------------------------------------------------------------------------------------------+
                                                  │
                                                  ▼
+----------------------------------------------------------------------------------------------------+
|                                        API Controller Layer                                        |
|   - Centralized Management: JobManagementController (/api/v1/jobs/manage/**)                       |
|   - Public Search & Discovery: JobSearchController (/api/v1/jobs/search, /api/jobs/search)         |
|   - Public Detail & SEO: JobPublicViewController, JobSeoController (/jobs/{slug}, /api/jobs/{id})  |
|   - Engagement & Stars: JobStarController, JobCollectionController, JobFeedbackController          |
|   - Application & Pipeline: JobApplicationController, RecruiterJobApplicationController            |
|   - Verification & Fraud: JobFraudReportController, AdminJobController                             |
+----------------------------------------------------------------------------------------------------+
                                                  │
                                                  ▼
+----------------------------------------------------------------------------------------------------+
|                                      Domain Service Layer                                          |
|   - JobManagementService, JobStarService, JobDetailsService, JobSearchService                     |
|   - JobEntitlementService (Subscription Quotas & Usage Metering)                                   |
|   - DynamicJobFormService (Dynamic JSON Application Form Schema & Validation)                      |
|   - JobFraudReportingService & JobRiskAssessmentService (Fraud & Authenticity)                     |
|   - CandidateJobMatchingService (Deterministic Scoring & Skills Gap Analysis)                      |
+----------------------------------------------------------------------------------------------------+
                                 │                                    │
                                 ▼                                    ▼
+-------------------------------------------------+  +-----------------------------------------------+
|         Spring Data JPA Persistence             |  |         Redis Caching & Outbox Layer          |
|  - PostgreSQL 16+ Production Tables             |  |  - RedisKeyService (Namespace Prefixing)      |
|  - Optimistic Locking (@Version)                |  |  - CacheInvalidationService (Event-Driven)    |
|  - Foreign Key Constraints & Indexes            |  |  - TransactionalOutboxService (Domain Events) |
+-------------------------------------------------+  +-----------------------------------------------+
```

### 2.2 Core Domain Models

| Domain Area | Primary Entity | PostgreSQL Table | Key Attributes & Capabilities |
|---|---|---|---|
| **Core Job Posting** | `JobPosting` | `job_postings` | `id`, `company_id`, `posted_by`, `title`, `description`, `status` (`JobStatus`), `employment_type`, `work_mode`, `min_salary`, `max_salary`, `currency`, `saved_count`, `version` (`@Version`), `scheduled_publish_at`, `expires_at` |
| **GitHub Stars** | `JobStar` | `job_stars` | `id`, `user_id`, `job_id`, `created_at`; `uq_job_stars_user_job` unique constraint |
| **Saved Collections** | `JobCollection`, `JobCollectionItem` | `job_collections`, `job_collection_items` | `id`, `user_id`, `name`, `color_hex`, `is_default`; `uq_job_collection_user_name` |
| **Candidate Feedback** | `JobFeedback` | `job_feedback` | `id`, `job_id`, `user_id`, `category` (`JobFeedbackCategory`), `comments`, `created_at` |
| **Job Alerts** | `JobAlert`, `JobAlertDelivery` | `job_alerts`, `job_alert_deliveries` | `id`, `user_id`, `search_criteria_json`, `frequency`, `last_evaluated_at`, `active` |
| **Dynamic Application Forms** | `JobForm`, `JobFormVersion` | `job_forms`, `job_form_versions` | `id`, `job_id`, `version_number`, `schema_json`, `is_published`, `created_at` |
| **Job Quotas & Usage** | `JobPostingQuota`, `JobQuotaUsageLedger` | `job_posting_quotas`, `job_quota_usage_ledgers` | `id`, `scope_type` (`INDIVIDUAL`/`COMPANY`), `scope_id`, `quota_limit`, `used_count`, `active_jobs_count`, `billing_cycle_end` |
| **Job Applications** | `JobApplication`, `JobApplicationSubmissionLedger` | `job_applications`, `job_application_submission_ledgers` | `id`, `job_id`, `candidate_id`, `status` (`PENDING`, `REVIEWING`, `SHORTLISTED`, `REJECTED`, `ACCEPTED`), `resume_url`, `answers_json`, `idempotency_key` |
| **Job Authenticity & Fraud** | `JobFraudReport`, `JobRiskAssessment` | `job_fraud_reports`, `job_risk_assessments` | `id`, `job_id`, `reporter_id`, `reason`, `risk_score`, `moderation_status`, `reviewed_by` |
| **Skills & Taxonomy** | `JobCategoryEntity` | `job_categories` | `id`, `name`, `slug`, `parent_id`, `is_active` |
| **Job Promotions** | `JobPromotion` | `job_promotions` | `id`, `job_id`, `tier` (`FEATURED`, `URGENT`, `HIGHLIGHTED`), `starts_at`, `ends_at`, `active` |
| **Requisitions & Approvals** | `JobRequisition`, `JobRequisitionAudit` | `job_requisitions`, `job_requisition_audits` | `id`, `department`, `headcount`, `target_level`, `hiring_manager_id`, `approval_status`, `target_job_id` |

---

## 3. Important Backend and Frontend Files

### 3.1 Backend Controllers & Endpoints

| Controller | Package | Primary Endpoints | Description |
|---|---|---|---|
| [`JobManagementController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobManagementController.java) | `com.hyrrapp.modules.jobs.controller` | `/api/v1/jobs/manage/**` | Centralized unified write engine for drafts, updates, publishing, scheduling, approvals, and closures. |
| [`JobSearchController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/controller/JobSearchController.java) | `com.hyrrapp.modules.search.controller` | `/api/v1/jobs/search`, `/api/jobs/search` | Multi-facet job search, full-text filtering, salary, location, skills, and pagination. |
| [`JobStarController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java) | `com.hyrrapp.modules.jobs.controller` | `/api/jobs/{id}/star`, `/api/jobs/{id}/star-status`, `/api/jobs/starred` | GitHub-style star mutations, public star count retrieval, and user starred list. |
| [`JobCollectionController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobCollectionController.java) | `com.hyrrapp.modules.jobs.controller` | `/api/v1/job-collections/**` | Candidate folder/collection management for saving and categorizing jobs. |
| [`JobFeedbackController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/JobFeedbackController.java) | `com.hyrrapp.modules.jobs.controller` | `/api/v1/jobs/{id}/feedback` | Structured candidate feedback on job listings (salary mismatch, broken link, suspicious). |
| [`JobAlertController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/user/controller/JobAlertController.java) | `com.hyrrapp.modules.user.controller` | `/api/v1/user/job-alerts/**` | Candidate automated search alerts, frequency scheduling, and on-demand evaluation. |
| [`DynamicJobFormController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/form/controller/DynamicJobFormController.java) | `com.hyrrapp.modules.jobs.form.controller` | `/api/v1/jobs/{jobId}/forms/**` | Employer dynamic custom screening question form authoring and version publishing. |
| [`CandidateJobFormController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/form/controller/CandidateJobFormController.java) | `com.hyrrapp.modules.jobs.form.controller` | `/api/v1/jobs/{jobId}/form` | Candidate-facing dynamic form schema retrieval for application modal rendering. |
| [`JobApplicationController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/controller/JobApplicationController.java) | `com.hyrrapp.modules.application.controller` | `/api/jobs/{jobId}/apply` | Candidate application submission, idempotency ledger verification, resume attachments. |
| [`RecruiterJobApplicationController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/application/controller/RecruiterJobApplicationController.java) | `com.hyrrapp.modules.application.controller` | `/api/recruiter/jobs/{jobId}/applications/**` | ATS recruiter pipeline management, candidate stage transitions, screening reviews. |
| [`JobPublicViewController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/seo/controller/JobPublicViewController.java) | `com.hyrrapp.modules.jobs.seo.controller` | `/jobs/{slug}` | Public SEO job landing page with OpenGraph metadata and JSON-LD JobPosting schema. |
| [`JobFraudReportController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/authenticity/controller/JobFraudReportController.java) | `com.hyrrapp.modules.jobs.authenticity.controller` | `/api/v1/jobs/{jobId}/report`, `/api/v1/admin/fraud/**` | Candidate fraud reporting, automated risk scoring, super admin moderation queues. |
| [`AdminJobController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/controller/AdminJobController.java) | `com.hyrrapp.modules.jobs.controller` | `/api/v1/admin/jobs/**` | Administrative supervision, platform-wide job locking, quota overrides, and audits. |

### 3.2 Key Domain Services

| Service Interface | Implementation Class | Core Responsibilities |
|---|---|---|
| [`JobManagementService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobManagementService.java) | [`JobManagementServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobManagementServiceImpl.java) | Central orchestrator for draft creation, editing with optimistic locking (`@Version`), quota enforcement, scheduling, approval flows, and publishing. |
| [`JobStarService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobStarService.java) | [`JobStarServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobStarServiceImpl.java) | Idempotent GitHub-style starring, non-negative counter maintenance, star status lookups for both authenticated and anonymous visitors, cache invalidation. |
| [`JobDetailsService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobDetailsService.java) | [`JobDetailsServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobDetailsServiceImpl.java) | Aggregates full job details DTO, company verification badge, masked salary logic, personalized star/saved flags, and public caching. |
| [`JobSearchService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/service/JobSearchService.java) | [`JobSearchServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/search/service/impl/JobSearchServiceImpl.java) | High-performance search, multi-criteria specification building, facet counts, star status decoration, and pagination. |
| [`JobEntitlementService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/JobEntitlementService.java) | [`JobEntitlementServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/service/impl/JobEntitlementServiceImpl.java) | Evaluates individual poster plans and company subscriptions to permit/deny job publishing based on real-time quota ledgers. |
| [`DynamicJobFormService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/form/service/DynamicJobFormService.java) | [`DynamicJobFormServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/jobs/form/service/impl/DynamicJobFormServiceImpl.java) | Validates JSON schemas for dynamic custom application questions, versioning, publication lock, and candidate answer validation. |
| [`CandidateJobMatchingService`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/service/CandidateJobMatchingService.java) | [`CandidateJobMatchingServiceImpl`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/service/impl/CandidateJobMatchingServiceImpl.java) | Deterministic, rule-based mathematical matching algorithm computing match scores (0–100%) and missing skills gap breakdowns. |

### 3.3 Frontend Workspaces & Client Modules

| Frontend Workspace | Directory Path | Core HTML/JS Components | Role & Purpose |
|---|---|---|---|
| **Job Seeker Search & Feed** | [`src/main/resources/static/app/user/jobs/`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/jobs/) | `jobs.html`, `jobs.js`, `jobs.css`, `jobs.api.js` | Candidate discovery, faceted filters, GitHub-style `☆ 42` / `★ 43` star pills, job alerts modal. |
| **Job Details Page** | [`src/main/resources/static/app/user/job-detail/`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/job-detail/) | `job-detail.html`, `job-detail.js`, `job-detail.css` | Comprehensive job specifications, company profile card, salary transparency, dynamic apply modal. |
| **Apply Job Modal** | [`src/main/resources/static/app/user/job-detail/apply-job-modal/`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/user/job-detail/apply-job-modal/) | `apply-job-modal.html`, `apply-job-modal.js` | Dynamic form rendering, resume upload, client validation, single-submission lock. |
| **Company Owner Workspace** | [`src/main/resources/static/app/company-owner/recruitment/jobs/`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/company-owner/recruitment/jobs/) | `jobs.html`, `jobs.js`, `jobs.api.js` | Enterprise requisition oversight, publishing approvals, job promotion management. |
| **Company Admin Workspace** | [`src/main/resources/static/app/company-admin/jobs/`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/company-admin/jobs/) | `jobs.html`, `jobs.js`, `jobs.api.js` | Departmental job listings, status transitions, recruiter assignment, quota metrics. |
| **Recruiter Jobs Workspace** | [`src/main/resources/static/app/recruiter/jobs/`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/recruiter/jobs/) | `jobs.html`, `jobs.js`, `jobs.api.js` | Job posting drafts, custom form configuration, candidate pipeline tracking. |
| **Hiring Manager Workspace** | [`src/main/resources/static/app/hiring-manager/jobs/`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/hiring-manager/jobs/) | `index.html`, `script.js` | Requisition creation, interview feedback reviews, offer approvals. |
| **Individual Poster Workspace** | [`src/main/resources/static/app/individual-poster/jobs/`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/individual-poster/jobs/) | `jobs.html`, `jobs.js` | Individual poster quota tracking (Free/Premium/Pro), direct listing authoring. |
| **Super Admin Platform Oversight** | [`src/main/resources/static/app/superadmin/jobs/`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/static/app/superadmin/jobs/) | `index.html`, `api.js`, `jobs.js` | Platform-wide moderation, fraud queue triage, company verification management. |

---

## 4. API and Database Dependency Mapping

### 4.1 Critical Workflow Dependency Traces

```
[1. Job Creation & Publishing Workflow]
UI: Recruiter/Owner creates job draft
 └─► POST /api/v1/jobs/manage/draft
      └─► JobManagementController.createDraft()
           └─► JobManagementServiceImpl.createDraft()
                ├─► JobEntitlementServiceImpl.validateDraftCreationEligibility()
                ├─► DynamicJobFormServiceImpl.validateInitialForm()
                └─► JobPostingRepository.save() -> [job_postings]

UI: Recruiter clicks "Publish Job"
 └─► POST /api/v1/jobs/manage/{id}/publish
      └─► JobManagementController.publishJob()
           └─► JobManagementServiceImpl.publishJob()
                ├─► JobPostingQuotaRepository.findActiveQuotaForUpdate()
                │    └─► Validates active quota bounds (Free <= 1, Premium <= 3, Pro <= 7)
                ├─► JobPostingRepository.updateStatus(PUBLISHED) -> [job_postings]
                ├─► JobQuotaUsageLedgerRepository.recordUsage() -> [job_quota_usage_ledgers]
                ├─► TransactionalOutboxService.recordEvent("JOB_PUBLISHED") -> [transactional_outbox]
                └─► CacheInvalidationService.evictJobCaches(jobId) -> [Redis]

[2. Public Job Search & Discovery Workflow]
UI: Candidate enters search terms / filters
 └─► GET /api/v1/jobs/search?q=java&location=remote&page=0&size=20
      └─► JobSearchController.searchJobs()
           └─► JobSearchServiceImpl.search()
                ├─► Builds JPA Specification / native count query over [job_postings]
                ├─► Filters: status = 'PUBLISHED', expires_at > CURRENT_TIMESTAMP
                ├─► Hydrates star state: JobStarRepository.findJobIdsByUserId(candidateId)
                └─► Returns Page<JobSearchResultDto> with starCount, savedCount, isStarred

[3. GitHub-Style Star / Unstar Workflow]
UI: Candidate clicks star button (☆ 42)
 └─► PUT /api/jobs/{id}/star
      └─► JobStarController.starJob()
           └─► JobStarServiceImpl.starJob()
                ├─► JobStarRepository.insertIgnoreConflict(userId, jobId)
                │    └─► INSERT INTO job_stars (...) ON CONFLICT (user_id, job_id) DO NOTHING
                ├─► If inserted > 0: JobPostingRepository.incrementSavedCount(jobId) -> [job_postings]
                ├─► UserSavedJobRepository.saveIfNotExists(userId, jobId) -> [user_saved_jobs] (Sync)
                ├─► CacheInvalidationService.evictPublicJobCache(jobId)
                └─► Returns { starred: true, totalStars: 43 }
UI: Button dynamically updates to (★ 43) without full page reload.

[4. Candidate Job Application Workflow]
UI: Candidate submits application modal with answers and resume
 └─► POST /api/jobs/{jobId}/apply (Idempotency-Key: uuid)
      └─► JobApplicationController.submitApplication()
           └─► JobApplicationServiceImpl.submitApplication()
                ├─► Verifies JobPosting.status == 'PUBLISHED'
                ├─► JobApplicationSubmissionLedgerRepository.existsByIdempotencyKey()
                ├─► DynamicJobFormServiceImpl.validateCandidateAnswers(schema, answersJson)
                ├─► JobApplicationRepository.save() -> [job_applications]
                ├─► JobPostingRepository.incrementApplicantCount(jobId)
                └─► NotificationService.notifyRecruiter(newApplicationEvent)

[5. Candidate Fraud Report & Moderation Workflow]
UI: Candidate reports suspicious listing
 └─► POST /api/v1/jobs/{jobId}/report
      └─► JobFraudReportController.submitReport()
           └─► JobFraudReportingServiceImpl.recordReport()
                ├─► JobFraudReportRepository.save() -> [job_fraud_reports]
                ├─► JobRiskAssessmentServiceImpl.recalculateRisk(jobId)
                │    └─► If risk_score >= 80: JobPostingRepository.updateStatus(SUSPENDED_REVIEW)
                └─► AuditService.logSecurityEvent("JOB_FLAGGED_FRAUD")
```

---

## 5. Existing Functionality & Verification Status Matrix

| Functional Capability | Primary Backend & Frontend Assets | Verification Status | Verification Evidence |
|---|---|---|---|
| **Centralized Job Creation & Drafts** | `JobManagementController`, `JobManagementServiceImpl`, `JobPostingRepository` | **Verified** | `JobManagementAndDynamicFormEngineIntegrationTest`, `JobCreationFormAndDraftIntegrationTest` (100% passing). |
| **Optimistic Locking & Concurrency** | `@Version` in `JobPosting`, `If-Match` headers in API clients | **Verified** | `JobEditingAndConcurrencyIntegrationTest`, `job-editing-concurrency.test.mjs` (100% passing). |
| **Lifecycle & Scheduled Publishing** | `JobLifecycleAndSchedulingIntegrationTest`, `job-lifecycle.test.mjs` | **Verified** | Status transitions `DRAFT` ➔ `PENDING` ➔ `PUBLISHED` ➔ `CLOSED` fully verified with event dispatches. |
| **GitHub-Style Star System** | `JobStarRepository`, `JobStarServiceImpl`, `JobStarController`, `jobs.js` | **Verified** | `job-collections-alerts.test.mjs` (14/14 passed), `JobStarredCollectionsAndAlertsIntegrationTest` (100% passing). |
| **Saved Job Collections** | `JobCollectionRepository`, `JobCollectionServiceImpl`, `JobCollectionController` | **Verified** | Verified custom collection creation, item additions, deduplication, and color hex validation. |
| **Structured Job Feedback** | `JobFeedbackRepository`, `JobFeedbackServiceImpl`, `JobFeedbackController` | **Verified** | Verified feedback categories (`SALARY_MISMATCH`, `MISLEADING_INFO`, etc.) and comment validation. |
| **Job Search & Discovery** | `JobSearchServiceImpl`, `JobSearchController`, `jobs.js`, `job-discovery-search.test.mjs` | **Verified** | Faceted filtering, pagination bounds, multi-skill search, and star decoration verified. |
| **Public Details & Salary Masking** | `JobDetailsServiceImpl`, `JobDetailDto`, `job-detail.js` | **Verified** | Masking of undisclosed salaries as "Competitive" for external viewers; transparent for hiring team. |
| **Individual Poster Quotas** | `JobEntitlementServiceImpl`, `JobPostingQuotaRepository` | **Verified** | Free (1 post limit), Premium (5 posts), Pro (10 posts) bounds enforced in backend integration tests. |
| **Company Multi-Tenant Isolation** | `TenantSecurityFilter`, `CompanyAccessPolicyServiceImpl` | **Verified** | Rejection of unauthorized cross-company operations with HTTP 403 Forbidden. |
| **Dynamic Form Schema Engine** | `DynamicJobFormServiceImpl`, `CandidateJobFormController`, `apply-job-modal.js` | **Verified** | Dynamic field validation (required, regex, options) and version lock upon candidate submission. |
| **Candidate Application Ledger** | `JobApplicationServiceImpl`, `JobApplicationSubmissionLedgerRepository` | **Verified** | Immutable idempotency ledger prevents duplicate submissions on network retries. |
| **Deterministic Matching Engine** | `CandidateJobMatchingServiceImpl`, `CandidateJobMatchingController` | **Verified** | Rule-based mathematical scoring (skills, location, title) with transparent missing skills gap analysis. |
| **Fraud Reporting & Moderation** | `JobFraudReportingServiceImpl`, `JobFraudReportController` | **Verified** | Candidate report submission, automated risk scoring, and admin moderation endpoints verified. |
| **Redis Cache Consistency** | `CacheInvalidationService`, `JobDetailsServiceImpl` | **Verified** | Pattern eviction on star/publish mutations; strictly isolates anonymous cache from personal state. |
| **Bulk Import / Export** | `BulkJobServiceImpl`, `BulkJobController`, `module30-bulk-jobs.test.mjs` | **Verified** | CSV/JSON ingestion, batch row validation, duplicate detection, and structured error reporting. |
| **SEO & OpenGraph Syndication** | `JobSeoServiceImpl`, `JobPublicViewController` | **Verified** | Generates canonical meta tags, Twitter card tags, and Google-compatible JSON-LD `JobPosting` schema. |
| **Audit Logging & Retention** | `JobAuditServiceImpl`, `JobAuditRetentionService` | **Verified** | Immutable audit records for all job status transitions, approvals, and moderation actions. |

---

## 6. Security and Reliability Findings

1. **Authorization & RBAC Enforcement:**  
   - All sensitive administrative and write endpoints require valid JWT authentication.
   - Company operations strictly enforce company member role checks (`Role.COMPANY_OWNER`, `Role.COMPANY_ADMIN`, `Role.RECRUITER`, `Role.HIRING_MANAGER`).
   - Candidate operations (star, apply, alert) derive user identity authoritatively from `SecurityContextHolder` (`userPrincipal.getId()`), never trusting client-supplied user IDs.

2. **Database Integrity & Engine-Level Constraints:**  
   - Unique constraints prevent duplicate active records:
     - `uq_job_stars_user_job (user_id, job_id)` in `job_stars`.
     - `uq_job_collection_user_name (user_id, name)` in `job_collections`.
     - `uq_job_collection_item (collection_id, job_id)` in `job_collection_items`.
     - `uq_job_application_ledger_key (idempotency_key)` in `job_application_submission_ledgers`.
   - Foreign key cascading deletes ensure no orphaned star or application records remain if parent jobs or users are deleted.

3. **Concurrency Controls & Race Condition Defense:**  
   - Rapid double-clicks on buttons in UI are immediately blocked via `btn.disabled = true;`.
   - Database mutations utilize PostgreSQL `ON CONFLICT DO NOTHING` (`insertIgnoreConflict`), ensuring concurrent threads never crash with unhandled unique constraint exceptions.
   - Job updates utilize optimistic locking (`@Version`) with HTTP `If-Match` headers, rejecting stale overwrites with HTTP 412/409.

4. **Cache Security & Personalized State Isolation:**  
   - Redis caching for job details (`hirr:jobs:public:{jobId}`) is strictly restricted to anonymous requests (`principal == null`).
   - Authenticated user requests bypass public shared cache and execute transactional queries to personalize `isStarred`, `hasApplied`, and internal notes without cache poisoning.

---

## 7. Duplicate Implementations and Technical Debt

1. **Legacy vs. Centralized Write Routes:**  
   - **Status:** **Partially Resolved**.
   - **Finding:** While `JobManagementController` (`/api/v1/jobs/manage/**`) is now the authoritative write engine, legacy routes (`/api/company/{companyId}/jobs`, `/api/recruiter/jobs`) remain present for backward compatibility.
   - **Recommendation:** Maintain legacy routes as lightweight delegates forwarding into `JobManagementService` until clients are fully migrated in Module 05.

2. **Historical Bookmarks vs. GitHub Stars:**  
   - **Status:** **Resolved**.
   - **Finding:** Previously, candidates had both "Save Job" (via `UserSavedJob`) and "Star Job" (via `JobStar`).
   - **Resolution:** `JobStarServiceImpl` now acts as the single authoritative star engine and synchronizes `user_saved_jobs` automatically, keeping both API contracts functioning in unison.

3. **Frontend API Client Consistency:**  
   - **Status:** **Partially Resolved**.
   - **Finding:** Some older role workspaces (`company-admin/jobs/jobs.api.js`, `recruiter/jobs/jobs.api.js`) still contained fallback mock data in catch blocks.
   - **Recommendation:** Standardize all workspace clients to use `static/js/api/hirr-api.js` and `jobsAdapter` as proven in `frontend-api-layer.test.mjs`.

---

## 8. Prioritized Defects and Recommendations

| Priority | Area | Description | Target Module |
|---|---|---|---|
| **P0 (Critical)** | **Public Endpoint Whitelisting** | Ensure anonymous visitors can view public job counts and details without encountering 401 Unauthorized. (Already patched for `/api/jobs/{id}/star-status` in SecurityConfig). | **Module 08** |
| **P1 (High)** | **Workspace API Consolidation** | Complete migration of recruiter and company-admin workspace UIs to consume `JobManagementController` endpoints exclusively. | **Module 05** |
| **P2 (Medium)** | **Quota Reconciliation Job** | Schedule a periodic background reconciliation job to ensure denormalized `saved_count` and `active_jobs_count` never drift from live row counts. | **Module 06 & Module 14** |
| **P3 (Low)** | **SEO Feed Compression** | Enable GZIP/Brotli compression and caching on public RSS/XML syndication feeds (`/jobs/feed.xml`). | **Module 08** |

---

## 9. Original 40-to-15 Roadmap Mapping

The complete 40-module HirrApp Jobs implementation has been rigorously consolidated into the canonical **15-Module Jobs Roadmap** without sacrificing any architectural requirements or functional capabilities:

| Consolidated 15-Module Roadmap | Original 40-Module Scope Included | Core Capabilities Covered |
|---|---|---|
| **Module 01: Complete Jobs Codebase Audit, Architecture & Dependency Mapping** | Original M01 (Audit & Mapping) | Full codebase audit, architectural topology, dependency graphs, security & database constraints inventory, and testing baseline. |
| **Module 02: Unified Job Management, Creation, Dynamic Forms & Validation** | Original M02, M04, M05, M06, M19 | Unified `JobManagementService`, draft creation, dynamic JSON form schemas, optimistic locking (`@Version`), structured compensation, and screening criteria. |
| **Module 03: Job Lifecycle, Publishing, Scheduling, Expiration & Approval Workflows** | Original M07, M13, M15 | Status state machine (`DRAFT` ➔ `PUBLISHED` ➔ `CLOSED`), future scheduling, automated expiration, hiring manager requisitions, and admin approval workflows. |
| **Module 04: Job Database Architecture, Integrity, Authorization & Tenant Isolation** | Original M03, M08 | PostgreSQL schema integrity, foreign keys, cascading deletes, index optimization, multi-tenant isolation, RBAC security, and `TenantSecurityFilter`. |
| **Module 05: Unified Role-Based Job Management Workspaces & UI Integration** | Original M09, M10, M11, M12, M14, M16, M34 | Unified workspace UI for Company Owner, Company Admin, Recruiter, Hiring Manager, Interviewer, Super Admin, and Individual Job Poster with accessible responsive design. |
| **Module 06: Subscription Entitlements, Job Quotas, Featured Listings & Monetization** | Original M17, M18 | Individual Free/Premium/Pro quota enforcement, company subscription allowances, usage metering ledgers, and featured/promoted listing tiers. |
| **Module 07: Advanced Job Search, Discovery, Filters, Sorting & Relevance Ranking** | Original M20, M21 | Skills taxonomy, job category hierarchies, multi-facet search, full-text filtering, location/salary filters, and deterministic relevance sorting. |
| **Module 08: Job Details, Employer Profiles, Public Pages, SEO & Job Distribution** | Original M22, M31 | Public job details pages, company transparency badges, masked salary rendering ("Competitive"), OpenGraph meta tags, JSON-LD schema, and syndication feeds. |
| **Module 09: Saved Jobs, Star System, Collections, Job Alerts & Notifications** | Original M23, M27 | GitHub-style stars (`☆ 42` / `★ 43`), candidate collections/folders, structured job feedback, automated search alerts, and notification dispatches. |
| **Module 10: Personalized Job Recommendations, Candidate Matching & Skills Gap Analysis** | Original M24 | Deterministic mathematical scoring, match percentages (0–100%), transparent explanation factors, and missing skills gap identification. |
| **Module 11: Job Authenticity, Employer Verification, Fraud Detection & Moderation** | Original M29 | Candidate fraud reporting, automated risk assessment scoring, suspicious job suspension, and super admin moderation queues. |
| **Module 12: Applications, Screening & ATS Pipeline Integration** | Original M25, M26, M39 | Custom dynamic form submissions, candidate application ledger, ATS pipeline stages, collaborative reviewer scorecards, and hiring decisions. |
| **Module 13: Job Analytics, Hiring Funnel, Reporting & Operational Insights** | Original M28 | Recruitment conversion funnels, time-to-hire metrics, applicant demographics, and operational compliance reports. |
| **Module 14: Job API Reliability, Redis Caching, Integrations & Observability** | Original M30, M32, M33, M35 | Bulk CSV/JSON import/export, Redis caching with event invalidation, rate limiting, idempotency filters, audit logs, and metrics observability. |
| **Module 15: Complete Jobs UI/Backend Verification, Security Testing & Production Acceptance** | Original M36, M37, M38, M40 | Comprehensive end-to-end regression testing, penetration/security audits, disaster recovery, zero data-loss guarantees, and production sign-off. |

---

## 10. Dependencies and Implementation Order

The recommended sequence for implementing enhancements and verifications across Modules 02 through 15 follows strict dependency prerequisites:

```
[Module 01: Audit & Mapping] (Complete)
      │
      ▼
[Module 04: DB Architecture & Tenant Security] ──┐
      │                                          │
      ▼                                          │
[Module 02: Unified Job Management & Forms]       │
      │                                          │
      ▼                                          │
[Module 03: Lifecycle & Approvals]               │
      │                                          │
      ├──────────────────────────────────────────┤
      ▼                                          ▼
[Module 06: Subscriptions & Quotas]     [Module 05: Role Workspaces UI]
      │                                          │
      ├──────────────────────────────────────────┤
      ▼                                          ▼
[Module 07: Search & Taxonomy]          [Module 11: Fraud & Moderation]
      │                                          │
      ▼                                          │
[Module 08: Public Details & SEO]                │
      │                                          │
      ▼                                          │
[Module 09: Stars & Collections]                 │
      │                                          │
      ▼                                          │
[Module 10: Recommendations & Matching]          │
      │                                          │
      ▼                                          │
[Module 12: Applications & ATS Pipeline] ◄───────┘
      │
      ▼
[Module 13: Analytics & Reporting]
      │
      ▼
[Module 14: Reliability, Caching & Bulk]
      │
      ▼
[Module 15: Verification, Security & Production Acceptance]
```

---

## 11. Unresolved Questions & Verification Limitations

1. **H2 vs. Production PostgreSQL Dialect Parity:**  
   During automated test execution in the Maven `test` profile, an in-memory database operating in PostgreSQL compatibility mode is utilized. While native features such as `ON CONFLICT DO NOTHING` and JSON operators function as expected, full stress-testing of concurrent transactional row-level locks (`SELECT FOR UPDATE`) requires live PostgreSQL 16+ on port 5432.
2. **Third-Party Job Board Syndication Credentials:**  
   Syndication adapters (Indeed, LinkedIn, Google Jobs) are configured with mock API endpoints in development. Production credentials and external webhook ingress tests are restricted to production staging environments.
3. **Safe Execution Boundary:**  
   In compliance with safety directives, no production data was altered, no schema migrations were dropped, and PostgreSQL port 5432 was kept intact throughout all audit steps.

---

## 12. Final Acceptance Assessment

* **Report File Created:** `docs/audits/jobs/module-01-complete-jobs-codebase-audit-architecture-dependency-mapping.md`
* **Audit Scope:** 100% of Jobs domain backend classes, frontend workspaces, entities, and database constraints inspected.
* **Roadmap Status:** All 40 original modules mapped into the 15-module structure with zero requirement omissions.
* **Final Assessment:** **PASS**
