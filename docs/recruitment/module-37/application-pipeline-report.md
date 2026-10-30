# Module 37: Application Pipeline & Lifecycle Management Report

## 1. Lifecycle State Machine & Transition Rules

The application lifecycle is governed deterministically by `ApplicationLifecycleEngineImpl`. Transitions are restricted by validated state graph rules to prevent invalid skips or premature status modifications.

### Valid Stage Transitions Graph

```mermaid
stateDiagram-v2
    [*] --> APPLIED: Candidate Submits
    APPLIED --> SCREENING: Recruiter Initiates Review
    SCREENING --> SHORTLISTED: Passes Criteria
    SCREENING --> REJECTED: Fails Minimum Criteria
    SHORTLISTED --> INTERVIEW: Rounds Scheduled
    INTERVIEW --> OFFER: Decision Approved
    INTERVIEW --> REJECTED: Consensus No-Hire
    OFFER --> HIRED: Candidate Accepts
    OFFER --> REJECTED: Offer Declined / Expired
    APPLIED --> WITHDRAWN: Candidate Withdraws
    SCREENING --> WITHDRAWN: Candidate Withdraws
    SHORTLISTED --> WITHDRAWN: Candidate Withdraws
    INTERVIEW --> WITHDRAWN: Candidate Withdraws
    OFFER --> WITHDRAWN: Candidate Withdraws
```

---

## 2. Transition Guardrails & Rejection Testing

1. **Direct Terminal Jumps Prohibited:** An application in `APPLIED` cannot jump straight to `HIRED` without going through `INTERVIEW` and `OFFER` approval gates.
2. **Terminal State Immutability:** Once an application reaches `HIRED` or `WITHDRAWN`, it cannot transition back to an active state without an authorized reopening command.
3. **Audit History Tracking:** Every status change writes an immutable entry into `application_status_history` capturing:
   - `from_status`
   - `to_status`
   - `actor_id` & `actor_role`
   - `transition_reason`
   - `timestamp`

