# Module 31: Durable Recovery Execution

## 1. Durable Recovery Architecture
Durable recovery ensures that distributed workflows resume safely following unexpected node crashes, network splits, or container terminations. In HirrApp, durable recovery operates through two cooperating subsystems:

1. **Stateful Saga Instance Resumption:** Powered by `com.hyrrapp.common.saga.*` (`saga_instances` and `saga_steps`).
2. **Reconciliation Sweep Engine:** Powered by `RecruitmentDistributedConsistencyServiceImpl` (`recruitment_reconciliation_logs`).

---

## 2. Stateful Saga Execution & Resumption
The `RecruitmentOnboardingSagaDefinition` coordinates the onboarding journey:

```
[ Step 1: VerifyOfferAcceptanceStep ]
          |
          v (Persist Step Status: COMPLETED)
[ Step 2: StagePreHirePrerequisitesStep ]
          |
          v (Persist Step Status: COMPLETED)
[ Step 3: SynchronizeApplicationPipelineStep ]
          |
          v (Persist Step Status: COMPLETED)
[ Step 4: DispatchOnboardingCommunicationsStep ]
          |
          v (Persist Saga Status: COMPLETED)
```

### Crash Recovery Scenario:
1. If the host crashes while executing Step 3:
   - Steps 1 and 2 are already committed in `saga_steps` with `COMPLETED`.
   - On startup, the saga orchestrator scans for `saga_instances` in `IN_PROGRESS` state.
   - The orchestrator loads `RecruitmentOnboardingContext` from the serialized JSON payload.
   - Execution resumes directly at Step 3 without re-executing Steps 1 or 2.

---

## 3. Reconciliation Sweep Engine Execution
Reconciliation sweeps query the database for discrepancies on a scheduled interval (e.g. every 15 minutes) or on demand via the REST API.

### 3.1 Sweep Phases
```
Phase 1: Offer Acceptance Sweep
  - Query: SELECT o FROM JobOffer o WHERE o.status = 'ACCEPTED'
           AND NOT EXISTS (SELECT 1 FROM PreHireWorkflow p WHERE p.jobApplication.id = o.jobApplication.id)
  - Action: Execute forward-recovery creating PreHireWorkflow.

Phase 2: Final Hiring Confirmation Sweep
  - Query: SELECT c FROM FinalHiringConfirmation c WHERE c.jobApplication.status != 'HIRED'
  - Action: Execute forward-recovery updating JobApplication status to 'HIRED'.

Phase 3: Calendar Sync Sweep
  - Query: SELECT e FROM ExternalCalendarEvent e WHERE e.syncStatus IN ('PENDING', 'FAILED')
           AND e.lastSyncAttemptAt < :cutoff
  - Action: Reset syncStatus to 'PENDING' for backoff retry.
```

---

## 4. Execution Metrics & Durability Guarantees
- **At-Least-Once Execution:** Reconcilers evaluate state continuously until convergence is achieved.
- **Strict Idempotency:** If an entity is already in the target state, the reconciler logs no changes and returns immediately.
- **Fail-Safe Isolation:** A failure while reconciling one entity does not halt the reconciliation of subsequent entities in the sweep batch.

