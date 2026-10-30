# Module 16 — Job Posting, Job Eligibility & Application Integration

## Executive Summary

Module 16 establishes the production-grade integration between HirrApp's canonical job posting management domain (`com.hyrrapp.modules.jobs` and `com.hyrrapp.modules.superadmin.entity.JobPosting`) and the candidate application ingestion engine (`com.hyrrapp.modules.application`). Prior to this module, job eligibility rules were fragmented across application submission endpoints, and jobs lacked centralized pre-flight verification covering lifecycle states, publication windows, cooldown enforcement, and dynamic custom form requirements.

Module 16 introduces the authoritative `JobEligibilityEngine` (`com.hyrrapp.modules.jobs.eligibility.JobEligibilityEngine` and its implementation `JobEligibilityEngineImpl`), unifying pre-submission eligibility evaluation and server-side submission-time re-validation to eliminate Time-of-Check to Time-of-Use (TOCTOU) race conditions.

---

## Architectural Objectives

1. **Single Canonical Job Domain**:
   - Sole authoritative entity: `JobPosting` (`jobs` table).
   - Elimination of competing job schemas, duplicate models, or shadow persistence layers.
2. **Centralized Job Eligibility Engine**:
   - Comprehensive rule evaluation prior to application submission.
   - Authoritative enforcement of 10 distinct rule domains:
     - Candidate account status and active role verification
     - Job existence and active status
     - Lifecycle state validation (`ACTIVE` or `PUBLISHED`)
     - Approval status validation (`APPROVED` or empty)
     - Scheduled publication window (prevent applying to future-scheduled jobs)
     - Expiration date enforcement (`expiresAt`)
     - Application deadline enforcement (`applicationDeadline`)
     - Duplicate application and 90-day reapplication cooldown enforcement (REC-001)
     - Mandatory resume requirement (`requireResume`)
     - Dynamic custom job application form requirement and version matching
3. **TOCTOU Attack & Race Condition Mitigation**:
   - Authoritative re-validation inside `JobApplicationServiceImpl.applyForJob` before application record creation.
   - Any state change between UI form load and submission immediately halts execution with appropriate exception (`ApplicationDuplicateException` or `IllegalStateException`).
4. **Dynamic Application Form Integration**:
   - Seamless integration with `DynamicJobFormService` (`com.hyrrapp.modules.jobs.form`).
   - Pre-submission eligibility payload provides form schema status (`hasDynamicForm`, `formVersionId`).
   - Server-side submission validates required dynamic form answers prior to completing application persistence.
5. **Multi-Tenant Security & Tenant Isolation**:
   - Public candidate views strictly isolate active, approved, and currently published jobs via `JobPostingRepository.findPublicJobById(id)`.
   - Employer and recruiter administration endpoints enforce company-level data isolation via authenticated `User.getCompanyId()`.

---

## Core Components Implemented

| Component | Package / Path | Responsibility |
|:---|:---|:---|
| `JobEligibilityEngine` | `com.hyrrapp.modules.jobs.eligibility` | Core interface for pre-flight and submission eligibility evaluation. |
| `JobEligibilityEngineImpl` | `com.hyrrapp.modules.jobs.eligibility.impl` | Production implementation executing rule checks across jobs, users, applications, and dynamic forms. |
| `ApplicationEligibilityResponse` | `com.hyrrapp.modules.application.dto` | Enhanced contract carrying `eligible`, `reason`, `reasonCodes`, `messages`, `checkedAt`, `requirements`, `hasDynamicForm`, `formVersionId`. |
| `JobApplicationServiceImpl` | `com.hyrrapp.modules.application.service.impl` | Integration hub connecting candidate application workflow to `JobEligibilityEngine`. |
| `apply-job-modal.js` | `src/main/resources/static/app/user/job-detail/apply-job-modal/` | Frontend candidate UI integrating pre-flight check, dynamic form render, and submission. |

---

## Verification Summary

All unit tests and regression test suites pass with 0 errors and 0 failures:
- `JobEligibilityAndApplicationIntegrationTest` (14/14 tests passed)
- `AtsAndRecruitmentPipelineManagementTest` (Module 15 regression passed)
- `ApplicationLifecycleAndStateTransitionTest` (Module 14 regression passed)
- `ApplicationSubmissionAndDuplicatePolicyTest` (Module 13 regression passed)
- `ApplicationPipelineServiceTest` (Regression passed)

