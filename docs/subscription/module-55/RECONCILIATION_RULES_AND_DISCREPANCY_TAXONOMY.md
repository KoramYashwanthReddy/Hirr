# HirrApp Module 55 — Reconciliation Rules & Discrepancy Taxonomy

---

## 1. Discrepancy Categories & Severities

Discrepancies are partitioned across 10 operational categories:

| Category | Description | Primary Severity |
| :--- | :--- | :--- |
| `PAYMENT_PROVIDER` | Mismatches between gateway captured ledgers and internal transaction records | CRITICAL / HIGH |
| `SUBSCRIPTION_LIFECYCLE` | State drift between subscription commitments, account statuses, and billing periods | HIGH / MEDIUM |
| `INVOICE_BILLING` | Balance deviations in immutable invoice snapshots or missing invoice records | HIGH / MEDIUM |
| `RENEWAL_PIPELINE` | Stuck renewals or duplicate scheduling occurrences | HIGH |
| `FINANCIAL_LEDGER` | Credit ledger anomalies, unresolved refunds, and balance drifts | CRITICAL / HIGH |
| `WEBHOOK_OUTBOX` | Dead-letter billing webhook events or delivery failures | HIGH |
| `TAX_COMPLIANCE` | GST / VAT calculation deviations or missing tax invoices | HIGH |
| `ENTITLEMENT_CACHE` | Drift between active paid subscriptions and provisioned feature entitlements | HIGH |
| `SEAT_USAGE` | Discrepancies between billed seat quantities and allocated member seats | MEDIUM |
| `ANALYTICS_SNAPSHOT` | Discrepancies between reported MRR/ARR analytics and active subscription totals | LOW / MEDIUM |

---

## 2. Multi-Category Detection Rules

### Rule Set 1: Payment & Gateway Integrity
- **`RULE_PAYMENT_GATEWAY_AMOUNT_MISMATCH`**: Triggered when the transaction's recorded amount deviates from the gateway's verified captured amount. Severity: `CRITICAL`.
- **`RULE_UNVERIFIED_SUCCESS_PAYMENT`**: Triggered when a payment transaction is marked `SUCCEEDED` without cryptographic signature verification or authoritative verification evidence. Severity: `CRITICAL`.
- **`RULE_DUPLICATE_PROVIDER_PAYMENT_RECORD`**: Triggered when two or more distinct local transactions reference the identical external provider payment ID. Severity: `CRITICAL`.
- **`RULE_STUCK_PROCESSING_PAYMENT`**: Triggered when a transaction has remained in `PENDING` or `PROCESSING` status for longer than 30 minutes. Severity: `HIGH`.
- **`RULE_PAYMENT_VERIFIED_SUBSCRIPTION_STALE`**: Triggered when a payment is verified as `SUCCEEDED`, but the associated subscription remains in `INCOMPLETE` status. Severity: `HIGH`.
- **`RULE_PAYMENT_CURRENCY_MISMATCH`**: Triggered when transaction currency does not match the parent billing account's currency. Severity: `HIGH`.

### Rule Set 2: Subscription Lifecycle & Commitment Verification
- **`RULE_ACTIVE_SUB_WITHOUT_VERIFIED_PAYMENT`**: Triggered when an active paid subscription has zero verified payment transactions recorded. Severity: `HIGH`.
- **`RULE_CANCEL_SCHEDULED_OVERDUE`**: Triggered when a subscription's current period has expired while in `CANCEL_SCHEDULED` status without being moved to `CANCELED`. Severity: `HIGH`.
- **`RULE_GRACE_PERIOD_OVERDUE`**: Triggered when a subscription's grace period deadline has elapsed without recovery or finalization to `EXPIRED`. Severity: `HIGH`.
- **`RULE_NON_RENEWING_EXPIRED_OVERDUE`**: Triggered when a non-renewing subscription has passed its period end without expiration. Severity: `MEDIUM`.
- **`RULE_ORPHANED_BILLING_ACCOUNT`**: Triggered when a billing account has no subscriptions and no transactions for over 90 days. Severity: `LOW`.

### Rule Set 3: Invoicing & Ledger Integrity
- **`RULE_INVOICE_SNAPSHOT_MISMATCH`**: Triggered when an immutable invoice's `total_amount` does not mathematically balance: `totalAmount != subtotal - discountAmount + taxAmount - creditsApplied`. Severity: `HIGH`.
- **`RULE_MISSING_INVOICE_FOR_VERIFIED_PAYMENT`**: Triggered when a verified `SUCCEEDED` transaction has no corresponding invoice generated. Severity: `MEDIUM`.
- **`RULE_PAID_INVOICE_MISSING_PAYMENT`**: Triggered when an invoice is marked `PAID` but has no transaction ID attached. Severity: `HIGH`.
- **`RULE_REFUND_REQUIRES_RECONCILIATION`**: Triggered when a refund record is in `REQUIRES_RECONCILIATION` state due to gateway uncertainty. Severity: `HIGH`.

### Rule Set 4: Entitlements, Seats, & Usage
- **`RULE_MISSING_ENTITLEMENT_RECORDS`**: Triggered when an `ACTIVE` subscription has 0 entitlement rows. Severity: `HIGH`.
- **`RULE_REVOKED_ENTITLEMENTS_RETAINED`**: Triggered when a `CANCELED` or `EXPIRED` subscription still possesses `ACTIVE` entitlement access. Severity: `HIGH`.
- **`RULE_SEAT_ALLOCATION_EXCEEDS_CAPACITY`**: Triggered when allocated company seats exceed subscribed plan seat allowances. Severity: `MEDIUM`.

### Rule Set 5: Operations, Webhooks, & Analytics
- **`RULE_WEBHOOK_DEAD_LETTER`**: Triggered when a billing webhook event has failed 5 or more delivery/processing attempts. Severity: `HIGH`.
- **`RULE_BACKGROUND_JOB_FAILED`**: Triggered when a billing background job has failed. Severity: `HIGH`.
- **`RULE_REVENUE_SNAPSHOT_VARIANCE`**: Triggered when stored MRR snapshots deviate by more than 5% from active subscription commitments. Severity: `LOW`.

---

## 3. SLA Targets by Severity

Each discrepancy is assigned a deterministic SLA deadline upon detection:

| Severity | SLA Target Window | Escalation Policy |
| :--- | :--- | :--- |
| `CRITICAL` | 4 Hours | Page on-call financial engineering; requires dual administrative approval |
| `HIGH` | 12 Hours | Billing operations priority queue; SLA breach alert generated |
| `MEDIUM` | 48 Hours | Standard daily reconciliation queue review |
| `LOW` | 120 Hours (5 Days) | Weekly audit review and cleanup |
