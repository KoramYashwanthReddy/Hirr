# HirrApp Module 13 — Application Submission, Duplicate Detection & Reapplication Policy Engine

## 1. Executive Summary

Module 13 establishes the enterprise-grade application submission subsystem, duplicate detection engine, and reapplication policy framework for HirrApp. Built upon the recruitment domain foundation of Module 11 and the authenticated candidate identity architecture of Module 12, this subsystem ensures that candidates can reliably apply for published job postings, provides mathematical duplicate detection, strictly enforces the `REC-001` 90-day cooldown policy, prevents concurrency race conditions, and permanently preserves historical candidate submission snapshots.

---

## 2. Architectural Blueprint & Core Submission Flow

```mermaid
sequenceDiagram
    autonumber
    actor Candidate as Candidate (Web Browser)
    participant Gateway as API Gateway / Security Filter
    participant AppCtrl as JobApplicationController
    participant Idemp as IdempotencyService
    participant AppSvc as JobApplicationServiceImpl
    participant JobRepo as JobPostingRepository
    participant AppRepo as JobApplicationRepository
    participant LedgerRepo as JobApplicationSubmissionLedgerRepository
    participant Outbox as TransactionalOutboxService
    database PostgreSQL as PostgreSQL Database

    Candidate->>Gateway: POST /api/v1/applications/jobs/{jobId}/apply (Idempotency-Key)
    Gateway->>Gateway: Authenticate JWT -> UserPrincipal
    Gateway->>AppCtrl: applyForJob(jobId, request, idempotencyKey, userPrincipal)
    AppCtrl->>Idemp: startOrCheckOperation(key, "JOB_APPLICATION_SUBMISSION")
    alt Cached Idempotency Result Exists
        Idemp-->>AppCtrl: Cached JobApplicationResponse
        AppCtrl-->>Candidate: 201 Created (Cached Replay)
    else First-time or In-flight Request
        AppCtrl->>AppSvc: applyForJob(jobId, request, userEmail, idempotencyKey)
        AppSvc->>AppSvc: Verify Candidate Account (active, not deleted, enabled)
        AppSvc->>JobRepo: findByIdForUpdate(jobId) [Pessimistic Row Lock]
        JobRepo-->>AppSvc: JobPosting (status, approvalStatus, deadlines)
        AppSvc->>AppSvc: Validate Job Eligibility (ACTIVE/PUBLISHED, not expired)
        AppSvc->>AppRepo: findByJobIdAndUserIdOrderByCreatedAtDesc(jobId, userId)
        AppRepo-->>AppSvc: List<JobApplication>
        AppSvc->>AppSvc: Duplicate Check: Active status in (APPLIED, SCREENING, SHORTLISTED, INTERVIEW, OFFER)?
        alt Active Duplicate Exists
            AppSvc-->>AppCtrl: DuplicateResourceException (409 Conflict)
            AppCtrl-->>Candidate: 409 Conflict (Active application ID & status)
        end
        AppSvc->>AppSvc: Reapplication Check: Prior HIRED status?
        alt Prior Hired
            AppSvc-->>AppCtrl: DuplicateResourceException (409 Conflict)
            AppCtrl-->>Candidate: 409 Conflict (Candidate already hired)
        end
        AppSvc->>AppSvc: REC-001 Cooldown Check: Prior REJECTED < 90 days ago?
        alt In 90-day Cooldown
            AppSvc-->>AppCtrl: DuplicateResourceException (409 Conflict)
            AppCtrl-->>Candidate: 409 Conflict (Remaining cooldown days & eligible date)
        end
        AppSvc->>AppSvc: Snapshot Candidate Profile (Name, Email, Phone at submission time)
        AppSvc->>PostgreSQL: INSERT into job_applications (status='APPLIED', candidate snapshots)
        PostgreSQL-->>AppSvc: JobApplication id=901
        AppSvc->>PostgreSQL: INSERT into application_status_history (initial APPLIED)
        AppSvc->>PostgreSQL: UPDATE job_postings SET applications_count = applications_count + 1
        AppSvc->>LedgerRepo: INSERT into job_application_submission_ledger
        AppSvc->>Outbox: publish("job_application.submitted", savedApplication)
        AppSvc-->>AppCtrl: JobApplicationResponse
        AppCtrl->>Idemp: completeOperation(key, response, 201)
        AppCtrl-->>Candidate: 201 Created (JobApplicationResponse)
    end
```

