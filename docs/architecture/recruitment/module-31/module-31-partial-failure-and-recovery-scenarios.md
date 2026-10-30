# Module 31: Partial Failure & Recovery Scenarios

## 1. Scenario Matrix & Recovery Pathways
In distributed recruitment architectures, partial failures occur when an operation succeeds in one subsystem but fails or hangs in another. Module 31 provides deterministic recovery pathways for each failure scenario.

| Scenario ID | Failure Event | Authoritative State | Divergent / Stale State | Recovery Pathway |
| :--- | :--- | :--- | :--- | :--- |
| **PF-01** | Offer accepted; Pre-hire staging transaction rolls back or service crashes | `job_offers` is `ACCEPTED` | No `pre_hire_workflows` record exists | Forward-Recovery: `reconcileOfferAcceptance()` creates `PreHireWorkflow` in `INITIATED` status. |
| **PF-02** | Pre-hire verified & hire confirmed; Application update fails | `final_hiring_confirmations` created | `job_applications.status` remains `OFFER_ACCEPTED` | Forward-Recovery: `reconcileFinalHiringConfirmation()` forces application status to `HIRED`. |
| **PF-03** | Interview scheduled; External calendar provider times out | `interviews.status` is `SCHEDULED` | `external_calendar_events.sync_status` is `PENDING` or `FAILED` | Periodic Sweep: `reconcileInterviewCalendarSync()` resets status to `PENDING` for exponential-backoff retry. |
| **PF-04** | Interview cancelled; External calendar provider API 503s | `interviews.status` is `CANCELLED` | External calendar event remains active on Google / MSFT | Authorized Compensation: `compensateInterviewCancellation()` marks sync event `CANCELLED` and triggers cancellation dispatch. |
| **PF-05** | Onboarding Saga Step 3 fails (Application sync) | Steps 1 & 2 succeeded | Step 3 threw RuntimeException | Saga Rollback / Staging Retention: Step 2 pre-hire workflow remains flagged, preventing duplicate execution; saga status marked `FAILED`. |

---

## 2. In-Depth Recovery Execution Flows

### 2.1 Scenario PF-01: Disconnected Offer Acceptance
```
Time  Subsystem           Action / State
------------------------------------------------------------------------
T1    Candidate Portal    Submits offer acceptance
T2    Module 26           UPDATE job_offers SET status = 'ACCEPTED' (COMMITTED)
T3    Outbox Dispatcher   Network failure / Worker OOM kill
T4    Module 27           PreHireWorkflow NEVER created
...   (Time passes)
T5    Consistency Sweep   Cron triggers `reconcileOfferAcceptance(offerId)`
T6    Consistency Sweep   Detects ACCEPTED offer with no PreHireWorkflow
T7    Consistency Sweep   INSERT INTO recruitment_reconciliation_logs (status = 'DETECTED')
T8    Consistency Sweep   INSERT INTO pre_hire_workflows (status = 'INITIATED')
T9    Consistency Sweep   UPDATE recruitment_reconciliation_logs (status = 'RESOLVED')
```

### 2.2 Scenario PF-02: Stalled Application Pipeline Status
```
Time  Subsystem           Action / State
------------------------------------------------------------------------
T1    HR Manager          Issues Final Hiring Confirmation
T2    Module 27           INSERT INTO final_hiring_confirmations (COMMITTED)
T3    Event Bus           `candidate.hired` event dropped / dead-lettered
T4    Module 14           job_applications.status remains 'OFFER_ACCEPTED'
...   (Time passes)
T5    Consistency Sweep   `reconcileFinalHiringConfirmation(confirmationId)`
T6    Consistency Sweep   Detects application status != 'HIRED'
T7    Consistency Sweep   UPDATE job_applications SET status = 'HIRED'
T8    Consistency Sweep   UPDATE recruitment_reconciliation_logs (status = 'RESOLVED')
```

