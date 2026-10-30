# Module 31: Reconciliation & Unknown-Outcome Handling

## 1. The Challenge of Unknown Outcomes
In distributed architectures, the most perilous failure state is an **unknown outcome**:
- A network socket times out while awaiting an HTTP 200 response from Google Calendar. Did the calendar event get created or not?
- A database worker connection terminates abruptly while committing a pre-hire initiation transaction. Did the commit land?

Module 31 implements robust reconciliation logic designed to handle unknown outcomes without producing duplicate side-effects.

---

## 2. Unknown-Outcome Resolution Protocol

```
+-----------------------------------------------------------------------------------+
| 1. Query Authoritative State (PostgreSQL)                                         |
|    - Retrieve JobOffer, FinalHiringConfirmation, or Interview                     |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| 2. Inspect Downstream / Target System State                                       |
|    - Does a PreHireWorkflow exist for this candidate & offer?                     |
|    - Does the JobApplication reflect status = 'HIRED'?                            |
|    - Does an ExternalCalendarEvent exist with a valid external_event_id?          |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| 3. Evaluate Discrepancy                                                           |
|    - IF Target matches Authoritative -> No Action (Idempotent Early Return)       |
|    - IF Target is Absent -> Execute Forward Recovery                              |
|    - IF Target is Stale / Failed -> Reset for Retry or Trigger Compensation       |
+-----------------------------------------------------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
| 4. Record Audit Log in recruitment_reconciliation_logs                            |
+-----------------------------------------------------------------------------------+
```

---

## 3. Concrete Unknown-Outcome Handling Examples

### 3.1 External Calendar Duplicate Prevention
When reconciling an interview whose calendar sync timed out:
1. Module 31 checks if an `ExternalCalendarEvent` record exists with an `external_event_id`.
2. If `external_event_id` is present, the remote system did create the event; the status is updated to `SYNCED`.
3. If `external_event_id` is null and status is `FAILED` or `PENDING`, the reconciliation service resets `syncStatus` to `PENDING` with an updated timestamp, allowing the calendar adapter to query the remote calendar by idempotency key (Interview UUID) before issuing a create call.

### 3.2 Pre-Hire Workflow Deduplication
When reconciling an offer:
1. `preHireWorkflowRepository.findByJobApplicationId(applicationId)` is queried.
2. If a workflow already exists, no new workflow is created.
3. If no workflow exists, a new `PreHireWorkflow` is instantiated with initial status `INITIATED`, ensuring only one active pre-hire record exists per job application.