---

## 3. Subsystem Components & Responsibilities

### 3.1 Candidate Identity Verification
- All submissions resolve authenticated identity strictly from the Spring Security `UserPrincipal`.
- Candidate accounts must satisfy:
  - `user.isEnabled() == true`
  - `user.isActive() == true`
  - `user.isDeleted() == false`
  - `user.getStatus() in ('ACTIVE', 'APPROVED')`
- Suspended, inactive, or locked accounts are immediately rejected with HTTP 400 Bad Request before database locks or candidate queries are initiated.

### 3.2 Canonical Job Eligibility Verification
Before permitting application creation, the target job posting must pass strict publication checks:
- Job exists in `job_postings`.
- Status is explicitly `ACTIVE` or `PUBLISHED`.
- Status is not `DELETED`, `SUSPENDED`, `CLOSED`, `DRAFT`, or `ARCHIVED`.
- If `approvalStatus` is present, it must equal `APPROVED`.
- `expiresAt` timestamp must not be in the past (`expiresAt.isBefore(now)`).
- `scheduledPublishAt` timestamp must not be in the future (`scheduledPublishAt.isAfter(now)`).
- If application deadline is specified as a standard date, it must not be past.

### 3.3 Server-Side Validation & Privilege Protection
- Prevents mass assignment attacks: Candidates cannot supply privileged recruitment attributes such as:
  - `status` (always initialized to `ApplicationStatus.APPLIED`)
  - `companyId` (derived from canonical `JobPosting`)
  - `salary` (for external job logging only; job applications derive company position)
  - `assignedRecruiterId` (managed by recruitment pipeline in Module 15)
  - `evaluations` / `aiFitScore` / `notes` internal recruiter fields
- Resume document ownership validation: When `resumeDocumentId` is passed, it is strictly validated against `user_documents` verifying `userId == authenticatedUserId` and `active == true`.
- If a job specifies `requireResume == true`, submission is blocked unless a valid resume is provided or primary resume exists.

---

## 4. Concurrency & Idempotency Safeguards

1. **Pessimistic Job Row Locking (`findByIdForUpdate`)**:
   Submissions for the same job listing serialize row acquisition while applications for different jobs execute independently in parallel.
2. **Database Partial Unique Constraint (`uk_active_job_application`)**:
   ```sql
   CREATE UNIQUE INDEX IF NOT EXISTS uk_active_job_application 
       ON job_applications (job_id, user_id) 
       WHERE status NOT IN ('REJECTED', 'WITHDRAWN', 'HIRED', 'ARCHIVED') 
         AND job_id IS NOT NULL 
         AND user_id IS NOT NULL;
   ```
   Even in distributed multi-node race conditions where simultaneous HTTP requests arrive at identical microseconds, PostgreSQL guarantees that only one active application can ever be committed.
3. **Graceful Constraint Collision Translation**:
   Spring's `DataIntegrityViolationException` is caught during repository flush and translated into `DuplicateResourceException` (HTTP 409 Conflict), preventing raw SQL error leakage.
4. **Idempotent Replay Protocol**:
   The `Idempotency-Key` header is tracked through `JobApplicationSubmissionLedger` and `IdempotencyService`.
   - Identical key + identical payload: Returns previously created `JobApplicationResponse` (HTTP 201/200) without incrementing job counts or writing duplicate records.
   - Identical key + modified payload: Rejection with `IdempotencyConflictException` (HTTP 409 Conflict).

---

## 5. Historical Application Snapshotting

To comply with enterprise recruitment audit and data governance requirements, candidate profile information is snapshotted onto the application at the exact instant of submission:
- `candidate_name_snapshot`: Full legal candidate name at submission.
- `candidate_email_snapshot`: Authenticated contact email at submission.
- `candidate_phone_snapshot`: Candidate contact telephone at submission.
- `form_answers_json`: Immutable JSON snapshot of candidate answers to the published dynamic job form schema.
- `resume_document_id`: Immutable reference to the candidate's uploaded resume asset version.

Subsequent updates to candidate profiles in `users` or `candidate_profiles` do not alter historical applications, ensuring recruitment audit trails remain tamper-proof.

