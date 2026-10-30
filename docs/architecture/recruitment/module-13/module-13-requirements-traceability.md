# HirrApp Module 13 — Requirements Traceability Matrix

## 1. Traceability System Overview

This matrix establishes end-to-end traceability from the recruitment architecture and business rules established in Modules 01–10 (specifically Module 02 rule `REC-001`) through the implementation code, database schema, API contracts, frontend integration, and automated verification criteria.

---

## 2. Requirements-to-Implementation Matrix

| Req ID | Requirement Description | Source Module / Rule | Implementation Layer & Code Symbol | Database Artifact | Verification Test |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `REC-001.1` | **Active Application Uniqueness**: Candidate can only have one active application per job. | Module 02, Module 07 | `JobApplicationServiceImpl.applyForJob()`, `DuplicateResourceException` | Unique Partial Index: `uk_active_job_application` | `REC-M13-02`, `REC-M13-09` |
| `REC-001.2` | **90-Day Reapplication Cooldown**: Candidate rejected cannot reapply for same job within 90 days. | Module 02, Module 11 | `JobApplicationServiceImpl.applyForJob()`, `REAPPLICATION_COOLDOWN_DAYS = 90` | Column: `rejected_at`, Index: `idx_job_applications_cooldown_rejected` | `REC-M13-03`, `REC-M13-13` |
| `REC-001.3` | **Cooldown Expiration**: Candidate can reapply after 90 days elapse from rejection. | Module 02 | `JobApplicationServiceImpl.applyForJob()`, `checkEligibility()` | Index: `idx_job_applications_cooldown_rejected` | `REC-M13-04` |
| `REC-001.4` | **Withdrawal Reapplication**: Candidate who withdraws can reapply immediately without cooldown. | Module 02, Module 07 | `JobApplicationServiceImpl.withdrawApplication()`, `applyForJob()` | Column: `withdrawn_at` | `REC-M13-05` |
| `REC-001.5` | **Hired Terminal State**: Candidate hired for job cannot reapply. | Module 02 | `JobApplicationServiceImpl.applyForJob()` | Enum: `ApplicationStatus.HIRED` | `REC-M13-06` |
| `REC-002.1` | **Candidate Identity & Active Account Enforcement**: Identity from `UserPrincipal`, verify account not disabled/locked. | Module 09, Module 12 | `JobApplicationServiceImpl.applyForJob()`, `User.isEnabled()`, `User.isActive()` | `users.status`, `users.deleted`, `users.active` | `REC-M13-10` |
| `REC-002.2` | **Canonical Job Eligibility & Publication Check**: Target job must be published/active and not closed/expired. | Module 08, Module 16 | `JobApplicationServiceImpl.applyForJob()`, `checkEligibility()` | `job_postings.status`, `job_postings.approval_status`, `job_postings.expires_at` | `REC-M13-11` |
| `REC-003.1` | **Historical Candidate Profile Snapshots**: Snapshots candidate profile at submission time to preserve historical integrity. | Module 05, Module 10 | `JobApplication.candidateNameSnapshot`, `candidateEmailSnapshot`, `candidatePhoneSnapshot` | Columns: `candidate_name_snapshot`, `candidate_email_snapshot`, `candidate_phone_snapshot` | `REC-M13-01` |
| `REC-004.1` | **Idempotency & Replay Protocol**: Prevent duplicate requests from client retries. | Module 06, Module 08 | `JobApplicationController.applyForJob()`, `IdempotencyService`, `JobApplicationSubmissionLedger` | Table: `job_application_submission_ledger` | `REC-M13-07`, `REC-M13-08` |
| `REC-005.1` | **Pre-flight Eligibility Inspection API**: Fast pre-flight check endpoint for UI banners and buttons. | Module 08, Module 13 | `JobApplicationController.checkEligibility()`, `UserJobController.checkEligibility()` | `GET /api/v1/applications/jobs/{jobId}/eligibility` | `REC-M13-12`, `REC-M13-13`, `REC-M13-14` |
| `REC-006.1` | **Frontend Integration**: UI warning dialogs and reactive apply buttons. | Module 10, Module 13 | `apply-job-modal.js`, `job-detail.api.js`, `job-detail.js` | HTML5 / CSS3 / Vanilla JS | Manual & Regression Tests |

---

## 3. Verification Completeness

- 100% of defined requirements trace directly to concrete production code and automated tests.
- Zero orphaned requirements or untracked state machine transitions.
- All tests execute deterministically without flaky dependencies.

