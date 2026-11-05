# MODULE 46: PAYMENT LIFECYCLE & STATE MACHINE SPECIFICATION

**System:** HirrApp Billing & Payment Orchestration  
**Status:** Authoritative Specification  

---

## 1. Validated Payment State Machine

The payment transaction lifecycle enforces a deterministic, strictly validated finite state machine.

```mermaid
stateDiagram-v2
    [*] --> CREATED: Checkout Initiated
    CREATED --> PENDING: Provider Order Created
    PENDING --> AUTHORIZED: 2FA / Bank Auth Completed
    AUTHORIZED --> SUCCEEDED: Signature Verified & Captured
    PENDING --> SUCCEEDED: Immediate Capture (UPI/Card)
    PENDING --> FAILED: Card Declined / Insufficient Funds
    PENDING --> CANCELLED: User Abandoned / Modal Closed
    PENDING --> EXPIRED: TTL Elapsed (30 mins)
    
    SUCCEEDED --> REFUND_PENDING: Refund Requested
    REFUND_PENDING --> PARTIALLY_REFUNDED: Partial Refund Settled
    REFUND_PENDING --> REFUNDED: Full Amount Settled
    REFUND_PENDING --> SUCCEEDED: Refund Rejected by Gateway
    
    FAILED --> [*]
    CANCELLED --> [*]
    EXPIRED --> [*]
    REFUNDED --> [*]
```

### 1.1 State Definitions

| State | Classification | Description | Entitlement Status |
|---|---|---|---|
| `CREATED` | Transient | Internal payment order record instantiated; awaiting provider order ID. | Inactive |
| `PENDING` | Active | Provider order ID generated; user presented with payment gateway interface. | Inactive |
| `AUTHORIZED` | Intermediate | Payment authorized by issuing bank; capture command queued. | Inactive |
| `SUCCEEDED` | Terminal Success | Authoritative cryptographic signature confirmed; funds captured. | **Activated** |
| `FAILED` | Terminal Failure | Gateway or bank rejected transaction; failure reason recorded. | Inactive |
| `CANCELLED` | Terminal Abort | User closed checkout modal or cancelled payment prompt. | Inactive |
| `EXPIRED` | Terminal Timeout | Payment session exceeded 30-minute validity window. | Inactive |
| `REFUND_PENDING` | Operational | Refund request submitted to gateway; awaiting provider settlement. | Retained/Under Review |
| `PARTIALLY_REFUNDED` | Terminal Split | Portion of original charge refunded; remaining portion active. | Retained |
| `REFUNDED` | Terminal Reversal | Entire transaction amount refunded through gateway. | Revoked/Downgraded |

---

## 2. Transition Rules & Invariants

1. **Terminal Invariance:** `SUCCEEDED`, `FAILED`, `CANCELLED`, `EXPIRED`, and `REFUNDED` cannot transition back to `PENDING` or `CREATED`.
2. **Authoritative Activation Invariant:** Entitlements and subscriptions are **NEVER** activated on `CREATED`, `PENDING`, or `AUTHORIZED`. Activation strictly requires a cryptographically verified `SUCCEEDED` transition.
3. **Idempotency Protection:** Duplicate provider callbacks or user retries for an already `SUCCEEDED` transaction return HTTP 200 with cached success details without re-crediting or extending the subscription.
4. **Monetary Precision:** All amounts in `PaymentTransactionEntity` and `RefundEntity` are stored in `BigDecimal` with 2 decimal places and `INR` currency.
5. **No Negative Balances:** Refund amounts are constrained such that `refundedAmount <= totalAmount`.
