# Module 51 — Super Admin Subscription Operations Console Architecture

## 1. Executive Summary

Module 51 introduces a production-ready, centralized **Super Admin Subscription Operations Console** for HirrApp. Built to govern mission-critical enterprise SaaS billing, payments, lifecycle states, dunning, reconciliation, webhooks, and background jobs, this console provides authorized platform operators with 360-degree operational visibility and safe, strictly auditable administrative intervention workflows.

Rather than a detached prototype or mock dashboard, Module 51 directly integrates with canonical services across Modules 13, 14, 15, 17, 18, 19, 20, 21, 22, 26, 39, 41, and 43.

---

## 2. Architecture Map & Domain Integration

```mermaid
graph TD
    UI["Super Admin Operations Console UI<br/>(/app/superadmin/billing/operations/)"] -->|JWT Auth + ROLE_SUPER_ADMIN| REST["SuperAdminSubscriptionOperationsController<br/>(/api/super-admin/billing/operations)"]
    REST --> Service["SuperAdminSubscriptionOperationsServiceImpl"]

    subgraph "Core Domain Orchestrators"
        Service --> SubRepo["SubscriptionRepository & BillingAccountRepository"]
        Service --> PayOrch["PaymentOrchestrationService<br/>(Module 13 & 15)"]
        Service --> RecEngine["PaymentRecoveryService<br/>(Module 18 Dunning)"]
        Service --> WhService["WebhookEventProcessingService<br/>(Module 14 Webhooks)"]
        Service --> JobScheduler["BackgroundJobSchedulerService<br/>(Module 39 Scheduler)"]
        Service --> UsageRecon["UsageReconciliationService<br/>(Module 20 & 30)"]
        Service --> Entitlements["EntitlementEvaluationService<br/>(Module 26)"]
        Service --> AuditTrail["BillingAuditLogRepository<br/>(Module 43 Audit Chain)"]
    end
```

---

## 3. Operational Capabilities

| Domain | Console Page / View | Canonical Integration | Safety & Safeguards |
| :--- | :--- | :--- | :--- |
| **Operational Overview** | KPI metric cards & freshness indicator | Direct aggregation across repositories | Real-time counts, zero client-side fabrication |
| **Subscription Operations** | Searchable grid + 360° Drawer | `SubscriptionRepository`, `EntitlementEvaluationService` | Server-side pagination, full lifecycle history |
| **Payment Explorer** | Transaction Explorer table | `PaymentTransactionRepository`, `PaymentOrchestrationService` | Credential masking (`****`), unknown outcome flags |
| **Dunning & Recovery** | Recovery Case Queue | `PaymentRecoveryCaseRepository`, `PaymentRecoveryService` | Retry limits enforced, no synthetic success |
| **Financial Snapshots** | Invoices & Refunds tables | `InvoiceRepository`, `RefundRepository` | Invoices remain immutable legal snapshots |
| **Reconciliation** | Discrepancy queue | `UsageReconciliationLogRepository`, `UsageReconciliationService` | Audited manual resolution, no silent ledger edits |
| **Webhook Ingestion** | Webhook events table | `BillingWebhookEventRepository`, `WebhookEventProcessingService` | Idempotent replay, signature verification |
| **Background Jobs** | Job monitor grid | `BackgroundJobRepository`, `BackgroundJobSchedulerService` | Safe immediate re-queueing through scheduler |
| **Administrative Safety** | Action Confirmation Modal | `BillingAuditLogRepository` | Explicit confirmation required, immutable audit |

---

## 4. REST API Contract Specification

All endpoints are protected under `@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")`:

- `GET /api/super-admin/billing/operations/overview`: High-level operational KPI counts and freshness timestamp.
- `GET /api/super-admin/billing/operations/subscriptions`: Paginated subscription search with status and subscriber type filters.
- `GET /api/super-admin/billing/operations/subscriptions/{id}`: 360-degree comprehensive investigation detail.
- `GET /api/super-admin/billing/operations/payments`: Paginated payment transaction explorer with unknown-outcome detection.
- `GET /api/super-admin/billing/operations/recovery-cases`: Dunning recovery queue with retry eligibility checks.
- `GET /api/super-admin/billing/operations/refunds`: Authoritative refund records and customer request notes.
- `GET /api/super-admin/billing/operations/invoices`: Immutable official invoice documents.
- `GET /api/super-admin/billing/operations/reconciliation`: Ledger & usage reconciliation discrepancies queue.
- `GET /api/super-admin/billing/operations/webhooks`: Incoming payment provider webhook events and signature results.
- `GET /api/super-admin/billing/operations/jobs`: Background job scheduler state and dead-letter queue.
- `POST /api/super-admin/billing/operations/actions/execute`: Controlled, auditable sensitive administrative action execution.
