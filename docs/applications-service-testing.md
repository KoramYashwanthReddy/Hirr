# Module 44: Applications Service Extraction & Lifecycle Test Runbook

This document details the automated verification suites for Module 44:

## 1. Applications Service Tests (`hyrrapp-applications-service`)
- **Suite**: `com.hyrrapp.applications.Module44ApplicationsServiceIntegrationTest`
- **Execution Command**:
  ```powershell
  .\mvnw.cmd test -f services/pom.xml -pl hyrrapp-applications-service
  ```
- **Scope**:
  - `testArchitectureSafety_ZeroAccessToPort5432`: Verifies zero network connections to PostgreSQL 5432.
  - `testSubmitApplication_Success`: Valid submission with form answers, resume ID, creates `JobApplication`, `ApplicationStatusHistory`, and ledger record.
  - `testSubmitApplication_DuplicateActiveSubmission_Rejected`: Re-submitting for same job when an active application exists throws `BadRequestException` (400).
  - `testSubmitApplication_WithdrawnOrRejectedCanReapply`: Re-submitting after previous application is WITHDRAWN or REJECTED succeeds.
  - `testSubmitApplication_IdempotencyReplay_SamePayload`: Replaying submission with same `Idempotency-Key` returns original application response without creating duplicate rows.
  - `testSubmitApplication_IdempotencyConflict_DifferentPayload`: Replaying submission with same `Idempotency-Key` but different payload throws `IdempotencyConflictException` (409).
  - `testSubmitApplication_InactiveJob_Rejected`: Submitting for a job in DRAFT, PAUSED, CLOSED throws `BadRequestException`.
  - `testSubmitApplication_PassedDeadline_Rejected`: Submitting after deadline has passed throws `BadRequestException`.
  - `testSubmitApplication_ResumeRequired_MissingResume_Rejected`: If job requires resume and none provided, throws 400.
  - `testCandidate_WithdrawApplication_Success`: Candidate successfully withdraws application; status set to `WITHDRAWN`, `withdrawnAt` recorded.
  - `testCandidate_WithdrawAlreadyWithdrawnOrRejected_Rejected`: Withdrawing already withdrawn or rejected application throws 400.
  - `testRecruiter_ValidStatusTransitions`: Valid recruiter transitions (`APPLIED` -> `SCREENING` -> `SHORTLISTED` -> `INTERVIEW` -> `OFFER` -> `HIRED`) succeed and record status history.
  - `testRecruiter_InvalidStatusTransition_Rejected`: Illegal transition (e.g., `APPLIED` -> `HIRED` or `HIRED` -> `SCREENING`) is rejected with 400.
  - `testTenantIsolation_RecruiterCannotModifyOtherCompanyApplication`: Recruiter from Company 10 attempting to view or modify an application belonging to Company 20 receives HTTP 403 Forbidden.
  - `testInternalS2S_Contracts`: Internal endpoints return expected counts, applied statuses, and summaries.

## 2. Microservices Reactor Verification
- **Execution Command**:
  ```powershell
  .\mvnw.cmd test -f services/pom.xml
  ```
- **Results**: 16 modules, all tests PASS.

## 3. Monolith Regression Verification
- **Execution Command**:
  ```powershell
  .\mvnw.cmd test -Dtest=JobApplicationLifecycleIntegrationTest
  ```
- **Results**: 20/20 PASS.
