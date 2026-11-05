# Job Authenticity & Moderation Workflow

## 1. Automated Job Risk Assessment Pipeline

Whenever a job is created, published, or re-evaluated, `JobRiskAssessmentService` runs deterministic evaluation rules against the job context:

```
[Job Creation / Update] 
        |
        v
[JobRiskAssessmentService.assessJobRisk]
        |
        +---> UpfrontFeePaymentRule (+50 points, HIGH)
        +---> SuspiciousContactBypassRule (+30 points, MEDIUM)
        +---> SensitiveCandidateDataRule (+40 points, HIGH)
        +---> CompensationAnomalyRule (+25 points, MEDIUM)
        +---> DiscriminatoryContentRule (+35 points, HIGH)
        +---> DuplicatePostingSpamRule (+20 points, MEDIUM)
        +---> UnverifiedEmployerRule (+25 points, MEDIUM)
        |
        v
Total Score & Risk Level Calculated:
  - 0-24:   LOW
  - 25-49:  MEDIUM
  - 50-74:  HIGH (requires_review = true)
  - 75-100: CRITICAL (requires_review = true)
        |
        v
Saved to `job_risk_assessments`
```

---

## 2. Human Moderation & Override Workflow

To prevent false positives and algorithmic lockouts, authorized human moderators can override automated assessments via `AdminModerationController`:

1. **Moderation Decisions (`POST /api/v1/admin/moderation/jobs/{jobId}/decision`)**:
   - `ALLOW_PUBLICATION`: Clears pending review, overrides risk assessment with documented reason, sets `approvalStatus = "APPROVED"` and `status = "ACTIVE"`.
   - `REQUIRE_VERIFICATION`: Flags job, sets `status = "PAUSED"`, demands employer submit verification.
   - `PAUSE_LISTING`: Temporarily pauses listing while investigation is pending.
   - `REJECT_LISTING`: Rejects listing permanently due to severe policy violation.
   - `REMOVE_LISTING`: Closes listing with policy breach close reason.
   - `RESTORE_LISTING`: Re-activates a paused listing.
   - `ESCALATE`: Routes to Super Admin Platform Operations team.

2. **Override Immutability**:
   Once an authorized moderator provides a human override on a job assessment, subsequent automated re-runs preserve the human decision and log:
   `"Job id={id} has existing authorized human override by {actor}. Preserving override."`

