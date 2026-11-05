# Module 13: Business Change Source Audit

## 1. Executive Summary
This audit inspects the authoritative business transaction boundaries across the HirrApp repository to identify operations that modify searchable representations. It defines the explicit inventory of search-relevant business mutations that must be captured transactionally in the PostgreSQL outbox.

## 2. Change Source Matrix

| Business Operation | Authoritative Service & Method | Source Aggregate | Search Index Affected | In Scope? | Event Action | Tenant Identity Source | Privacy & Visibility Rules |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Job Posting Created** | `hyrrapp-jobs-service` `JobServiceImpl.createJob` | `JobPosting` | `JOB` (Module 08) | **YES** | `CREATED` | `job.getCompanyId()` | Draft by default (`COMPANY_INTERNAL`); if `publishImmediately=true` -> `PUBLIC`. |
| **Job Details Updated** | `hyrrapp-jobs-service` `JobServiceImpl.updateJob` | `JobPosting` | `JOB` (Module 08) | **YES** | `UPDATED` | `job.getCompanyId()` | Inherits current job publication visibility. Search attributes updated. |
| **Job Status Transition** | `hyrrapp-jobs-service` `JobServiceImpl.transitionJobStatus` | `JobPosting` | `JOB` (Module 08) | **YES** | `STATUS_CHANGED` | `job.getCompanyId()` | `PUBLISHED`/`ACTIVE` -> `PUBLIC`; `PAUSED`/`CLOSED` -> `COMPANY_INTERNAL`. |
| **Job Archived / Deleted**| `hyrrapp-jobs-service` `JobServiceImpl.archiveJob` | `JobPosting` | `JOB` (Module 08) | **YES** | `DELETED` | `job.getCompanyId()` | Tombstone event; removes record from public and internal discovery. |
| **Candidate Profile Saved** | `hyrrapp-profile-service` / Core Profile Service | `CandidateProfile` | `CANDIDATE` (Module 07) | Deferred (M14 ingestion target) | `UPDATED` | Global / null (user identity) | `searchable=true && publicProfile=true` -> `PUBLIC`; else private. |
| **Company Details Changed**| `hyrrapp-company-service` / Core Company Service | `Company` | `COMPANY` (Module 09) | Deferred (M14 ingestion target) | `UPDATED` | `company.getId()` | Verified -> `PUBLIC`; unverified -> `COMPANY_INTERNAL`. |
| **Document Upload/Verification**| `hyrrapp-core-backend` / Document Service | `RecruitmentDocument` | `DOCUMENT` (Module 10) | Deferred (M14 ingestion target) | `STATUS_CHANGED` | `document.getCompanyId()` | Verified public -> `PUBLIC`; internal -> `COMPANY_INTERNAL`. |
| **Job View Count Increment** | `JobServiceImpl.getPublicJobById` | `JobPosting` | None | **EXCLUDED** | None | N/A | High-frequency metric; excluded to avoid outbox flood. |
| **Applicant Count Increment**| `JobServiceImpl.incrementApplicationCount` | `JobPosting` | None | **EXCLUDED** | None | N/A | High-frequency metric; synchronized periodically or on status change. |

## 3. Transaction Boundary Verification
In `hyrrapp-jobs-service`, `JobServiceImpl` methods (`createJob`, `updateJob`, `transitionJobStatus`, `publishJob`, `pauseJob`, `closeJob`, `archiveJob`) are annotated with `@Transactional`.
* Database mutations to `job_postings` execute within this boundary.
* By calling `JobSearchOutboxService.recordJobEvent(...)` within the same method, the outbox record is persisted via the same Hibernate session and JDBC connection.
* If any step fails, the entire transaction rolls back, guaranteeing zero orphaned outbox events and zero unrecorded business mutations.

