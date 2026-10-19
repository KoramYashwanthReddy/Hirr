# HirrApp Subscription Platform — Canonical Architecture

**Document Version:** 1.0.0  
**Module:** Module 01 — Subscription Platform Architecture & Existing-System Reconciliation  
**Deployment Model:** Enterprise Modular Monolith (Spring Boot 4.x / Java 21 / PostgreSQL / Redis)  

---

## 1. Architectural Model & Component Overview

The HirrApp Subscription Platform is structured as an enterprise-grade modular monolith. It provides high cohesion within domain modules, strict boundaries against external payment providers, zero-trust authorization, and transactional database integrity.

```text
HirrApp Customer and Administrative Interfaces
                       |
                Subscription API
                       |
          Authentication and Authorization
                       |
          Subscription Application Layer
                       |
        +--------------+--------------+
        |              |              |
   Plan Catalog    Subscription    Billing Account
        |           Lifecycle           |
        +--------------+--------------+
                       |
              Financial Boundaries
                       |
        +--------------+--------------+
        |              |              |
     Payments       Invoices        Refunds
        |              |              |
        +--------------+--------------+
                       |
          Entitlements and Usage
                       |
        +--------------+--------------+
        |              |              |
    Quotas          Company Billing  Audit
        |              |              |
        +--------------+--------------+
                       |
                PostgreSQL
                       |
          Durable Events and Jobs
                       |
                Redis Cache
```

### Component Implementation Classification

| Component Layer | Implementation Status | Responsible Code / Module |
|---|---|---|
| **Customer & Administrative UIs** | Existing & Verified | `static/app/superadmin/billing/`, `static/landing/pricing/`, `static/app/company-owner/` |
| **Subscription API & Routing** | Existing & Verified | `PlanCatalogController`, `SuperAdminBillingController`, `PaymentWebhookController` |
| **Auth & Zero-Trust Verification** | Existing & Verified | `SecurityConfig`, `JwtAuthenticationFilter`, `@PreAuthorize` |
| **Plan Catalog** | Existing & Verified | `SubscriptionPlanEntity`, `SubscriptionPlanRepository`, `SuperAdminBillingService` |
| **Subscription Lifecycle** | Existing & Hardened | `SubscriptionEntity`, `SubscriptionRepository`, `SuperAdminBillingService` |
| **Billing Account & Tenant Isolation**| Existing (Model) / Proposed (Aggregate) | `CompanyEntity`, `UserEntity`, Module 04 roadmap |
| **Payment Processing** | Contained (Fail-Closed) / Proposed (Adapter SPI) | `PaymentTransactionEntity`, `RazorpayHelperService`, Module 05 |
| **Invoices & Financial Records** | Existing & Verified | `InvoiceEntity`, `InvoiceRepository`, `SuperAdminBillingService` |
| **Refunds & Credit Notes** | Existing & Verified | `RefundEntity`, `RefundRepository`, `SuperAdminBillingService` |
| **Entitlements & Usage Quotas** | Existing & Verified | `EntitlementService`, `CreditLedgerEntity`, `AddonPurchaseEntity` |
| **Company Billing & Seats** | Existing & Verified | `SubscriptionRepository`, `SuperAdminBillingController` |
| **Centralized Audit & Compliance** | Existing & Verified | `BillingAuditLogEntity`, `BillingSecurityAuditServiceImpl` |
| **PostgreSQL Persistence** | Existing & Reconciled | `schema.sql` (10 billing tables), Spring Data JPA |
| **Durable Events & Scheduled Jobs** | Existing (Schedulers) / Proposed (Outbox) | `SubscriptionRenewalScheduler`, `BillingNotificationScheduler`, Module 06 |
| **Redis Cache** | Existing (Shared) / Proposed (Billing Cache) | `RedisConfig`, Module 29 |

---

## 2. Canonical Request & Lifecycle Flows

### Flow 1: Customer Retrieves Available Plans
* **Responsible Controller:** `PlanCatalogController.getPublicPlans()` (`GET /api/v1/plans`)
* **Service / Logical Domain:** Plan Catalog (`SuperAdminBillingService.getAllActivePlans()`)
* **Persistence Boundary:** Read-only transaction (`@Transactional(readOnly = true)`) querying `SubscriptionPlanRepository.findByAudienceAndStatusOrderByDisplayOrderAsc`
* **Security Requirements:** Public access (`permitAll()` in `SecurityConfig`). No authorization required.
* **Expected Failure Behavior:** If database is unreachable, returns HTTP 500 with standard `ApiResponse.error("Failed to retrieve subscription plans")`.

### Flow 2: Customer Views Their Current Subscription
* **Responsible Controller:** `SuperAdminBillingController.getActiveSubscription()` (`GET /api/super-admin/billing/active-subscription`) and Customer Billing Controller (`/api/company/{id}/subscription`)
* **Service / Logical Domain:** Subscription Lifecycle & Billing Account
* **Persistence Boundary:** Read-only query on `SubscriptionRepository.findByCompanyIdAndStatus` or `findByUserIdAndStatus`
* **Security Requirements:** Authenticated principal; role check (`COMPANY_OWNER`, `COMPANY_ADMIN`, or `SUPER_ADMIN`). Tenant ownership verified against authenticated JWT principal.
* **Expected Failure Behavior:** Unauthenticated returns HTTP 401. Unauthorized cross-tenant access returns HTTP 403 Forbidden with security alert logged.

