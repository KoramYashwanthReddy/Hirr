# Module 21: Provider-Backed Refund & Reversal Orchestration Engine — Architecture

## 1. Executive Summary

Module 21 provides a mission-critical, double-entry financial integrity layer for reversing and refunding customer transactions within HirrApp. Built to satisfy enterprise payment standards, it orchestrates refund requests, dynamic eligibility checks, multi-tiered approvals, atomic balance reservations, idempotent provider submissions, fail-closed reconciliation escalations, and exactly-once financial ledger synchronization.

```
       +-------------------------------------------------------------+
       |                  CUSTOMER & ADMIN CLIENTS                   |
       +------------------------------+------------------------------+
                                      |
                      [REST API: /api/v1/billing/refunds]
                                      |
       +------------------------------v------------------------------+
       |                  AUTHORIZATION & IDOR GUARD                 |
       |  (BillingOwnershipGuard: Customer / Organization Isolation) |
       +------------------------------+------------------------------+
                                      |
       +------------------------------v------------------------------+
       |               REFUND ORCHESTRATION ENGINE                   |
       |                                                             |
       |  1. Real-Time Balance & Eligibility Engine                   |
       |     Remaining = Tx Amount - (Succeeded + In-Flight Holds)   |
       |                                                             |
       |  2. Atomic Balance Reservation                              |
       |     Holds balance in DB across in-flight states             |
       |                                                             |
       |  3. Multi-Tier Approval Workflow (Separation of Duties)     |
       |     Self-approval strictly forbidden via SecurityException  |
       |                                                             |
       |  4. Idempotency Protection                                  |
       |     Replays return existing; payload mismatch blocked       |
       +------------------------------+------------------------------+
                                      | (Out of Transaction Boundary)
       +------------------------------v------------------------------+
       |                  PAYMENT PROVIDER ADAPTER                   |
       |            (Stripe / Razorpay / Mock Provider)              |
       +------------------------------+------------------------------+
                                      |
                      +---------------+---------------+
                      |                               |
              [Success / In-Flight]             [Timeout / Unknown]
                      |                               |
       +--------------v---------------+ +-------------v---------------+
       |    EXACTLY-ONCE LEDGER SYNC   | |  REQUIRES_RECONCILIATION   |
       | - Update Refund -> SUCCEEDED | | - Fail-Closed Escalation    |
       | - Update Tx -> REFUNDED      | | - Flagged for Ops Review    |
       | - Update Invoice -> REFUNDED | | - Module 20 Discrepancy Det.|
       +------------------------------+ +-----------------------------+
```

---

## 2. Key Architectural Guarantees

### 2.1 Server-Authoritative Balance Protection
The engine guarantees that no payment can be over-refunded, even under high-concurrency race conditions.
The remaining refundable balance is computed dynamically on the server:
$$\text{Remaining Balance} = \text{Payment Amount} - (\Sigma \text{Succeeded Refunds} + \Sigma \text{In-Flight Reserved Refunds})$$
In-flight states that reserve balance:
- `REQUESTED`
- `ELIGIBILITY_CHECKED`
- `PENDING_APPROVAL`
- `APPROVED`
- `SUBMISSION_PENDING`
- `SUBMITTED`
- `PROCESSING`
- `REQUIRES_RECONCILIATION`

### 2.2 Concurrency Defense & Atomic Reservations
- Concurrency protection is achieved by atomically creating a refund row in state `REQUESTED` / `PENDING_APPROVAL` / `SUBMISSION_PENDING` within an isolated database transaction.
- Optimistic locking (`@Version private Long version`) ensures that simultaneous modifications to a refund record trigger standard optimistic lock exceptions rather than dirty writes.

### 2.3 Strict Separation of Duties
- High-value refunds (default threshold $\ge \$500.00$) or refunds initiated by administrators require independent approval.
- An administrator is cryptographically and procedurally prevented from approving a refund that they requested (`requestedByUserId.equals(approverUserId)` throws `SecurityException`).

### 2.4 Idempotency Safety
- Every refund operation requires or is assigned an `idempotencyKey`.
- Replaying a request with the same idempotency key and matching parameters safely returns the existing refund aggregate without re-submitting to the provider.
- Replaying with altered financial parameters (e.g., different amount or currency) immediately fails closed with `IllegalStateException`.

### 2.5 Fail-Closed Network & Provider Resilience
- Network timeouts, 5xx gateway errors, or ambiguous provider responses **never** assume failure or success.
- The refund transitions to `REQUIRES_RECONCILIATION` (`reconciliationStatus = NEEDS_INVESTIGATION`), locking the balance reservation and escalating to Module 20 (Discrepancy Detection & Reconciliation Engine).

---

## 3. Component Architecture

| Component | Class | Responsibility |
|---|---|---|
| **Eligibility Service** | `RefundEligibilityServiceImpl` | Validates transaction state, calculates remaining balance, checks threshold rules. |
| **Approval Service** | `RefundApprovalServiceImpl` | Enforces separation of duties, transitions approval states, writes audit logs. |
| **Orchestration Service** | `RefundOrchestrationServiceImpl` | Manages state machine, coordinates provider submission outside transactions, ledger sync. |
| **Customer Controller** | `RefundCustomerController` | Tenant-isolated endpoints with IDOR defense via `BillingOwnershipGuard`. |
| **Admin Controller** | `RefundAdminController` | Backoffice operations console with live metrics and approval capabilities. |
| **Provider Adapter** | `PaymentProviderAdapter` | Normalized gateway contract for Razorpay, Stripe, and internal test adapters. |
| **Webhook Service** | `WebhookEventProcessingServiceImpl` | Handles asynchronous provider events (`refund.processed`, `refund.failed`). |
| **Reconciliation Hook** | `DiscrepancyDetectionServiceImpl` | Scans for unresolved `REQUIRES_RECONCILIATION` records under Rule 5. |
