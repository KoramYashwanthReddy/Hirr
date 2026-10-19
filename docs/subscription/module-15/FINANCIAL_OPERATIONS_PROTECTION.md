# FINANCIAL OPERATIONS PROTECTION MATRIX

---

## 1. Protected Operations Overview

Module 15 ensures that all critical financial mutations across HirrApp are safeguarded against double-invocation, race conditions, and accidental retries.

| Operation Type | Business Target | Identity & Scope | Protection Mechanism | Safe Replay Behavior |
| :--- | :--- | :--- | :--- | :--- |
| `CHECKOUT_CREATE` | `CheckoutSessionDto` | Client `Idempotency-Key` + `ACCOUNT:{id}` | Cached session retrieval; coupon reservations protected against duplicate counter increments. | Returns original checkout session and payment order credentials. |
| `CHECKOUT_COMPLETE` | `CheckoutSessionEntity` | Session token / Order ID | State transition guard; fails closed if already completed. | Returns completed checkout state without re-charging. |
| `PAYMENT_EXECUTE` | `PaymentOrderDto` | Client `Idempotency-Key` + `ACCOUNT:{id}` | Gateway provider order idempotency key forwarded where supported; DB record lock. | Returns existing gateway order details. |
| `SUBSCRIPTION_ACTIVATE` | `SubscriptionEntity` | `SubscriptionId` or `PaymentTransactionId` | Durable state check (`ACTIVE`); idempotent transition without duplicate billing events. | Returns active subscription entity. |
| `SUBSCRIPTION_CANCEL` | `SubscriptionEntity` | `SubscriptionId` | State check (`PENDING_CANCELLATION`); idempotent cancellation. | Returns existing cancellation schedule. |
| `SUBSCRIPTION_RENEW` | `SubscriptionEntity` | `SubscriptionId` + `PeriodOccurrence` | Unique billing period guard prevents extending end date multiple times. | Returns current renewal period. |
| `REFUND_PROCESS` | `PaymentRefundEntity` | Client `Idempotency-Key` + `ACCOUNT:{id}` | Idempotency wrapper prevents issuing multiple gateway refunds for the same transaction. | Returns existing refund record and transaction status. |
| `INVOICE_GENERATE` | `InvoiceEntity` | `TransactionId` or `BillingPeriod` | Unique lookup on transaction prevents generating duplicate tax invoices. | Returns existing invoice metadata and download URL. |
| `CREDIT_LEDGER_ADJUST` | `AddonPurchaseEntity` | Client `Idempotency-Key` + `ACCOUNT:{id}` | Atomic deduction and ledger entry verification prevents double-debiting user credits. | Returns remaining balance without re-deducting. |
| `ADDON_PURCHASE` | `AddonPurchaseEntity` | Client `Idempotency-Key` + `ACCOUNT:{id}` | Verified payment check prior to entitlement grant; single purchase ledger entry. | Returns active add-on grant. |

---

## 2. Invariant Guarantees

1. **Zero Double-Charges**: No customer credit card, UPI handle, or netbanking account can be charged twice for a single purchase action.
2. **Zero Duplicate Ledger Debits**: Credit consumption operations are guarded by unique business transaction keys.
3. **Zero Multiple Activations**: Concurrent or duplicate webhook deliveries cannot create multiple active subscription records or inflate end dates.
4. **Deterministic Auditing**: Every execution attempt records its timestamp, retry count, status, and associated resource references.
