# Module 33 — Dry-Run Simulator & Side-Effect Isolation

## 1. Zero Side-Effect Guarantee
The Dry-Run Engine (`WorkflowDryRunService.java`) provides sandbox simulation of automated rules before publishing or activating them. It is architecturally guaranteed to produce **zero side-effects**.

### Strictly Prohibited During Dry Run:
1. **Zero Database Mutations:** No recruitment records (applications, candidates, interviews, offers) are modified.
2. **Zero Communication Transmission:** No emails, SMS, push notifications, or in-app alerts are dispatched.
3. **Zero Queue Side-Effects:** No outbox events, scheduled background jobs, or execution retries are enqueued.
4. **Zero Billing Consumption:** No subscription feature quotas or usage counters are incremented or decremented.

## 2. Dry-Run Execution Pipeline
```mermaid
sequenceDiagram
    autonumber
    actor Admin as Super Admin / Recruiter
    participant Controller as WorkflowController
    participant DryRun as WorkflowDryRunService
    participant Evaluator as ConditionEvaluator
    participant Catalog as WorkflowCatalog

    Admin->>Controller: POST /api/v1/workflows/{id}/dry-run (Simulated Payload)
    Controller->>DryRun: executeDryRun(request, principal)
    DryRun->>Catalog: Validate eventType and actionType support
    DryRun->>Evaluator: validate(conditionsJson)
    DryRun->>Evaluator: evaluate(conditionsJson, mockPayload)
    Note over DryRun: Evaluate clause breakdown & mock side effects
    DryRun-->>Controller: WorkflowDryRunResultDto (prohibitedSideEffectsPrevented: true)
    Controller-->>Admin: HTTP 200 with Detailed Breakdown
```

## 3. Dry-Run Response Breakdown (`WorkflowDryRunResultDto`)
The dry-run response provides clear diagnostics for operators:
- `workflowId`, `workflowName`, `workflowVersion`: Identification metadata.
- `triggerMatched`: Boolean indicating whether event type matches rule trigger.
- `conditionsMatched`: Boolean indicating if all condition clauses were satisfied.
- `conditionDetails`: Detailed list of `ConditionEvaluationDetailDto`:
  - `field`: The payload field evaluated.
  - `operator`: The comparison operator.
  - `targetValue`: The threshold specified in the rule.
  - `actualValue`: The value extracted from the simulated payload.
  - `matched`: Boolean clause result.
- `prohibitedSideEffectsPrevented`: Guaranteed `true`.
- `simulatedSideEffects`: Readable descriptions of actions that *would* have been taken.
- `overallStatus`: `MATCHED`, `NOT_MATCHED`, `VALIDATION_FAILED`, or `EMERGENCY_BLOCKED`.

