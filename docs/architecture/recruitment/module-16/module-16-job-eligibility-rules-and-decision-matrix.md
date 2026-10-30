# Module 16 — Job Eligibility Rules & Decision Matrix

## 1. Engine Design

The `JobEligibilityEngine` (`com.hyrrapp.modules.jobs.eligibility.impl.JobEligibilityEngineImpl`) executes an ordered decision matrix evaluating candidate eligibility to apply for a target job posting.

Eligibility evaluation occurs at two critical junctures:
1. **Pre-flight Evaluation**: Triggered by candidate UI prior to rendering the application submission form (`GET /api/v1/applications/jobs/{jobId}/eligibility`).
2. **Authoritative Submission Evaluation**: Executed server-side inside `JobApplicationServiceImpl.applyForJob` within the application persistence transaction to eliminate race conditions.

---

## 2. Eligibility Decision Matrix

The engine evaluates rules in strict sequence. If any rule fails, the candidate is marked as ineligible, and specific failure reason codes and localized messages are populated.

| Evaluation Order | Rule Category | Condition Evaluated | Failure Reason Code | Resulting State |
|:---:|:---|:---|:---|:---|
| 1 | Candidate Account | Candidate user is null, disabled, suspended, or missing `ROLE_CANDIDATE` | `ACCOUNT_INACTIVE` | Ineligible |
| 2 | Job Existence | Job posting ID does not exist in canonical `jobs` table | `JOB_NOT_FOUND` | Ineligible (HTTP 404 in API) |
| 3 | Job Lifecycle | `status` is not `ACTIVE` and not `PUBLISHED` (e.g. `DRAFT`, `ARCHIVED`, `CLOSED`, `PAUSED`) | `JOB_NOT_ACTIVE`, `JOB_CLOSED`, `JOB_PAUSED` | Ineligible |
| 4 | Approval Status | `approvalStatus` is present and equals `PENDING` or `REJECTED` | `JOB_NOT_APPROVED` | Ineligible |
| 5 | Publication Window | `scheduledPublishAt` is in the future (`> LocalDateTime.now()`) | `JOB_NOT_YET_PUBLISHED` | Ineligible |
| 6 | Job Expiration | `expiresAt` is present and in the past (`< LocalDateTime.now()`) | `JOB_EXPIRED` | Ineligible |
| 7 | Application Deadline | `applicationDeadline` is present and in the past (`< LocalDateTime.now()`) | `APPLICATION_DEADLINE_PASSED` | Ineligible |
| 8 | Active Applications | Candidate has an active, non-terminal application for this job | `DUPLICATE_APPLICATION_EXISTS` | Ineligible |
| 9 | Reapplication Cooldown | Candidate was previously rejected and < 90 days have elapsed (REC-001) | `REAPPLICATION_COOLDOWN_ACTIVE` | Ineligible (cooldown days remaining returned) |
| 10 | Dynamic Form Requirement | Job mandates a dynamic form but published form version is inactive or missing | `DYNAMIC_FORM_UNAVAILABLE` | Ineligible |

---

## 3. Resume and Requirements Metadata

When a candidate is eligible, the response provides explicit requirements metadata to guide the frontend client:

```json
{
  "eligible": true,
  "reason": "Candidate is eligible to apply for this job posting",
  "reasonCodes": [],
  "messages": [],
  "checkedAt": "2026-10-29T03:12:00",
  "requirements": {
    "requireResume": true,
    "hasDynamicForm": true,
    "formVersionId": 105
  },
  "hasDynamicForm": true,
  "formVersionId": 105
}
```

If `requireResume` is `true`, the application submission engine strictly verifies that the submission payload contains either `resumeId` or an uploaded resume file before allowing persistence.

---

## 4. Cooldown Period Specifications (REC-001)

- In accordance with enterprise recruitment standard REC-001, candidates rejected for a specific job posting are subject to a **90-day cooldown period** from the terminal rejection timestamp (`updated_at`).
- During this window:
  - `evaluateEligibility` returns `eligible = false`.
  - `reasonCodes` includes `REAPPLICATION_COOLDOWN_ACTIVE`.
  - The message explicitly communicates: *"A 90-day cooldown period applies to reapplications. You may reapply in X days."*
  - The submission endpoint rejects any forced attempts with `ApplicationDuplicateException` (HTTP 409).

