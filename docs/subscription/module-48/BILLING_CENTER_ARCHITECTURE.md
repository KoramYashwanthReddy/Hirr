# HirrApp Module 48: Billing Center & Financial Architecture

## 1. Executive Summary

Module 48 implements the production-oriented Customer Billing History, Transactions & Invoice Center for HirrApp. It unifies historical invoice snapshots, PDF document downloads, payment transaction tracking, refund workflows, and credit ledger balances for both individual candidates and organization administrators.

All financial balances, historical line items, amounts due, and payment statuses are strictly server-authoritative. The UI never computes financial totals from raw numbers in JavaScript.

---

## 2. Architecture & Data Flow

```
+---------------------------------------------------------------------------------------------------+
|                                  Customer Billing Center UI                                       |
|  - Candidate Portal: /app/user/billing/index.html & billing.js                                    |
|  - Company Invoices: /app/company-owner/business/invoices/                                        |
|  - Deep-linked from Subscription Center (/app/user/subscription/index.html)                       |
+---------------------------------------------------------------------------------------------------+
                                            | (REST / JSON + JWT Bearer)
                                            v
+---------------------------------------------------------------------------------------------------+
|                                 API & Security Gateway Layer                                      |
|  - BillingOwnershipGuard: assertCanAccessInvoice, assertCanAccessTransaction,                     |
|                           assertCanAccessBillingAccount, assertCompanyAccess                      |
|  - InvoiceCustomerController (/api/v1/billing/customer/invoices)                                  |
|      * GET  /                                (List authorized invoices with pagination & status)  |
|      * GET  /{invoiceId}                     (Itemized immutable invoice snapshot)                |
|      * GET  /{invoiceId}/download            (Stream official PDF with Content-Disposition)       |
|      * GET  /{invoiceId}/document            (Document generation metadata & status)              |
|      * POST /{invoiceId}/resend              (Queue notification email resend)                    |
|  - TransactionCustomerController (/api/v1/billing/customer)                                       |
|      * GET  /transactions                    (Safe payment transaction history, secrets redacted) |
|      * GET  /transactions/{id}               (Safe transaction details)                           |
|      * GET  /overview                        (Server-authoritative billing overview & metrics)    |
|  - RefundCustomerController (/api/v1/billing/refunds)                                             |
|      * GET  /history                         (Authorized customer refund records)                 |
|      * POST /request                         (Submit customer refund request)                     |
|  - CreditCustomerController (/api/v1/billing/customer/credits)                                    |
|      * GET  /balance                         (Available account credit balance)                   |
|      * GET  /history                         (Immutable credit ledger entries)                    |
+---------------------------------------------------------------------------------------------------+
                                            |
                                            v
+---------------------------------------------------------------------------------------------------+
|                                 Service & Document Engine                                         |
|  - InvoiceOrchestrationService: Immutable snapshot generation, status tracking, refund ledger     |
|  - InvoiceDocumentManagementService & InvoicePdfGenerator: PDF binary rendering & SHA-256 hash     |
|  - PaymentOrchestrationService & PaymentVerificationService: Verified transactions                |
|  - RefundOrchestrationService & CreditBalanceService: Concurrency-protected adjustments            |
+---------------------------------------------------------------------------------------------------+
                                            |
                                            v
+---------------------------------------------------------------------------------------------------+
|                                Persistence & Storage Layer                                        |
|  - billing_invoices: Immutable financial snapshots, amounts paid, amounts due                     |
|  - billing_invoice_documents: Document storage refs, SHA-256 hashes, generation timestamps        |
|  - billing_payment_transactions: Audited provider transactions                                    |
|  - billing_refunds & billing_financial_ledger_entries: Full audit history                         |
+---------------------------------------------------------------------------------------------------+
```

---

## 3. Financial Correctness Principles

1. **Immutable Snapshots**: Once an invoice is finalized, subsequent administrative plan price changes do not alter historical invoice records or totals.
2. **Server-Authoritative Balances**: Outstanding amounts are calculated strictly by summing `amountDue` on valid (non-void) unpaid invoices on the server.
3. **Sensitive Credential Protection**: Payment transaction responses expose order and payment IDs required for customer support, but strictly redact provider signatures, raw webhook JSON payloads, and internal fraud signals.
4. **Distinction of Reversals & Credits**: Customer refunds are explicitly linked to original transactions with explicit status (`SUCCEEDED`, `PROCESSING`, `FAILED`). Account credit ledger entries are tracked as separate promotional or balance debits.
