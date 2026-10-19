# Module 2 — Verification State Transition Matrix

## 1. Overview
This matrix defines the authoritative, valid state transitions enforced across verification stages by [VerificationStateMachineServiceImpl](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/company/service/impl/VerificationStateMachineServiceImpl.java). Any transition attempt not explicitly defined below throws an `IllegalStateException` or `AccessDeniedException`.

## 2. Stage-Level Transition Table

| Current State | Target State | Permitted Actor | Preconditions & Validation Rules | Resulting Actions |
| :--- | :--- | :--- | :--- | :--- |
| `NOT_STARTED` | `IN_PROGRESS` | Company User / Admin | All prerequisite stages must be `COMPLETED` or `NOT_APPLICABLE`. | Case moves to `IN_PROGRESS`; stage timer started. |
| `IN_PROGRESS` | `IN_PROGRESS` | Company User | User is authorized member of the company. Partial payload allowed. | Stage data JSON updated; audit event logged. |
| `IN_PROGRESS` | `READY_FOR_SUBMISSION` | Internal / Engine | All `requiredFields` and `requiredEvidenceTypes` present and non-empty. | Flagged ready for user submission. |
| `IN_PROGRESS` / `READY_FOR_SUBMISSION` | `SUBMITTED` | Company User | Complete validation of all required stage schema fields. | Case enters `UNDER_REVIEW`; Review notification dispatched. |
| `SUBMITTED` | `UNDER_REVIEW` | Reviewer (`ADMIN` / `SUPER_ADMIN`) | Reviewer must NOT belong to the target company (Anti-Self-Approval). | Stage assigned to reviewer; review session started. |
| `UNDER_REVIEW` | `ACTION_REQUIRED` | Reviewer | Specific remarks/reasons detailing required corrections must be provided. | Case moves to `ACTION_REQUIRED`; Correction request record created; Owner notified. |
| `ACTION_REQUIRED` | `IN_PROGRESS` | Company User | Target company user starts editing corrected payload. | Stage unlocked for corrections. |
| `UNDER_REVIEW` | `COMPLETED` | Reviewer | All stage requirements and verification checks verified. | Prerequisite check unlocks downstream stages; If final terminal stage, Case marked `APPROVED` and Company marked `VERIFIED`. |
| `UNDER_REVIEW` | `REJECTED` | Reviewer | Explicit regulatory or compliance rejection reason recorded. | Case marked `REJECTED`; Company marked `REJECTED`; Notification dispatched. |
| `COMPLETED` | `IN_PROGRESS` | `SUPER_ADMIN` only | Authoritative reopening request with justification string. | Change request audited; Downstream dependent stages re-evaluated. |
| Any | `NOT_APPLICABLE` | Engine Policy / Admin | Applicability condition evaluates to false (e.g. GSTIN stage for non-GST company). | Stage bypassed; does not block downstream prerequisites. |

## 3. Forbidden Transitions
The following transitions are strictly prohibited by code invariants:
1. `COMPLETED` -> `NOT_STARTED` (Completed work cannot be erased).
2. `NOT_STARTED` -> `SUBMITTED` (Cannot submit without starting and providing required data).
3. `UNDER_REVIEW` -> `COMPLETED` by Company User (Self-approval impossible).
4. `SUBMITTED` -> `COMPLETED` without Reviewer role.
5. Incomplete Prerequisites -> `IN_PROGRESS` (Prerequisite bypass strictly blocked).

## 4. Case-Level State Propagation

| Stage State Changes | Cascaded Case State | Cascaded Company Status |
| :--- | :--- | :--- |
| First stage starts | `NOT_STARTED` -> `IN_PROGRESS` | `ONBOARDING` |
| Any stage submitted | `IN_PROGRESS` -> `UNDER_REVIEW` | `PENDING_VERIFICATION` |
| Any stage flagged for action | `UNDER_REVIEW` -> `ACTION_REQUIRED` | `PENDING_VERIFICATION` |
| Terminal stage approved | `UNDER_REVIEW` -> `APPROVED` | `VERIFIED` |
| Any stage irrecoverably rejected | `UNDER_REVIEW` -> `REJECTED` | `REJECTED` |
