# Module 29 — Refund, Dispute, and Chargeback Handling

## 1. Executive Summary

Financial operations involving refunds, customer payment disputes, and credit card chargebacks require strict controls, immutable audit trails, and conservative entitlement adjustments. Module 29 integrates refund event handling and dispute compliance into the payment event processing pipeline, ensuring that revoked funds trigger proportionate and secure adjustments to subscription entitlements.

---

## 2. Refund Processing Model

Refunds can originate through two channels:
1. **Administrative Refund**: Initiated by a Super Admin via HirrApp's billing backoffice (`SuperAdminBillingService`).
2. **Provider Webhook Refund**: Initiated directly at the payment gateway (e.g. Razorpay dashboard) and propagated via `refund.processed` / `payment.refunded`.

### 2.1 Full vs Partial Refunds

```mermaid
flowchart TD
    Webhook[Refund Webhook / Admin Action] --> EvalType{Full or Partial?}
    
    EvalType -->|Full Refund| FullPath[Full Refund Path]
    FullPath --> SetTxn[Transaction Status -> REFUNDED]
    FullPath --> CancelSub[Immediate Subscription Cancellation]
    FullPath --> InvalCache[Flush Module 28 Entitlements]
    FullPath --> EmitOutbox[Emit SUBSCRIPTION_CANCELLED]
    
    EvalType -->|Partial Refund| PartPath[Partial Refund Path]
    PartPath --> SetTxnPart[Transaction Status -> PARTIALLY_REFUNDED]
    PartPath --> RecAudit[Record Financial Audit Entry]
    PartPath --> KeepSub[Maintain Subscription Until Cycle End]
```

- **Full Refund**: When 100% of the transaction amount is refunded, the customer has renounced paid service. The subscription status is immediately transitioned to `CANCELED`, `canceledAt` is recorded, and Module 28 Redis caches are invalidated, cutting off paid recruitment features immediately.
- **Partial Refund**: Often granted for service credits, billing disputes, or negotiated adjustments. The subscription remains active for the duration of the prepaid cycle, but an immutable audit entry is created in `billing_audit_logs`.

---

## 3. Dispute & Chargeback Management

Chargebacks and disputes occur when a cardholder contests a charge through their issuing bank (e.g., unrecognized transaction, unauthorized subscription charge).

### 3.1 Dispute Lifecycle Events

| Provider Event Type | Meaning | System Response |
|---|---|---|
| `dispute.created` | Customer filed a formal dispute with issuing bank. | Event flagged with status `RECONCILIATION_REQUIRED`. Failure category set to `DISPUTE_OPENED`. An operational compliance review ticket is created. |
| `dispute.won` | Bank accepted merchant evidence; dispute resolved in merchant favor. | Flag cleared; subscription remains in current state. |
| `dispute.lost` | Bank ruled in cardholder favor; funds clawed back. | Subscription transitioned to `CANCELED` (immediate). Module 28 caches invalidated. Customer account flagged for fraud/risk review. |

### 3.2 Quarantine & Fail-Closed Guard
To prevent malicious automated abuse during an open dispute:
- Webhook events flagged `RECONCILIATION_REQUIRED` do not allow automated plan upgrades or renewal renewals.
- The company billing dashboard displays an administrative notification: *"Billing inquiry under review. Please contact support."*
- Recruitment data (applications, scorecards, pipeline history) is preserved, but access to premium features (`ADVANCED_SCREENING`, `INTERVIEW_EVALUATION_SCORECARDS`, `OFFER_MANAGEMENT`, `CANDIDATE_RECRUITER_MESSAGING`, `RECRUITMENT_ANALYTICS`) is frozen if the dispute is lost.

