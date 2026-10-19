# Module 21: Eligibility & Multi-Tier Approval Policies

## 1. Overview

The HirrApp Refund & Reversal Orchestration Engine enforces strict, deterministic policy validation before any financial claim or reversal order can be scheduled for payment provider execution.

Policies are subdivided into:
1. **Server-Authoritative Eligibility Policies**: Validating transaction ownership, lifecycle statuses, balance constraints, and reservation rules.
2. **Separation of Duties & Multi-Tier Approval Policies**: Preventing rogue operator actions, unreviewed balance drains, and self-approvals.

---

## 2. Server-Authoritative Eligibility Policies

### 2.1 Allowed Payment Lifecycle States
A refund may only be initiated against transactions in the following terminal payment states:
- `SUCCEEDED`: Fully settled payment transaction.
- `PARTIALLY_REFUNDED`: Previously refunded transaction with residual refundable balance.

Any attempt to refund payments in `PENDING`, `REQUIRES_PAYMENT_METHOD`, `FAILED`, `CANCELLED`, or `VOID` will be immediately rejected with an explicit rejection reason:
> *"Transaction status {status} is not eligible for refunds. Only SUCCEEDED or PARTIALLY_REFUNDED payments can be refunded."*

### 2.2 Balance Calculation & In-Flight Reservation Rule
To prevent race conditions where concurrent refund requests sum up to more than the original payment, the engine checks:

$$\text{Available Refundable Amount} = \text{Payment Amount} - (\text{Succeeded Refund Sum} + \text{In-Flight Reserved Sum})$$

#### In-Flight Reservation Statuses:
Any refund record in the following lifecycle states actively locks funds:
* `REQUESTED`
* `ELIGIBILITY_CHECKED`
* `PENDING_APPROVAL`
* `APPROVED`
* `SUBMISSION_PENDING`
* `SUBMITTED`
* `PROCESSING`
* `REQUIRES_RECONCILIATION`

If $\text{Requested Amount} > \text{Available Refundable Amount}$, the request is rejected with:
> *"Requested amount ({amount} {currency}) exceeds remaining refundable balance ({remaining} {currency})."*

### 2.3 Currency and Positive Amount Invariant
- The requested refund currency must match the original payment transaction currency.
- The requested amount must be strictly greater than $0.00$.

---

## 3. Multi-Tier Approval Workflow & Separation of Duties

### 3.1 Threshold Governance
- Every refund request is evaluated against an organizational threshold (`DEFAULT_APPROVAL_THRESHOLD = 5000.00 INR/USD`, or custom configured via `billing_settings.setting_key = 'refund_approval_threshold'`).
- If $\text{Requested Amount} > \text{Approval Threshold}$, `requiresApproval = true` and the initial refund status is set to `PENDING_APPROVAL` with `approvalStatus = PENDING`.
- If $\text{Requested Amount} \le \text{Approval Threshold}$, the request is tagged `approvalStatus = NOT_REQUIRED` and immediately transitioned to `SUBMISSION_PENDING` for asynchronous provider dispatch.

### 3.2 Strict Separation of Duties (Anti-Self-Approval)
To satisfy SOX/SOC-2 enterprise compliance standards:
- The administrator or operator who requested or initiated the refund (`requestedByUserId`) is **strictly forbidden** from approving the refund.
- If an approver attempts to approve their own request:
  ```java
  if (refund.getRequestedByUserId() != null && refund.getRequestedByUserId().equals(actorUserId)) {
      throw new SecurityException("Separation of duties violation: Operator cannot approve their own refund request");
  }
  ```
- Approvals must be executed by a different authenticated administrator with role `ROLE_SUPER_ADMIN` or `ROLE_BILLING_ADMIN`.

### 3.3 Rejection Handling
- When an administrator rejects a refund:
  - `approvalStatus` transitions to `REJECTED`.
  - `status` transitions to `REJECTED`.
  - The in-flight balance reservation is released, immediately restoring the remaining refundable balance on the parent payment transaction.
  - An immutable audit log entry is written with the operator ID and rejection reason.
