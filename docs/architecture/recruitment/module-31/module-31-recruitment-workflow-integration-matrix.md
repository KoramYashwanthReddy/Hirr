# Module 31: Recruitment Workflow Integration Matrix

## 1. Cross-Module Integration Map
This matrix defines how Module 31 integrates with every upstream recruitment module across HirrApp (Modules 14 through 28).

| Upstream Module | Primary Entity / State | Downstream Dependency | Consistency Risk | Module 31 Remediation |
| :--- | :--- | :--- | :--- | :--- |
| **Module 14 (Job Applications)** | `JobApplication.status` | Candidate pipeline stages | Stale status when candidate is confirmed hired | `reconcileFinalHiringConfirmation()` forces status to `HIRED` |
| **Module 21 (Interview Planning)** | `Interview.status` | Calendar invites, interviewers | Unsynchronized external calendars; orphaned calendar bookings | `reconcileInterviewCalendarSync()` & `compensateInterviewCancellation()` |
| **Module 22 (Calendar Synchronization)** | `ExternalCalendarEvent` | Google Calendar / Outlook | Failed external sync due to rate limits or network issues | Stale events reset to `PENDING` for backoff retry |
| **Module 23 (Interview Evaluation)** | `InterviewEvaluation` | Decision scorecards | Scorecards completed without triggering decision stage | Evaluated in hiring pipeline consistency checks |
| **Module 24 (Hiring Decision)** | `HiringDecision` | Offer generation | Approved decision not transitioning to offer draft | Validated during offer lifecycle sweeps |
| **Module 25 (Offer Generation)** | `JobOffer` (DRAFT/APPROVED) | Compensation rules | Unapproved offers delivered prematurely | `RecruitmentCompensationGuard` validates offer lifecycle state |
| **Module 26 (Offer Delivery & Acceptance)** | `JobOffer` (ACCEPTED) | Pre-hire workflows | Accepted offer without active pre-hire onboarding | `reconcileOfferAcceptance()` creates `PreHireWorkflow` (Forward-Recovery) |
| **Module 27 (Pre-Hire & Confirmation)** | `FinalHiringConfirmation` | Employee records, pipeline status | Confirmed hire not reflected in application pipeline | `reconcileFinalHiringConfirmation()` updates application status |
| **Module 28 (Recruitment Communication)** | `CommunicationMessage` | Candidate & Recruiter emails | Notification failure during onboarding | Step 4 of `RecruitmentOnboardingSagaDefinition` coordinates dispatch |

---

## 2. Invariant Rules Applied Across the Matrix
1. **Never un-accept an accepted offer:** Enforced by `RecruitmentCompensationGuard.evaluateOfferCompensation()`.
2. **Never un-confirm a completed hire:** Enforced by `RecruitmentCompensationGuard.evaluateHiringConfirmationCompensation()`.
3. **Always permit interview calendar compensation:** Enforced by `RecruitmentCompensationGuard.evaluateInterviewCompensation()`.
4. **Always record audit evidence:** Every reconciliation event writes a row to `recruitment_reconciliation_logs`.

