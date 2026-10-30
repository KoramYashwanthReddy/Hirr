# Module 24 — Decision Revision, Supersession & Action History

## 1. Revision & Supersession Protocol

In enterprise recruitment, business conditions may shift after a hiring decision is submitted or approved (e.g. updated compensation packages, revised start dates, or additional candidate negotiations).

To preserve evidentiary integrity and regulatory compliance, finalized decisions are **never updated in place**. Instead, Module 24 implements a formal supersession protocol:

1. **Supersede Operation (`supersedeDecision`)**:
   - The user submits a new decision request targeting an existing decision ID.
   - The original decision is marked `is_superseded = TRUE`, `workflow_status = 'SUPERSEDED'`, and `superseded_by_id = newDecision.id`.
   - The new decision is created with `superseded_decision_id = oldDecision.id` and `is_superseded = FALSE`.
   - A `SUPERSEDED` action event is logged for the old decision; a `SUBMITTED` action event is logged for the new decision.
2. **Downward Downstream Impact**:
   - Downstream consumers (e.g. Module 25 offer generation) always query the active, non-superseded decision:
     `findByApplicationIdAndIsSupersededFalse(...)`.
   - Outdated approvals cannot be reused by downstream workflows.

---

## 2. Executive Overrides

When an executive (Company Owner, Admin, or Super Admin) must override a team decision:
- Requires a mandatory documented `overrideReason`.
- Marks `is_override = TRUE`.
- Preserves the `originalDecision` string.
- Records the `overrideActorId` and creates an `OVERRIDDEN` action event in the audit log.
- Executes the canonical application status transition to reflect the executive decision.

---

## 3. Comprehensive Action Ledger (`hiring_decision_actions`)

The action ledger records all operations with actor metadata:

| Action Type | Trigger | Details Captured |
|---|---|---|
| `DRAFT_CREATED` | Draft saved | Submitter identity, draft terms. |
| `SUBMITTED` | Decision submitted | Submitter, outcome, required approver. |
| `APPROVED` | Approved by executive | Approver identity, approval notes, timestamp. |
| `REJECTED` | Request rejected | Reviewer identity, rejection notes. |
| `RETURNED_FOR_REVISION` | Returned to author | Reviewer identity, revision instructions. |
| `SUPERSEDED` | Replaced by new decision | Previous decision ID, successor decision ID. |
| `OVERRIDDEN` | Executive override | Previous decision, new decision, override reason. |
| `LIFECYCLE_TRANSITION_APPLIED` | Canonical transition | Target application status, Module 14 outcome. |

