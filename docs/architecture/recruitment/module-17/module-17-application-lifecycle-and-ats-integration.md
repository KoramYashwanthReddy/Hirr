# Module 17 — Application Lifecycle & ATS Integration

## 1. Lifecycle Decoupling & Module 14 Authority

A fundamental architectural mandate of HirrApp is that **Module 14 (`ApplicationLifecycleEngine`) remains the sole authority for application status changes**.

Module 17 never mutates `application.status` using ad-hoc JPA repository updates or direct SQL queries. Instead:
- Screening produces an independent evaluation record (`ApplicationScreeningAssessment`, `CandidateScreeningEvaluationResultDto`).
- When an assessment reaches completion with a recommendation requiring lifecycle progression (e.g. `SHORTLIST` or `REJECT`), `ScreeningWorkflowServiceImpl` constructs an `ApplicationTransitionCommand` and dispatches it to `ApplicationLifecycleEngine.executeTransition(...)`:

```java
ApplicationTransitionCommand cmd = ApplicationTransitionCommand.builder()
        .applicationId(application.getId())
        .targetStatus(targetStatus) // SHORTLISTED or REJECTED
        .actorEmail(user.getEmail())
        .actorRole(user.getRole() != null ? user.getRole().name() : "RECRUITER")
        .reason("Screening assessment completed: " + recommendation + " with score " + score + "%")
        .expectedVersion(application.getVersion())
        .build();
lifecycleEngine.executeTransition(cmd);
```

### 1.1 Transition Precondition Verification
By routing through `ApplicationLifecycleEngine`:
- Invariant state transition matrix checks are strictly applied.
- Optimistic locking checks (`expectedVersion`) prevent concurrent overwrite collisions.
- Durable lifecycle audit history (`ApplicationStatusHistory`) is appended atomically.
- Domain events (`ApplicationStatusChangedEvent`) are published reliably.

---

## 2. Module 15 ATS Workspace Integration

Module 17 enriches the Applicant Tracking System (ATS) workspace so authorized recruiters and hiring managers can monitor qualification status across their candidate pipeline.

### 2.1 Enriched Application Summary (`JobApplicationResponse`)
The canonical `JobApplicationResponse` payload surfaces screening attributes:
- `screeningStatus`: Current assessment status (`NOT_STARTED`, `IN_PROGRESS`, `NEEDS_REVIEW`, `COMPLETED`, `ESCALATED`).
- `screeningScore`: Authoritative percentage score computed by the rules engine.
- `isQualified`: Boolean flag indicating whether all mandatory criteria and passing thresholds were achieved.
- `screeningRecommendation`: Reviewer recommendation (`SHORTLIST`, `REJECT`, `NEEDS_MORE_INFO`, `ESCALATE`).

### 2.2 Screening Queue (`GET /api/recruitment/screening/queue`)
Dedicated recruiter queue allowing recruiters to:
- Filter applications by screening assessment status (`IN_PROGRESS`, `NEEDS_REVIEW`, `COMPLETED`).
- Filter by assigned reviewer ID.
- Paginate and sort applications chronologically.
- View pending second-review requests.

