# Module 31: Distributed Workflow Inventory

## 1. Inventory of Multi-Step Recruitment Workflows
This inventory catalogues the critical distributed workflows across HirrApp Modules 14 through 31, detailing their steps, participating modules, consistency boundaries, and recovery strategies.

---

### Workflow 1: Offer Acceptance to Pre-Hire Onboarding
- **Trigger:** Candidate submits formal offer acceptance via candidate portal (Module 26).
- **Participating Modules:**
  - `Module 26 (Offer Delivery & Acceptance)`: Sets `JobOffer.status = ACCEPTED`, records audit stamp.
  - `Module 29 (Transactional Outbox)`: Writes `offer.accepted` event to `outbox_events`.
  - `Module 30 (Event Processing)`: Consumes `offer.accepted` into `outbox_consumer_inbox`.
  - `Module 27 (Pre-Hire Verification)`: Initializes `PreHireWorkflow` and creates required `PreHireVerification` checklists.
- **Consistency Boundary:** Asynchronous event boundary.
- **Failure Mode:** Database crash, worker restart, or outbox dispatch failure occurring immediately after offer acceptance commits.
- **Authoritative Entity:** `JobOffer` (ACCEPTED).
- **Resolution Strategy:** Forward-Recovery Reconciliation (`reconcileOfferAcceptance`). Automated compensation (reversing acceptance) is strictly prohibited.

---

### Workflow 2: Final Hiring Confirmation to Application Pipeline Finalization
- **Trigger:** HR recruiter completes all pre-hire verifications and issues final hiring confirmation (Module 27).
- **Participating Modules:**
  - `Module 27 (Pre-Hire Verification)`: Creates `FinalHiringConfirmation` record, marks pre-hire workflow `COMPLETED`.
  - `Module 29 (Transactional Outbox)`: Emits `candidate.hired` event.
  - `Module 14 (Job Application Lifecycle)`: Updates `JobApplication.status = HIRED`.
- **Consistency Boundary:** Internal domain event boundary.
- **Failure Mode:** Network delay, unhandled exception in event listener, or dead-letter queuing of `candidate.hired`.
- **Authoritative Entity:** `FinalHiringConfirmation`.
- **Resolution Strategy:** Forward-Recovery Reconciliation (`reconcileFinalHiringConfirmation`). The application is updated to `HIRED` idempotently. Automated rollback of hiring confirmation is strictly forbidden by policy.

---

### Workflow 3: Interview Scheduling to External Calendar Synchronization
- **Trigger:** Recruiter schedules candidate interview with hiring team (Module 21).
- **Participating Modules:**
  - `Module 21 (Interview Planning & Scheduling)`: Creates `Interview` in `SCHEDULED` status.
  - `Module 22 (Calendar Synchronization)`: Creates `ExternalCalendarEvent` record with `sync_status = PENDING`, invokes Google Calendar / Outlook API.
- **Consistency Boundary:** External SaaS third-party boundary.
- **Failure Mode:** Third-party API rate limit, 503 Service Unavailable, or network timeout leaving `sync_status = FAILED` or stuck in `PENDING`.
- **Authoritative Entity:** `Interview` (SCHEDULED).
- **Resolution Strategy:** Reconciliation Sweep (`reconcileInterviewCalendarSync`). Stale pending records are reset to `PENDING` for exponential-backoff retry.
- **Cancellation Compensation:** If the interview is cancelled, compensation executes: `Interview` status set to `CANCELLED`, `ExternalCalendarEvent` status set to `CANCELLED`, and external delete/cancel API triggered.

---

### Workflow 4: Recruitment Onboarding Saga Orchestration
- **Trigger:** Recruiter initiates automated end-to-end onboarding orchestration.
- **Participating Steps:**
  1. `VerifyOfferAcceptanceStep`: Validates offer status is `ACCEPTED`.
  2. `StagePreHirePrerequisitesStep`: Ensures `PreHireWorkflow` is provisioned.
  3. `SynchronizeApplicationPipelineStep`: Synchronizes `JobApplication` to `HIRED`.
  4. `DispatchOnboardingCommunicationsStep`: Dispatches welcome notifications to candidate and hiring manager.
- **Consistency Boundary:** Multi-step saga orchestrated by `RecruitmentOnboardingSagaDefinition`.
- **Failure Mode:** Step 2, 3, or 4 fails during pipeline execution.
- **Compensation Path:** Step-specific compensation logic executed in reverse order. Irreversible steps (e.g. communications dispatched) flag manual intervention.

