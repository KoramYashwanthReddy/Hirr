# Module 20 — Discrepancy Detection Rules & Classification

The Discrepancy Detection Engine inspects six core domains and evaluates consistency against authoritative business invariants.

---

## 1. Detection Rules Catalog

| Rule Identifier | Domain Category | Default Severity | Auto-Repair Eligible? | Detection Logic & Invariants |
| :--- | :--- | :--- | :--- | :--- |
| `RULE_PAYMENT_SUCCEEDED_SUBSCRIPTION_STALE` | `PAYMENT_PROVIDER` | `CRITICAL` | **Yes** | `PaymentTransaction.status == SUCCEEDED`, but related `Subscription.status != ACTIVE` (e.g. `INCOMPLETE` or `PENDING_ACTIVATION`). |
| `RULE_PAYMENT_STUCK_PROCESSING` | `PAYMENT_PROVIDER` | `HIGH` | **Yes** | `PaymentTransaction.status == PROCESSING` and `createdAt < now - 30 minutes`. |
| `RULE_PAYMENT_UNVERIFIED_SUCCESS` | `PAYMENT_PROVIDER` | `CRITICAL` | **NO** | `PaymentTransaction.status == SUCCEEDED` but `providerPaymentId == null` OR `gatewaySignature == null`. Requires manual investigation. |
| `RULE_VERIFIED_PAYMENT_MISSING_INVOICE` | `INVOICE_BILLING` | `MEDIUM` | **Yes** | `PaymentTransaction.status == SUCCEEDED`, `createdAt < now - 1 hour`, but no `InvoiceEntity` references this transaction. |
| `RULE_SCHEDULED_CANCELLATION_OVERDUE` | `SUBSCRIPTION_LIFECYCLE` | `HIGH` | **Yes** | `Subscription.scheduledCancellationAt < now - 15 minutes` and subscription status is still `ACTIVE`, `PAST_DUE`, or `IN_GRACE_PERIOD`. |
| `RULE_GRACE_PERIOD_EXPIRED_UNRESOLVED` | `SUBSCRIPTION_LIFECYCLE` | `HIGH` | **Yes** | `Subscription.status == IN_GRACE_PERIOD` and `gracePeriodEndDate < now - 15 minutes`. |
| `RULE_EXPIRED_STATUS_OVERDUE` | `SUBSCRIPTION_LIFECYCLE` | `HIGH` | **Yes** | `Subscription.autoRenew == false`, `currentPeriodEnd < now - 1 hour`, and status is still `ACTIVE`. |
| `RULE_RENEWAL_PROCESSING_LEASE_EXPIRED` | `RENEWAL_OCCURRENCE` | `HIGH` | **Yes** | `RenewalOccurrence.status == PROCESSING` and `processingLeaseExpiresAt < now`. Indicates worker crashed while renewing. |
| `RULE_ACTIVE_SUBSCRIPTION_MISSING_ENTITLEMENTS` | `ENTITLEMENT_CACHE` | `HIGH` | **Yes** | `Subscription.status == ACTIVE` but count of provisioned `SubscriptionEntitlementEntity` records is 0. |
| `RULE_INACTIVE_SUBSCRIPTION_RETAINS_ENTITLEMENTS` | `ENTITLEMENT_CACHE` | `CRITICAL` | **Yes** | `Subscription.status` is `CANCELLED` or `EXPIRED` but active non-revoked entitlement projections still exist. |
| `RULE_ORPHANED_RECOVERY_CASE` | `RECOVERY_DUNNING` | `MEDIUM` | **Yes** | `PaymentRecoveryCase.status` is `OPEN` or `IN_RECOVERY` while related subscription is `CANCELLED` or `EXPIRED`. |
| `RULE_UNCOMMITTED_WEBHOOK_EVENT` | `WEBHOOK_EVENT` | `HIGH` | **Yes** | `WebhookDelivery.status` is `PENDING` or `RETRYING`, webhook payload was signature-verified, but `createdAt < now - 15 minutes`. |

---

## 2. Severity Classification Matrix

* **CRITICAL**: Threat to billing security, unverified success states, missing access for paid subscriptions, or unrevoked access on cancelled accounts.
* **HIGH**: Processing stalls, stuck distributed leases, overdue lifecycle transitions (scheduled cancellations, grace periods).
* **MEDIUM**: Missing invoice records, orphaned dunning recovery cases after manual cancellation.
* **LOW**: Informational or minor projection variances that do not impact access or funds.
