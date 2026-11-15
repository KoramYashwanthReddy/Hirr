# Module 128 — Financial Transaction Integrity, Idempotency & Reconciliation Management
## Implementation Map & Financial Governance Specification

**Project:** HirrApp Ultimate Enterprise Support System  
**Phase:** 26 — Continuous Compliance, Automated Auditing & Enterprise Governance  
**Module:** 128 — Financial Transaction Integrity, Idempotency & Reconciliation Management  
**Catalog:** `src/main/resources/architecture/financial-transaction-integrity-idempotency-reconciliation-catalog.json`  

---

## 1. Executive Summary & Purpose

Module 128 establishes a resilient, auditable, and idempotent financial management architecture for the HirrApp platform. Built on the actual subscription, payment orchestration, and webhook foundations, Module 128 ensures that:
- Every financial calculation uses exact monetary precision (`BigDecimal`, `NUMERIC(14,4)`).
- Prices, tiers, and checkout balances are derived solely from trusted backend sources.
- Operations are strictly idempotent, preventing duplicate charges, double entitlements, or race-condition overwrites.
- Provider webhooks enforce cryptographic signature verification (HmacSHA256) and handle out-of-order event sequencing.
- Refunds and adjustments enforce mathematical boundaries (refund amount cannot exceed captured amount minus prior refunds).
- Discrepancies between internal transactions and external provider statements are identified, categorized, and resolved via bounded reconciliation runs.
- `ROLE_SUPPORT_AUDITOR` principals are bound by the Auditor Zero-Mutation Guard.

---

## 2. Invariant Traceability & Enforcement Matrix

| Invariant Code | Invariant Name | Architectural Specification | Enforcement Point |
|---|---|---|---|
| `INV-FIN-01` | Exact Monetary Precision & Currency Integrity | All monetary calculations use `BigDecimal` with explicit `HALF_EVEN` rounding and PostgreSQL `NUMERIC(14,4)` columns. Floating-point arithmetic is barred. | `app_financial_transactions.amount`, `BigDecimal` handling |
| `INV-FIN-02` | Server-Side Authoritative Pricing & Anti-Tamper Guard | Subscription prices and entitlement rules originate exclusively from authoritative server plans. Client-supplied price modifications are rejected. | `FinancialTransactionServiceImpl.initiateTransaction()`, server catalog |
| `INV-FIN-03` | Strict Validated Payment State Machine | Payment lifecycle transitions enforce a directed acyclic graph. Browser redirects or client signals cannot mark a transaction `CAPTURED`. | `FinancialTransactionServiceImpl.VALID_TRANSITIONS`, `updateTransactionStatus()` |
| `INV-FIN-04` | Multi-Tier Idempotency & Database Duplicate Protection | Financial operations require stable idempotency keys with SHA-256 request hashing. Duplicate requests return cached responses or in-flight locks. | `app_financial_idempotency_keys`, `FinancialTransactionServiceImpl.processWithIdempotency()` |
| `INV-FIN-05` | Cryptographic Webhook Signature Verification & Out-of-Order Resiliency | Incoming webhooks verify cryptographic signatures and timestamps, ignoring stale or regressive state events. | `app_financial_webhook_events`, `FinancialTransactionServiceImpl.processWebhookEvent()` |
| `INV-FIN-06` | Entitlement Synchronization & Double-Credit Prevention | Entitlement grants occur strictly on verified `CAPTURED` state. Duplicate webhook deliveries do not extend subscription durations. | `FinancialTransactionServiceImpl.synchronizeEntitlements()` |
| `INV-FIN-07` | Controlled Refund & Compensating Adjustment Governance | Refunds validate that `refund_amount <= (captured_amount - refunded_amount)`. Adjustments generate compensating ledger entries without history mutation. | `app_financial_refund_operations`, `app_financial_adjustments` |
| `INV-FIN-08` | Dual-Source Reconciliation Engine & Auditor Zero-Mutation Guard | Automated engine compares internal records against provider telemetry. Auditors have read-only access without mutation capabilities. | `app_financial_reconciliation_runs`, `app_financial_reconciliation_records`, `SupportSecurityEvaluator` |

---

## 3. Validated Payment Lifecycle State Machine

```mermaid
stateDiagram-v2
    [*] --> CREATED: Checkout Initialized
    CREATED --> INITIATED: Order Created with Provider
    INITIATED --> PENDING: Payment Submitted by User
    PENDING --> AUTHORIZED: Provider Authorization Hold
    PENDING --> CAPTURED: Direct Provider Capture
    AUTHORIZED --> CAPTURED: Funds Captured & Verified
    PENDING --> FAILED: Provider Decline / Timeout
    INITIATED --> CANCELLED: User Abandonment
    CAPTURED --> REFUND_PENDING: Refund Requested
    REFUND_PENDING --> PARTIALLY_REFUNDED: Partial Amount Refunded
    REFUND_PENDING --> REFUNDED: Full Balance Refunded
    PARTIALLY_REFUNDED --> REFUNDED: Remainder Refunded
    PENDING --> REQUIRES_REVIEW: Ambiguous / Timeout State
    FAILED --> REQUIRES_REVIEW: Discrepancy Observed
```

---

## 4. Reconciliation Outcomes & Discrepancy Classification

| Outcome Code | Meaning | Remediation Path |
|---|---|---|
| `MATCHED` | Internal transaction matches provider record perfectly in amount, currency, and status. | None required (Healthy). |
| `INTERNAL_RECORD_MISSING` | Provider reports a capture or refund not recorded in HirrApp's internal ledger. | Operator review to ingest or reconcile missing transaction. |
| `PROVIDER_RECORD_MISSING` | HirrApp records payment as captured, but provider has no corresponding record. | Immediate investigation for false-capture signal or sandbox mismatch. |
| `AMOUNT_MISMATCH` | Internal amount differs from provider captured amount. | Financial adjustment or partial refund correction. |
| `CURRENCY_MISMATCH` | Internal currency differs from provider transaction currency. | Currency conversion audit and operator review. |
| `STATUS_MISMATCH` | Internal status differs from verified provider status (e.g. pending vs captured). | Automated state synchronization if provider is authoritative. |
| `REFUND_MISMATCH` | Refund recorded internally but unconfirmed by provider, or vice-versa. | Provider refund inquiry or reversal. |
| `DUPLICATE_REFERENCE` | Same provider transaction reference linked to multiple internal orders. | Entitlement de-duplication and fraud review. |
| `PENDING_PROVIDER_CONFIRMATION` | Transaction is in-flight or under provider clearing review. | Scheduled retry. |
| `MANUAL_REVIEW_REQUIRED` | Complex anomaly requiring human dispute intervention. | Escalated to financial operations team. |
| `RESOLVED` | Discrepancy investigated and formal compensating adjustment recorded. | Closed audit record. |

