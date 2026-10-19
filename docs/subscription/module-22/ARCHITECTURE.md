# HirrApp Module 22: Invoice Generation & Immutable Financial Snapshot Engine — Architecture

## 1. System Overview

Module 22 implements the enterprise-grade invoice generation and immutable financial snapshot engine for HirrApp. In contrast to ephemeral view-layer billing receipts, Module 22 establishes an authoritative, durable double-entry financial record for every billable subscription purchase, renewal, upgrade/downgrade adjustment, proration, and add-on transaction.

Every issued invoice captures an immutable serialized snapshot of seller legal metadata, customer profile data, itemized lines, discounts, taxes, and financial totals at the precise moment of finalization. Subsequent modifications to the product catalog, plan pricing tiers, user legal profiles, or global tax configurations have zero effect on issued invoices.

---

## 2. High-Level Component Architecture

```
                       +---------------------------------------+
                       |           Triggering Event            |
                       | (Checkout, Renewal, Upgrade, Webhook) |
                       +---------------------------------------+
                                           |
                                           v
+-----------------------------------------------------------------------------------+
|                           InvoiceOrchestrationService                             |
|                                                                                   |
|  1. Idempotency Check: findByIdempotencyKey / findByBillingEventTypeAndBusinessId |
|     (If existing -> return durable record immediately)                            |
|                                                                                   |
|  2. Atomic Sequence Generation: INV-YYYYMM-XXXXX (via PESSIMISTIC_WRITE lock)     |
|                                                                                   |
|  3. Server-Authoritative Calculation: InvoiceCalculationService                   |
|     (RoundingMode.HALF_UP, gross, line discounts, taxable subtotal, tax breakdown)|
|                                                                                   |
|  4. Line Item & Entity Persistence: billing_invoices & billing_invoice_lines      |
|                                                                                   |
|  5. Snapshot Generation: InvoiceSnapshotService -> Serialized snapshot_json       |
|                                                                                   |
|  6. Pure Java PDF-1.4 Rendering: InvoicePdfGenerator -> SHA-256 Document Hash    |
|                                                                                   |
|  7. Audited Event Log: BillingAuditLogRepository                                  |
+-----------------------------------------------------------------------------------+
       |                                       |                               |
       v                                       v                               v
+------------------+                 +-------------------+          +--------------------+
| Customer Portal  |                 | Super Admin Ops   |          | Module 21 Refunds  |
| - Detail Modal   |                 | - KPI Metrics     |          | - Paid tracking    |
| - PDF Download   |                 | - Filtered List   |          | - Amount refunded  |
| - IDOR Guard     |                 | - Safe Voiding    |          | - Invariant total  |
+------------------+                 +-------------------+          +--------------------+
```

---

## 3. Key Design Principles

1. **Zero Catalog Drift (Immutability)**:
   Invoices store an authoritative snapshot JSON document (`snapshot_json`) preserving unit prices, product names, seller legal credentials, and customer tax registrations at issuance time.

2. **Durable, Atomic Concurrency (Sequential Numbering)**:
   Numbering follows the format `INV-YYYYMM-XXXXX` (e.g. `INV-202610-00043`), backed by the atomic sequence table `billing_invoice_sequences` using `PESSIMISTIC_WRITE` locking with `REQUIRES_NEW` transaction propagation.

3. **Strict Business Event Idempotency**:
   Logical billing events identify invoices via `billing_event_type` + `business_event_id` and unique `idempotency_key`. Retried webhooks or jobs reliably return the existing invoice record without duplicate line items or numbering collisions.

4. **Zero-Dependency PDF-1.4 Binary Generator**:
   Documents are rendered into pure-Java PDF-1.4 binary streams directly from the immutable financial snapshot. Each document computes a SHA-256 integrity hash (`document_hash`), enabling deterministic reproduction without external library vulnerabilities.

5. **Multi-Tenant Isolation & IDOR Protection**:
   `BillingOwnershipGuard` strictly validates user and company tenancy on every customer endpoint. Unauthorized cross-tenant access attempts trigger a logged `TenantAccessViolationException`.

6. **Decoupled Financial Invariants (Refund & Payment Tracking)**:
   Payments update `amount_paid` and `payment_status` without altering historical line items. Module 21 refunds increment `amount_refunded` and recalculate `amount_due` while preserving original invoice totals intact.