### Flow 3: Authorized Company Owner Views Company Billing
* **Responsible Controller:** Company Billing Controller (`GET /api/company/{id}/billing/overview`)
* **Service / Logical Domain:** Company Billing & Entitlements
* **Persistence Boundary:** Read queries joining active `SubscriptionEntity`, plan limits, and usage counts.
* **Security Requirements:** Authenticated principal must have `ROLE_COMPANY_OWNER` or `ROLE_COMPANY_ADMIN` and matching `company_id` in token claims.
* **Expected Failure Behavior:** IDOR mismatch returns HTTP 403 with `TENANT_ISOLATION_VIOLATION` recorded in audit logs.

### Flow 4: Authorized Administrator Changes a Plan's Published Configuration
* **Responsible Controller:** `SuperAdminBillingController.createSubscriptionPlan()` / `updatePlanStatus()`
* **Service / Logical Domain:** Subscription Catalog Administration
* **Persistence Boundary:** Read-write transaction (`@Transactional`) writing to `billing_subscription_plans` and logging to `billing_audit_logs`.
* **Security Requirements:** `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")`. Principal captured for audit trail.
* **Expected Failure Behavior:** Duplicate plan code throws `IllegalArgumentException` (HTTP 400). Non-admin request rejected with HTTP 403.

### Flow 5: Subscription Lifecycle State Changes
* **Responsible Controller / Trigger:** Administrative action (`POST /subscriptions/{id}/status`), checkout completion, or renewal scheduler.
* **Service / Logical Domain:** Subscription Lifecycle
* **Persistence Boundary:** Atomic database transaction updating `billing_subscriptions.status`, cycle dates, and logging audit event.
* **Security Requirements:** Internal service call or admin-authenticated principal.
* **Expected Failure Behavior:** Invalid state transition throws domain exception. Database rollback prevents partial state persistence.

### Flow 6: Payment Provider Reports an Event (Webhook)
* **Responsible Controller:** `PaymentWebhookController.handleRazorpayWebhook()` (`POST /api/v1/webhooks/payments/razorpay`)
* **Service / Logical Domain:** Payment Processing & Ingestion
* **Persistence Boundary:** Webhook signature verification against `razorpay_webhook_secret`. In Module 06: durable write to `billing_webhook_events`.
* **Security Requirements:** Fail-closed signature validation. If secret is missing or signature invalid, request is rejected with HTTP 400 (`status: rejected`).
* **Expected Failure Behavior:** Invalid signature returns HTTP 400. Tampering attempts logged as security warnings.

### Flow 7: Subscription Entitlement Changes
* **Responsible Controller / Trigger:** Plan upgrade, downgrade, add-on purchase, or cancellation.
* **Service / Logical Domain:** Entitlements and Usage (`EntitlementService`)
* **Persistence Boundary:** Read-write transaction updating quota allowances and recording `CreditLedgerEntity` entries.
* **Security Requirements:** Authenticated billing domain operation.
* **Expected Failure Behavior:** Over-quota job postings or candidate reach-outs trigger `UsageLimitExceededException` (HTTP 402/403).

### Flow 8: An Invoice Becomes Available
* **Responsible Controller:** `SuperAdminBillingController.downloadInvoicePdf()` / `getInvoices()`
* **Service / Logical Domain:** Financial Records (`InvoiceRepository`)
* **Persistence Boundary:** Read query on `billing_invoices` by `invoice_number` or customer ID.
* **Security Requirements:** Customer viewing invoice must own the associated company or user account. Admin has global visibility.
* **Expected Failure Behavior:** Invoice not found returns HTTP 404. Unauthorized access returns HTTP 403.

### Flow 9: Background Job Processes a Subscription Lifecycle Task
* **Responsible Trigger:** Nightly cron (`0 0 1 * * ?`) via `SubscriptionRenewalScheduler` or notification retry via `BillingNotificationScheduler`.
* **Service / Logical Domain:** Infrastructure & Lifecycle Automation
* **Persistence Boundary:** Batch queries identifying subscriptions where `next_billing_date <= now()`.
* **Security Requirements:** System-level execution context with system actor logging.
* **Expected Failure Behavior:** Individual failure logs error, moves subscription to `IN_GRACE_PERIOD`, and dispatches notification without aborting the entire batch.

### Flow 10: Reconciliation Process Detects Inconsistent Records
* **Responsible Service:** Architecture status & financial reconciliation services.
* **Service / Logical Domain:** Operational Visibility & Audit
* **Persistence Boundary:** Cross-table consistency check between transactions, subscriptions, and provider settlement data.
* **Security Requirements:** Scheduled background task or Super Admin dashboard trigger (`GET /architecture-status`).
* **Expected Failure Behavior:** Inconsistencies flagged in administrative health dashboard and recorded as `WARNING` or `HIGH` security audit incidents.
