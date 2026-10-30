# Distributed Consistency and Compensation Report

## 1. Overview

HirrApp coordinates multi-step recruitment workflows that span multiple aggregate boundaries using the **Saga Pattern** (`DefaultSagaCoordinator`) and automated reconciliation sweeps (`RecruitmentDistributedConsistencyService`).

---

## 2. Recruitment Onboarding Saga Workflow

The primary recruitment saga is defined in `RecruitmentOnboardingSagaDefinition` (`RECRUITMENT_ONBOARDING_SAGA`), coordinating the transition from Job Offer Acceptance to Pre-Hire Employee Staging:

```
[Step 1: VerifyOfferAcceptance] (Non-compensatable read query)
       │
       ▼ (Success)
[Step 2: StagePreHirePrerequisites] (Compensatable: creates PreHireWorkflow)
       │
       ▼ (Success)
[Step 3: SynchronizeApplicationPipeline] (Compensatable: advances Application status)
       │
       ▼ (Success)
[Step 4: DispatchOnboardingCommunications] (Pivot/Irreversible step: sends welcome packet)
```

---

## 3. Compensation Behavior on Step Failure

| Workflow Step | Action Executed | Injected Failure | Existing Recovery / Compensation | Expected Final State | Verification Evidence |
| :--- | :--- | :--- | :--- | :--- | :---: |
| **Step 1: Verify Offer** | Check offer status = `ACCEPTED` | Offer not found or in `DRAFT` | Abort workflow immediately; no compensation needed | Saga status `FAILED`; no entities created | `test19_RecruitmentOnboardingSagaCompensationOnFailure()` |
| **Step 2: Stage Pre-Hire** | Create `PreHireWorkflow` in `INITIATED` | Database error during insertion | Step retried up to 3 times; if unrecoverable, abort | Saga status `FAILED`; offer remains untouched | `test19_RecruitmentOnboardingSagaCompensationOnFailure()` |
| **Step 3: Sync Pipeline** | Update `JobApplication` status | Non-existent application ID / lock conflict | Reverse compensation triggered: Step 2 pre-hire workflow is updated to `CANCELLED` | Pre-Hire workflow `CANCELLED`; Saga status `COMPENSATED` | `test19_RecruitmentOnboardingSagaCompensationOnFailure()` |
| **Compensation Step Fails**| Step 2 compensation encounters error | Cancellation update fails | Saga marked `FAILED_COMPENSATION` or `MANUAL_INTERVENTION_REQUIRED`; reconciliation log created | Discrepancy logged for operator sweep | `test20_SagaTerminalCompensationFailureLogged()` |

---

## 4. Multi-Workflow Automated Reconciliation Sweeps

In addition to real-time Saga coordination, `RecruitmentDistributedConsistencyService` executes periodic automated reconciliation sweeps across three mission-critical recruitment workflows:
1. **Offer Acceptance $\to$ Onboarding Reconciliation**: Identifies accepted offers lacking an active pre-hire workflow.
2. **Final Hiring Confirmation $\to$ Application Pipeline Reconciliation**: Reconciles applications where pre-hire verification completed but application status was delayed.
3. **Scheduled Interview $\to$ External Calendar Synchronization**: Reconciles calendar event status and retries sync requests for failed webhook notifications.

