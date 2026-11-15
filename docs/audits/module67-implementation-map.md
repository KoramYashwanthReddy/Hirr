# Module 67 Implementation Map — Payment Failures, Invoices, Receipts & Transaction Investigation

**Module:** 67 of 120  
**Phase:** Phase 14 — Billing & Subscription Support  
**System:** Ultimate Enterprise Support System  
**Prerequisites:** Module 66 (Billing Support Service & Subscription Case Management)

## 1. Architectural Overview

Module 67 delivers a full-stack, enterprise-grade Payment Failures, Invoices, Receipts & Transaction Investigation capability. It empowers support engineers and billing specialists to inspect, diagnose, verify, and resolve issues with payments, invoices, receipts, and webhook events without altering authoritative financial ledgers or simulating money movement.

## 2. Component Deliverables

### A. Database Persistence
- Migration: `V278_1__support_payment_failures_invoices_receipts_and_transaction_investigation.sql`
- Tables:
  - `billing_payment_receipts`
  - `support_transaction_investigations`
  - `support_transaction_investigation_notes`
  - `support_transaction_investigation_events`
- Indexes on transaction reference, customer, subscription, invoice, receipt, status, category, discrepancy.

### B. Domain Entities & JPA Repositories
- `BillingPaymentReceiptEntity.java` & `BillingPaymentReceiptRepository.java`
- `SupportTransactionInvestigationEntity.java` & `SupportTransactionInvestigationRepository.java`
- `SupportTransactionInvestigationNoteEntity.java` & `SupportTransactionInvestigationNoteRepository.java`
- `SupportTransactionInvestigationEventEntity.java` & `SupportTransactionInvestigationEventRepository.java`

### C. Service Contracts & Implementations
- `PaymentTransactionInvestigationService`: Search, detail assembly, investigation lifecycle, case association.
- `PaymentFailureDiagnosisService`: Structured classification and safe recommendations.
- `TransactionStatusVerificationService`: Internal vs provider status reconciliation.
- `InvoiceReceiptVerificationService`: Invoice consistency and receipt verification/issuance.
- `TransactionRelationshipService`: Relationship graph and missing link detection.
- `PaymentWebhookInvestigationService`: Webhook event inspection and failure categorization.

### D. REST Controllers (`/api/v1/support/billing/**`)
- `PaymentTransactionInvestigationController`
- `InvoiceReceiptInvestigationController`
- `PaymentWebhookInvestigationController`

### E. Frontend UI & Client Integration
- `dashboard.html`: Transaction queue, filter toolbar, 7-tab inspector modal, 6 action modals.
- `dashboard.api.js`: 20+ client API functions with named exports.
- `dashboard.js`: State management, event handling, card masking, badge rendering.

### F. Security & Privacy Safeguards
- `SupportSecurityEvaluator`: `canViewTransactions`, `canInvestigateTransactions`, `canVerifyTransactions`, `canManageReceipts`, `canResolveTransactionInvestigation`.
- **Auditor Zero-Mutation Guard**: `SUPPORT_AUDITOR` and `SUPPORT_QUALITY_AUDITOR` are strictly prevented from mutating investigation records or creating receipts.
- `BillingSecretSanitizer`: PCI-DSS card masking (`****-****-****-1234`), CVV redaction, JWT/Bearer token redaction.

### G. Automated Verification
- JUnit 5 suite: `TransactionInvestigationServiceTest.java` (10 unit & security test cases).
- Node test suite: `frontend/tests/module67-payment-failure-transaction-investigation.test.mjs` (20 acceptance criteria).

