# Module 33 — Retention Exceptions and Legal Hold Report

## 1. Legal Hold Architecture
Under regulatory subpoena, pending EEOC inquiries, or commercial litigation, organizations are legally mandated to preserve all relevant business records, suspending normal document destruction schedules (Federal Rules of Civil Procedure 37(e)).

---

## 2. Scope Types and Target Resolution

`RecruitmentLegalHold` supports multiple target scopes:
- `CANDIDATE`: Protects all applications, communications, and background evidence for a specific user ID.
- `JOB_APPLICATION`: Protects a single application and its associated interview evaluations and offers.
- `OFFER`: Protects specific contractual compensation disputes.
- `TENANT`: Imposes an enterprise-wide preservation hold across all records within a company.

---

## 3. Strict Precedence Invariants

```mermaid
flowchart TD
    Req["Purge Request (Retention Sweep / DSAR Erasure)"] --> Check{"isUnderLegalHold?"}
    Check -- "true (Status = ACTIVE)" --> Protect["ACTION BLOCKED<br/>Set Request Status: UNDER_REVIEW<br/>Increment Protected Counter<br/>Record Audit Log: LEGAL_HOLD_SHIELDED"]
    Check -- "false" --> Execute["EXECUTE DELETION / ANONYMIZATION"]
```

### Verified System Behavior:
1. When a legal hold is `ACTIVE`, candidate-initiated deletion requests are automatically redirected to `UNDER_REVIEW` with `legalHoldBlocked = true`.
2. Retention sweep jobs skip records under legal hold without mutating application snapshots or notes.
3. Lifting a hold via `DELETE /api/v1/recruitment/governance/legal-holds/{holdRef}` transitions status to `RELEASED` and emits an auditable release event with `releasedByEmail` and `releasedAt`.

