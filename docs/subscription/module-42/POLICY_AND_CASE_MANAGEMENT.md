# Policy & Human Case Management Workflow

## 1. Risk Policy Lifecycle

Policies govern the thresholds and rule configurations for scoring.

```mermaid
stateDiagram-v2
    [*] --> DRAFT : createPolicy()
    DRAFT --> DRAFT : updatePolicy()
    DRAFT --> PUBLISHED : publishPolicy()
    PUBLISHED --> RETIRED : retirePolicy()
    RETIRED --> [*]
```

### Threshold Invariants
- `0 <= lowThreshold < mediumThreshold < highThreshold <= 100`
- Any violation throws an `IllegalArgumentException`, preventing malformed or inverted thresholds from being saved or published.

---

## 2. Risk Review Case Workflow

When an assessment results in `HIGH` / `CRITICAL` category or `MANUAL_REVIEW` / `BLOCK` decision:
1. `RiskEvaluationServiceImpl` creates a `RiskCaseEntity` with status `OPEN`.
2. An initial audit record is inserted in `billing_risk_case_events` with `eventType = "CASE_OPENED"`.

```mermaid
stateDiagram-v2
    [*] --> OPEN : Automatic Engine Trigger
    OPEN --> IN_REVIEW : assignReviewer()
    IN_REVIEW --> ESCALATED : escalateCase()
    IN_REVIEW --> RESOLVED : resolveCase()
    IN_REVIEW --> DISMISSED : resolveCase(DISMISS_FALSE_POSITIVE)
    ESCALATED --> RESOLVED : resolveCase()
    RESOLVED --> [*]
    DISMISSED --> [*]
```

### Case Actions & Audit Trail
- **Assign Reviewer**: Changes status from `OPEN` to `IN_REVIEW`. Logs `ASSIGNED` event.
- **Add Notes**: Appends timestamped audit note to `reviewerNotes` and creates `NOTE_ADDED` event.
- **Escalate Case**: Changes status to `ESCALATED`, severity to `CRITICAL`, and logs `ESCALATED` event with justification.
- **Resolve Case**: Requires resolution type and explanation. Sets `resolvedBy` and `resolvedAt`.
