# MODULE 46: PAYMENT & SUBSCRIPTION RECONCILIATION

**System:** HirrApp Billing Platform  
**Component:** `ReconciliationOrchestrationService`, `ReconciliationAdminController`  
**Status:** Authoritative Specification  

---

## 1. Reconciliation Overview

Payment reconciliation ensures financial integrity by systematically identifying and safely resolving discrepancies between HirrApp's internal ledger and external payment gateways (Razorpay, Stripe).

Reconciliation operates across two execution models:
1. **Automated Scheduled Runs:** Nightly cron jobs that compare unsettled transactions and aging pending payments.
2. **On-Demand Admin Runs:** Triggered by authorized finance operators via `POST /api/super-admin/billing/reconciliation/runs`.

---

## 2. Discrepancy Classification

| Discrepancy Code | Scenario | Authoritative Evidence | Deterministic Correction Policy |
|---|---|---|---|
| `GATEWAY_PAID_INTERNAL_PENDING` | Webhook dropped or delayed; provider reports charge captured. | Gateway reports `captured: true`, matching order ID and amount. | Update transaction to `SUCCEEDED`, activate subscription entitlements, emit audit log. |
| `AMOUNT_MISMATCH` | Internal transaction amount differs from gateway charged amount. | Gateway returns mismatched amount. | **Flagged for Manual Review.** Never automatically charge or credit customer without finance review. |
| `CURRENCY_MISMATCH` | Currency code discrepancy (e.g. USD vs INR). | Gateway currency differs from system plan currency. | **Flagged for Manual Review.** Suspends transaction until investigation concludes. |
| `SUBSCRIPTION_INACTIVE_PAYMENT_SUCCEEDED` | Payment succeeded but subscription activation failed or timed out. | Transaction is `SUCCEEDED`, but `SubscriptionEntity` is missing or `PENDING`. | Idempotently provision subscription and activate plan quotas (`SubscriptionActivationGuard`). |
| `REFUND_PENDING_GATEWAY_SETTLED` | Gateway processed refund but webhook was delayed. | Gateway returns refund status `processed`. | Authoritatively finalize refund as `SUCCEEDED` and adjust invoice balance. |

---

## 3. Safe Execution Invariants

1. **Deterministic Resolution Only:** The system automatically repairs state **only** when unambiguous cryptographic or API proof exists from the payment gateway.
2. **Never Initiate Real Charges/Refunds During Verification:** Reconciliation strictly inspects and aligns state; it never initiates unapproved charges.
3. **Immutable Audit Evidence:** Every reconciliation run generates a permanent `ReconciliationRunEntity` record documenting total inspected records, matched counts, identified discrepancies, and resolution logs.
