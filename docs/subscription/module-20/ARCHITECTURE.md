# Module 20 — Subscription Reconciliation & Lifecycle Recovery Engine: Architecture

## 1. Executive Summary

Module 20 provides an enterprise-grade, financial-grade subscription reconciliation and automated recovery engine for the HirrApp platform. It continuously audits multi-domain state across payment gateways, local payment attempts, subscription lifecycles, billing renewals, invoices, entitlement projections, dunning recovery workflows, and durable webhook deliveries.

The reconciliation engine strictly enforces separation of **detection** from **mutation**. Discrepancies are classified with structured severities (`LOW`, `MEDIUM`, `HIGH`, `CRITICAL`), evaluated against authoritative evidence, and resolved through safe, idempotent domain operations or escalated for authorized Super Admin review.

---

## 2. Core Architecture Components

```mermaid
graph TD
    Scheduler[Reconciliation Scheduler / 30m Cron] --> Orchestration[ReconciliationOrchestrationService]
    AdminUI[Super Admin Reconciliation Console] --> AdminController[ReconciliationAdminController]
    AdminController --> Orchestration
    
    Orchestration --> Detection[DiscrepancyDetectionService]
    Detection --> CandidateDiscovery[Candidate Discovery & Rule Evaluation]
    CandidateDiscovery --> DiscrepancyRepo[(billing_reconciliation_discrepancies)]
    
    Orchestration --> PolicyEvaluator[Repair Eligibility Evaluator]
    PolicyEvaluator --> DryRunCheck{isDryRun?}
    
    DryRunCheck -- Yes (Dry Run) --> PersistRun[(billing_reconciliation_runs)]
    DryRunCheck -- No (Auto-Repair) --> RepairService[ReconciliationRepairService]
    
    RepairService --> GatewayInquiry[PaymentProviderRegistry & Adapters]
    RepairService --> ActivationSvc[SubscriptionActivationService]
    RepairService --> LifecycleSvc[SubscriptionLifecycleService]
    RepairService --> InvoiceSvc[InvoiceService / Immutable Snapshot]
    RepairService --> EntitlementSvc[EntitlementProvisioningService]
    RepairService --> CacheSync[Redis Invalidation]
    
    RepairService --> Audit[BillingSecurityAuditService]
    AdminUI --> ManualReview[Manual Review & Escalation Workflow]
    ManualReview --> Orchestration
```

### 2.1 Component Breakdown

1. **`ReconciliationScheduler`**:
   - Executes periodic sweeps every 30 minutes in bounded batches.
   - Non-overlapping lock preventing concurrent scheduled executions.
2. **`DiscrepancyDetectionService`**:
   - Discovers state across 6 business domains: Payment & Provider, Subscription Lifecycle, Renewal Occurrences, Invoices & Billing, Entitlements & Cache, Recovery & Webhooks.
   - Outputs strongly-typed `DiscrepancyCandidate` models with detection rule, severity, category, entity reference, evidence JSON, and repair eligibility.
3. **`ReconciliationOrchestrationService`**:
   - Manages execution lifecycles: `RUNNING` -> `COMPLETED` / `FAILED`.
   - Enforces `isDryRun`: in dry-run mode, discrepancies are persisted but zero mutations are dispatched to domain services.
   - Deduplicates findings: if an open discrepancy already exists for the entity and rule, it updates evidence without creating duplicate open issue records.
   - Governs manual review transitions: `RESOLVE`, `ESCALATE`, `IGNORE` with mandatory audit notes.
4. **`ReconciliationRepairService`**:
   - Executes policy-governed idempotent repairs using established domain services (`SubscriptionActivationService`, `SubscriptionLifecycleService`, `EntitlementProvisioningService`, `InvoiceRepository`).
   - Payment Gateway Inquiry: Interacts with provider adapters (`RazorpayAdapter`, `StripeAdapter`, `CashfreeAdapter`) through `PaymentProviderRegistry` to inspect upstream authorization without initiating new charges.
5. **`ReconciliationAdminController`**:
   - Secures operational APIs under `/api/super-admin/billing/reconciliation/*`.
   - RBAC enforced via `@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'FINANCE_ADMIN')")`.
6. **Super Admin Operational UI**:
   - Real-time KPI summary cards (Open, Critical, Manual Review, Repaired, Active Runs).
   - Filterable Discrepancy Queue table with direct actions: Evidence Inspection, Repair, Gateway Inquiry, Manual Resolve, Escalate, and Ignore.
   - Historical Reconciliation Runs log with status badges and dry-run indicators.
   - Modal dialogs for on-demand scoped runs and comprehensive JSON evidence inspection.

---

## 3. Authoritative State Matrix

| Discrepancy Domain | Authority Source | Fallback / Repair Strategy |
| :--- | :--- | :--- |
| **Payment Outcome** | Payment Gateway Server API via `PaymentProviderAdapter` | Never guess or invent payment state. If gateway is unreachable, keep discrepancy in `INVESTIGATING` / `UNRESOLVED`. |
| **Local Payment Transaction** | Durable `PaymentTransactionEntity` with cryptographic signature | Unverified payments cannot be auto-repaired. Flagged as `CRITICAL` + `MANUAL_REVIEW_REQUIRED`. |
| **Subscription Status** | Validated lifecycle history & verified payment records | If verified payment exists but subscription is inactive, activate idempotently via `SubscriptionActivationService`. |
| **Renewal Leases** | Distributed database lock lease timestamp | Reset expired processing leases (>10 mins) back to `PENDING` so renewal worker can resume safely. |
| **Invoices** | Immutable invoice record linked to payment transaction | Generate missing invoice using exact stored payment amount, currency, and customer reference. |
| **Entitlements** | Centralized `SubscriptionPlanEntity` capabilities | Re-evaluate plan entitlements and write to `SubscriptionEntitlementEntity`, evicting stale Redis cache keys. |
| **Lifecycle Due Dates** | Contractual period end / grace period end timestamps | Overdue scheduled cancellations and grace period expirations are finalized via `SubscriptionLifecycleService`. |
