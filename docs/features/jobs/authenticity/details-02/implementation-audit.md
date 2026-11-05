# MODULE 46: BILLING, PAYMENTS, SUBSCRIPTIONS & ENTITLEMENT ENFORCEMENT
## INITIAL REPOSITORY AUDIT & GAP ANALYSIS REPORT

**Audit Date:** 2026-10-25  
**Auditor:** Principal Software Architect & Financial Systems Specialist  
**Repository:** `careertrack-backend` (HirrApp)  
**Target Module:** Module 46 of 57  

---

### 1. Executive Summary

A comprehensive repository audit was conducted across Maven configuration, JPA entities, database repositories, core business services, REST controllers, security guards, frontend templates, and test suites. HirrApp has established extensive foundations for billing, payments, subscription lifecycle, and entitlement management across Modules 28, 32, and 45. However, several critical integration gaps, commercial rule discrepancies, and concurrency edge cases require canonical alignment:

1. **Commercial Rule Discrepancy:**
   - Previous implementations contained scattered fallbacks (e.g. Free: 5 active jobs, Starter: 15, Pro: 50 in `PlanLimits.java` and `EntitlementService.java`).
   - The authoritative Module 46 specification establishes:
     - **Free:** 1 Total Posting Allowance, 1 Maximum Concurrent Active Job.
     - **Premium:** 15 Total Posting Allowance, 5 Maximum Concurrent Active Jobs (approved canonical value within the 5–7 range).
     - **Pro:** 30 Total Posting Allowance, 15 Maximum Concurrent Active Jobs (approved canonical value within the 15–20 range).
     - **Enterprise:** Unlimited postings and concurrent active jobs.
2. **Dual-Quota Posting Enforcement:**
   - `CompanyJobServiceImpl` previously only verified concurrent active job counts (`status == 'ACTIVE'`).
   - Module 46 requires backend enforcement of both:
     - (a) Total posting allowance (cumulative jobs created or published in billing cycle).
     - (b) Maximum concurrent active jobs.
3. **Concurrency-Safe Atomic Enforcement:**
   - Preventing race conditions when concurrent requests create/publish jobs requires atomic checks and transactional consistency.
4. **Tenant Isolation & Zero Ambient Tenancy:**
   - All subscription and billing operations must strictly enforce `companyId` / `userId` isolation through `BillingOwnershipGuard` and Spring Security pre-authorizations.
5. **Database Safety Constraint:**
   - **MANDATORY:** Zero connections, migrations, queries, or tests against PostgreSQL on port 5432. All integration testing runs against isolated in-memory test databases (H2 in PostgreSQL compatibility mode) or mocks.

---

### 2. Component Inventory & Canonical Mapping

| Functional Area | Canonical Components | Audit Assessment |
|---|---|---|
| **Subscription Plans & Catalog** | `SubscriptionPlanEntity`, `PlanVersionEntity`, `PlanCatalogService`, `PlanCatalogServiceImpl`, `PlanCatalogController`, `CanonicalAdminPlanController` | Robust versioned catalog exists. Needs alignment of tier limits to Free (1/1), Premium (15/5), Pro (30/15). |
| **Subscription Lifecycle** | `SubscriptionEntity`, `SubscriptionStatus`, `SubscriptionLifecycleManager`, `SubscriptionPlanChangeService`, `CanonicalSubscriptionController` | Validated state machine: `ACTIVE`, `PAST_DUE`, `SUSPENDED`, `CANCEL_SCHEDULED`, `CANCELLED`, `EXPIRED`. Immediate and scheduled changes supported. |
| **Payment Orders & Checkout** | `PaymentTransactionEntity`, `CheckoutSessionEntity`, `PaymentOrchestrationService`, `CustomerCheckoutController`, `RazorpayHelperService` | Server-side price calculation, HMAC SHA256 verification, fail-closed credentials handling. |
| **Webhooks & Idempotency** | `PaymentWebhookController`, `WebhookIngestionServiceImpl`, `WebhookEventProcessingServiceImpl`, `BillingWebhookEventEntity`, `IdempotencyService` | Durable receipting, HMAC signature validation, duplicate event suppression, payload size limit (256KB). |
| **Invoices & Receipts** | `InvoiceEntity`, `InvoiceItemEntity`, `InvoiceDocumentEntity`, `InvoiceOrchestrationService`, `InvoiceCustomerController` | Immutable financial history, decimal currency arithmetic (`BigDecimal`), PDF document generation, strict IDOR protection. |
| **Refunds & Adjustments** | `RefundEntity`, `RefundOrchestrationService`, `RefundCustomerController`, `RefundAdminController` | Full and partial refunds, idempotency protection, gateway state tracking. |
| **Entitlement Evaluation** | `EntitlementEvaluationServiceImpl`, `EntitlementService`, `FeatureEntitlementMatrixService`, `WorkspaceUsageServiceImpl` | Multi-tier evaluation: overrides -> active subscription entitlements -> plan catalog limits. Needs dual-quota support for postings. |
| **Job Posting Enforcement** | `CompanyJobServiceImpl`, `JobServiceImpl`, `EntitlementService` | Active job check implemented; needs total posting allowance verification and concurrency hardening. |
| **Reconciliation** | `ReconciliationAdminController`, `ReconciliationOrchestrationService`, `ReconciliationRunEntity` | Automated run scheduling, discrepancy classification, aging reports, audit trail. |
| **Frontend Experience** | `app/company-owner/business/subscription-billing/`, `invoices/`, `app/user/upgrade/` | Real-time plan loading, proration preview, checkout integration, usage progress bars. |

---

### 3. Identified Gaps and Implementation Roadmap

1. **Gap G1 — Plan Quota Alignment:** Update `PlanLimits.java`, `EntitlementService.java`, and `WorkspaceUsageServiceImpl.java` to enforce the authoritative limits:
   - Free: 1 allowance, 1 active job.
   - Premium: 15 allowance, 5 active jobs.
   - Pro: 30 allowance, 15 active jobs.
2. **Gap G2 — Cumulative Posting Quota Check:** Extend `EntitlementService` to check both total lifetime/period job count and concurrent active job count during job creation and publishing in `CompanyJobServiceImpl`.
3. **Gap G3 — Concurrency Protection:** Ensure job creation and activation utilize atomic database counting or optimistic locking to prevent race condition quota breaches.
4. **Gap G4 — Frontend Validation & Display:** Verify company owner subscription and invoice UIs accurately render the approved plans and quota metrics without mock fallbacks.
5. **Gap G5 — Comprehensive Verification & Testing:** Execute unit, integration, concurrency, security, and regression tests ensuring zero usage of PostgreSQL port 5432.
