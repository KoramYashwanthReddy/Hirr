# HirrApp Module 13 — Reapplication Policy Implementation Report (`REC-001`)

## 1. Requirement & Business Rule Overview

Under HirrApp's approved enterprise recruitment specification (`REC-001`), the candidate reapplication lifecycle is governed by strict, deterministic business rules:

| Application State | Reapplication Rule | HTTP Status | Business Rationale |
| :--- | :--- | :--- | :--- |
| **Active Application** (`APPLIED`, `SCREENING`, `SHORTLISTED`, `INTERVIEW`, `OFFER`) | **Disallowed** | `409 Conflict` | Prevents redundant applicant clutter and pipeline confusion while candidate is actively being evaluated. |
| **Prior Rejection** (`REJECTED`) within 90 days | **Disallowed (Cooldown Active)** | `409 Conflict` | 90-day cooldown policy prevents spamming and allows candidates sufficient time to acquire new skills before reassessment. |
| **Prior Rejection** (`REJECTED`) after 90 days | **Allowed** | `201 Created` | Candidate is eligible for fresh consideration once the 90-day cooldown window expires. |
| **Prior Withdrawal** (`WITHDRAWN`) | **Allowed Immediately** | `201 Created` | Candidate voluntarily withdrew and is permitted to reapply without cooldown penalty. |
| **Prior Hire** (`HIRED`) | **Disallowed** | `409 Conflict` | Candidate has already been hired for this requisition. |

---

## 2. Reapplication State Machine & Transition Logic

```mermaid
stateDiagram-v2
    [*] --> SUBMISSION_EVALUATION

    state SUBMISSION_EVALUATION {
        [*] --> CheckAccount
        CheckAccount --> CheckJobEligibility: Account Active
        CheckJobEligibility --> CheckExistingApplications: Job Open & Approved
        
        CheckExistingApplications --> ActiveApplicationConflict: Status in APPLIED, SCREENING, SHORTLISTED, INTERVIEW, OFFER
        CheckExistingApplications --> HiredConflict: Prior status == HIRED
        CheckExistingApplications --> CheckCooldown: Prior status == REJECTED
        CheckExistingApplications --> Permitted: Prior status == WITHDRAWN or No prior applications

        CheckCooldown --> CooldownActiveConflict: Days since rejection < 90
        CheckCooldown --> Permitted: Days since rejection >= 90
    }

    ActiveApplicationConflict --> HTTP_409_Conflict: Throw DuplicateResourceException
    HiredConflict --> HTTP_409_Conflict: Throw DuplicateResourceException
    CooldownActiveConflict --> HTTP_409_Conflict: Throw DuplicateResourceException (Remaining days detailed)
    Permitted --> HTTP_201_Created: Snapshot & Commit Application
```

---

## 3. Detailed Cooldown Duration & Expiration Computation

### 3.1 Rejection Timestamp Sourcing
To ensure precision, the rejection timestamp is retrieved using an authoritative multi-tiered resolution:
1. Primary: `jobApplication.getRejectedAt()` (populated at instant of rejection by recruiter/admin).
2. Secondary fallback: `jobApplication.getUpdatedAt()`.
3. Tertiary fallback: `jobApplication.getCreatedAt()`.

### 3.2 Mathematical Formula for Cooldown Expiration
```java
LocalDate rejectionDate = rejectionTimestamp.toLocalDate();
LocalDate eligibleDate = rejectionDate.plusDays(REAPPLICATION_COOLDOWN_DAYS); // 90 days
LocalDate today = LocalDate.now();

if (today.isBefore(eligibleDate)) {
    long remainingDays = ChronoUnit.DAYS.between(today, eligibleDate);
    throw new DuplicateResourceException(
        "Reapplication policy: You cannot reapply for this job until the 90-day cooldown period expires. " +
        "You may reapply on " + eligibleDate + " (" + remainingDays + " day" + (remainingDays == 1 ? "" : "s") + " remaining)."
    );
}
```

### 3.3 Verification Evidence
- **Scenario A**: Rejection 30 days ago:
  - `90 - 30 = 60` days remaining.
  - Returns `HTTP 409 Conflict`: *"Reapplication policy: You cannot reapply for this job until the 90-day cooldown period expires. You may reapply on 2026-12-28 (60 days remaining)."*
- **Scenario B**: Rejection 95 days ago:
  - `95 > 90`: Cooldown expired.
  - Successfully creates new application in `APPLIED` status with ID `902`.
- **Scenario C**: Candidate withdrew 2 days ago:
  - Withdrawal carries no penalty.
  - Successfully creates new application in `APPLIED` status with ID `903`.

---

## 4. Reapplication Pre-Check API (`checkEligibility`)

To prevent candidates from filling out entire application forms only to be rejected at submission time, Module 13 exposes a high-performance pre-check endpoint:

```http
GET /api/v1/applications/jobs/{jobId}/eligibility
```

### Response Payload Structure
```json
{
  "success": true,
  "message": "Application eligibility retrieved successfully",
  "data": {
    "jobId": 501,
    "eligible": false,
    "reason": "Reapplication policy: You cannot reapply until the 90-day cooldown period expires. You may reapply on 2026-12-13 (45 days remaining).",
    "canReapply": false,
    "hasActiveApplication": false,
    "existingApplicationId": 777,
    "existingApplicationStatus": "REJECTED",
    "cooldownActive": true,
    "cooldownRemainingDays": 45,
    "cooldownExpiresAt": "2026-12-13",
    "requireResume": true,
    "candidateHasResume": true,
    "candidatePrimaryResumeId": 301
  }
}
```

This API enables modern, reactive frontend banners on job detail cards, directly matching LinkedIn and Naukri user experience expectations.

