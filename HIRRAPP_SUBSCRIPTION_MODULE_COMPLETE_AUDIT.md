# HirrApp Subscription Module Complete Audit

**Audit date:** 2026-10-17 (Asia/Calcutta)  
**Repository:** `careertrack-backend`  
**Scope:** Subscription, billing, pricing, payment, entitlement, invoice, refund, notification, Redis, security, and directly related UI code only.

## Table of contents

- [1. Executive Summary](#1-executive-summary)
- [2. Audit Scope and Exclusions](#2-audit-scope-and-exclusions)
- [3. Repository Coverage and Methodology](#3-repository-coverage-and-methodology)
- [4. Subscription Architecture Overview](#4-subscription-architecture-overview)
- [5. Actual Subscription Module Count](#5-actual-subscription-module-count)
- [6. Subscription Model and Entity Inventory](#6-subscription-model-and-entity-inventory)
- [7. Individual Model Analysis](#7-individual-model-analysis)
- [8. Subscription Database Relationships](#8-subscription-database-relationships)
- [9. Database Integrity Assessment](#9-database-integrity-assessment)
- [10. Subscription Frontend Page Registry](#10-subscription-frontend-page-registry)
- [11. Individual Subscription UI Audit](#11-individual-subscription-ui-audit)
- [12. Subscription Button and Form Audit](#12-subscription-button-and-form-audit)
- [13. Frontend-to-Backend API Mapping](#13-frontend-to-backend-api-mapping)
- [14. Subscription API Inventory](#14-subscription-api-inventory)
- [15. Backend Service and Business Logic Analysis](#15-backend-service-and-business-logic-analysis)
- [16. Subscription Lifecycle and State Machines](#16-subscription-lifecycle-and-state-machines)
- [17. Authentication and Authorization](#17-authentication-and-authorization)
- [18. Tenant Isolation and Ownership Security](#18-tenant-isolation-and-ownership-security)
- [19. Pricing and Payment Integrity](#19-pricing-and-payment-integrity)
- [20. Redis and Subscription Cache Consistency](#20-redis-and-subscription-cache-consistency)
- [21. Subscription Billing and Payment Integration](#21-subscription-billing-and-payment-integration)
- [22. Invoices, Renewals, Cancellations, and Refunds](#22-invoices-renewals-cancellations-and-refunds)
- [23. Subscription Events and Background Jobs](#23-subscription-events-and-background-jobs)
- [24. Subscription Audit Logging](#24-subscription-audit-logging)
- [25. Subscription Testing and Verification](#25-subscription-testing-and-verification)
- [26. Security Findings Register](#26-security-findings-register)
- [27. Functional Defects and Integration Gaps](#27-functional-defects-and-integration-gaps)
- [28. Current Subscription Architecture Diagrams](#28-current-subscription-architecture-diagrams)
- [29. Implementation Status and Module Counts](#29-implementation-status-and-module-counts)
- [30. Subscription Readiness Scorecard](#30-subscription-readiness-scorecard)
- [31. Prioritized Implementation Roadmap](#31-prioritized-implementation-roadmap)
- [32. Recommended Improvements](#32-recommended-improvements)
- [33. Subscription Production-Readiness Checklist](#33-subscription-production-readiness-checklist)
- [34. Final Findings](#34-final-findings)
- [35. Appendix: Subscription File Evidence Index](#35-appendix-subscription-file-evidence-index)

## 1. Executive Summary

The repository contains a substantial billing package, but the customer-facing subscription path is incomplete. The strongest implementation is the super-admin billing dashboard and its persistence layer. The weakest areas are customer checkout integration, provider-authoritative recurring billing, webhook event processing, tenant-scoped customer billing APIs, and production-grade invoice delivery.

**Counts found:** 11 functional modules; 10 subscription-related JPA entities/tables; 9 enums; 10 repositories; 9 billing services/service interfaces; 3 controllers; 3 billing DTOs; 2 scheduled jobs; 11 billing test classes; 5 primary subscription/billing UI pages; and 35 verified controller endpoint mappings overall (34 non-webhook mappings plus 1 webhook mapping).

**Implementation classification:** partially implemented / not production-ready.

Most important confirmed risks:

- `verifyPayment` treats an empty Razorpay secret as successful verification (`SuperAdminBillingService.java:368-374`).
- The public security configuration permits all payment webhook routes and the webhook processor only validates a signature when a secret is configured; valid events are logged and returned but do not update transactions or subscriptions (`SecurityConfig.java:120-124`; `SuperAdminBillingService.java:1060-1078`).
- Renewal processing creates a `SUCCEEDED` Razorpay transaction with synthetic provider IDs and no provider charge (`SuperAdminBillingService.java:1300-1321`).
- Plan/customer identifiers are accepted from request bodies; order creation defaults `customerId` to `1` (`SuperAdminBillingController.java:146-165`).
- There are no JPA foreign-key relationships, unique active-subscription constraints, optimistic locks, or subscription-specific cache invalidation mechanisms evident in the audited model/repository code.
- Invoice download is hard-coded text with a fixed amount/customer and is served as `.txt`, despite the UI describing it as a PDF (`SuperAdminBillingController.java:217-245`).

No application source, configuration, migration, or environment file was modified. Only this report was created.

## 2. Audit Scope and Exclusions

Inspected billing entities, repositories, services, controllers, configuration, payment helper, schedulers, notifications, entitlement enforcement, billing tests, `schema.sql`, application YAML, and subscription-related HTML/JS/CSS/routes. Shared security and Redis configuration was inspected only where it affects billing.

Excluded unrelated recruitment, candidate, job, calendar, recommendation, and integration functionality except where a billing entitlement or billing navigation/API dependency was visible.

## 3. Repository Coverage and Methodology

Discovery used repository-wide filename and content searches for subscription, billing, plan, pricing, payment, invoice, refund, entitlement, checkout, renewal, webhook, Redis, and related identifiers. Source paths and line numbers were verified with the current checkout. ORM table names were taken from `@Table`; no independent live database schema was available. `schema.sql` and migration-like directories were searched for billing DDL; no subscription-specific migration was found in the inspected repository.

The report distinguishes confirmed behavior from inferred or unverified behavior. UI fallback data and mock values are treated as implementation evidence, not as proof of a working backend flow.

## 4. Subscription Architecture Overview

The current architecture is:

```mermaid
flowchart LR
  Public[Landing pricing page] --> Plans[GET /api/v1/plans]
  AdminUI[Admin/Super-admin billing UI] --> AdminAPI[/api/super-admin/billing/**]
  OwnerUI[Company-owner subscription UI] --> CompanyAPI[Expected /api/company/{id}/subscription APIs]
  Plans --> PlanSvc[SuperAdminBillingService]
  AdminAPI --> PlanSvc
  PlanSvc --> Repos[JPA repositories]
  Repos --> DB[(Billing tables)]
  PlanSvc --> Razorpay[RazorpayHelperService]
  Webhook[POST /api/v1/webhooks/payments/razorpay] --> PlanSvc
  PlanSvc --> Notify[BillingNotificationService]
  Renewal[Daily @Scheduled job] --> PlanSvc
  Redis[(Redis)] -. no billing-specific path found .- PlanSvc
```

There is no verified customer checkout controller, customer subscription controller, provider charge implementation, durable webhook-event entity, or subscription cache service in the audited code.

## 5. Actual Subscription Module Count

Counting distinct business responsibilities rather than Java files produces **11 functional modules**:

| ID | Module | Status | Evidence |
|---|---|---|---|
| M01 | Plan catalog and plan administration | Partial | `PlanCatalogController`; `SuperAdminBillingController`; `SubscriptionPlanEntity` |
| M02 | Pricing and plan configuration | Partial | `price`, `currency`, JSON limits; no versioning |
| M03 | Subscription lifecycle/cancellation | Partial | `cancelSubscription`, plan change, status fields |
| M04 | Checkout/order creation | Partial/administrative | `createPaymentOrder`; no customer-facing checkout path found |
| M05 | Payment verification/provider integration | Partial/high risk | Razorpay helper and verify endpoint; mocked provider behavior |
| M06 | Invoices and billing history | Partial/placeholder | `InvoiceEntity`; hard-coded download |
| M07 | Renewal and failed-payment handling | Partial/high risk | scheduler and synthetic renewal transactions |
| M08 | Entitlements and usage limits | Partial | `EntitlementService`; hard-coded fallback usage overview |
| M09 | Refunds and cancellation policy | Partial | refund entity/service; helper returns synthetic refund ID |
| M10 | Billing notifications | Partial | notification service and retry scheduler |
| M11 | Billing analytics, audit, and security reporting | Partial | analytics/audit services and dashboard APIs |

Of these, 0 have sufficient evidence for production-ready completeness; 9 are partially implemented; 2 are primarily administrative/reporting surfaces; no dedicated placeholder-only module was counted separately. Missing capabilities include provider-authoritative recurring charges, durable webhook processing, customer billing APIs, invoice document generation, and Redis billing consistency.

## 6. Subscription Model and Entity Inventory

| Model | Type | Table | Purpose | Status |
|---|---|---|---|---|
| `SubscriptionPlanEntity` | JPA entity | `billing_subscription_plans` | Plan name, audience, interval, price, features/limits | Partial |
| `SubscriptionEntity` | JPA entity | `billing_subscriptions` | Company/user subscription state and dates | Partial |
| `PaymentTransactionEntity` | JPA entity | `billing_payment_transactions` | Payment/order/provider status and amount | Partial |
| `InvoiceEntity` | JPA entity | `billing_invoices` | Invoice header, tax, total, line-item JSON | Partial |
| `RefundEntity` | JPA entity | `billing_refunds` | Refund request/provider result and policy | Partial |
| `AddonProductEntity` | JPA entity | `billing_addon_products` | One-time/add-on product catalog | Partial |
| `AddonPurchaseEntity` | JPA entity | `billing_addon_purchases` | Purchased add-on credits | Partial |
| `CreditLedgerEntity` | JPA entity | `billing_credit_ledger` | Credit consumption ledger | Partial |
| `BillingSettingEntity` | JPA entity | `billing_settings` | Provider, tax, currency, retry settings | Partial |
| `BillingAuditLogEntity` | JPA entity | `billing_audit_logs` | Administrative billing audit trail | Partial |

**Entity/table count:** 10 / 10. **Enums:** 9 (`PlanAudience`, `PlanStatus`, `BillingInterval`, `SubscriptionStatus`, `PaymentProviderType`, `TransactionType`, `TransactionStatus`, `InvoiceStatus`, `RefundStatus`). **DTOs:** 3 analytics DTOs (`BillingAnalyticsSummaryDTO`, `PlanPerformanceDTO`, `RevenueTimeSeriesPointDTO`).

## 7. Individual Model Analysis

All entities use generated identity `Long` primary keys and lifecycle timestamps. Monetary fields use `BigDecimal(12,2)` except tax rate (`5,2`). Entity fields are exposed directly by many controller responses rather than dedicated response DTOs.

- `SubscriptionPlanEntity` (`.../billing/entity/SubscriptionPlanEntity.java:8-88`): unique code, audience, interval, price, currency, trial days, JSON features/limits, status, effective date, audit actor fields. No price history/version table; deleting a referenced plan is possible at the service level.
- `SubscriptionEntity` (`.../SubscriptionEntity.java:8-102`): nullable company/user ownership, scalar `planId`, status, current price snapshot, dates, payment status, auto-renew, cancellation, grace and retry fields. No `@ManyToOne`, foreign key annotation, `@Version`, or database constraint ensuring exactly one active subscription.
- `PaymentTransactionEntity` (`.../PaymentTransactionEntity.java:8-99`): customer identity/type, optional plan/add-on IDs, amount/currency, provider IDs/signature/raw JSON, status. Provider order/payment IDs are indexed but not declared unique.
- `InvoiceEntity` (`.../InvoiceEntity.java:8-106`): unique invoice number, scalar subscription/transaction/customer IDs, tax and total snapshots, JSON line items, PDF URL. No line-item entity; no FK or immutable/versioned accounting record.
- `RefundEntity` (`.../RefundEntity.java:8-109`): transaction/customer scalar IDs, requested/refunded amounts, provider refund ID, status and audit fields. Provider refund ID is not unique; no refund idempotency key.
- `AddonProductEntity`, `AddonPurchaseEntity`, and `CreditLedgerEntity`: add-on catalog, purchased remaining credits, and consumption ledger. `EntitlementService` consumes credits transactionally but no verified concurrency lock prevents two simultaneous reads from consuming the same balance.
- `BillingSettingEntity`: key/value configuration with secret marker. Values are persisted in the billing database; exact at-rest encryption was not verified.
- `BillingAuditLogEntity`: audit actor/action/target/safe summary/reason fields. `logAudit` hard-codes actor role `SUPER_ADMIN`, including system and possibly non-super-admin actors.

No separate entities were found for plan versions, price versions, invoice items, coupons, discounts, tax rules, webhook events, subscription events, payment attempts, or renewal attempts.

## 8. Subscription Database Relationships

Relationships are scalar ID conventions, not ORM relationships:

```mermaid
erDiagram
  BILLING_SUBSCRIPTION_PLANS ||--o{ BILLING_SUBSCRIPTIONS : plan_id_scalar
  BILLING_SUBSCRIPTIONS ||--o{ BILLING_INVOICES : subscription_id_scalar
  BILLING_PAYMENT_TRANSACTIONS ||--o{ BILLING_INVOICES : transaction_id_scalar
  BILLING_PAYMENT_TRANSACTIONS ||--o{ BILLING_REFUNDS : transaction_id_scalar
  BILLING_SUBSCRIPTION_PLANS ||--o{ BILLING_PAYMENT_TRANSACTIONS : plan_id_scalar
  BILLING_ADDON_PRODUCTS ||--o{ BILLING_ADDON_PURCHASES : addon_id_scalar
```

Cardinality is inferred from field names/repository queries, not database constraints. Cascade, orphan handling, fetch strategy, and delete behavior are not defined. `deletePlan` calls `planRepository.delete` without checking subscriptions (`SuperAdminBillingService.java:1115-1122`).

## 9. Database Integrity Assessment

Positive evidence includes unique plan codes, invoice numbers, transaction numbers, refund numbers, and add-on codes; indexed status/ownership fields; and monetary precision. Important gaps:

- No FK constraints are visible in entity mappings; references can become dangling.
- No unique `(company_id,status=ACTIVE)` or `(user_id,status=ACTIVE)` invariant exists.
- Provider order/payment/refund IDs are not unique.
- No optimistic locking/version column exists.
- Transaction identifiers use `System.currentTimeMillis()` in multiple flows, which is collision-prone under concurrency.
- Invoice numbering uses an in-memory `AtomicLong`, which resets on restart and can collide across instances.
- Status is enum-mapped in Java but no database check constraint was verified.
- Historical price is copied into `currentPrice`, but no plan/price version model exists.
- `lineItemsJson` and feature JSON are unstructured, unvalidated text.

## 10. Subscription Frontend Page Registry

Five primary pages were individually audited:

1. `src/main/resources/static/landing/pricing/index.html` — public marketing pricing; static Starter/Professional/Institutions cards.
2. `src/main/resources/static/app/company-owner/business/subscription-billing/subscription-billing.html` — current subscription and upgrade UI.
3. `src/main/resources/static/app/company-owner/business/invoices/invoices.html` — company invoice view.
4. `src/main/resources/static/app/admin/billing/index.html` — admin billing surface with substantial static/fallback UI.
5. `src/main/resources/static/app/superadmin/billing/index.html` — super-admin dashboard for plans, subscriptions, invoices, refunds, renewals, quotas, notifications, analytics, and security.

Related integrated surfaces: company-admin settings and profile-menu “Upgrade plan” navigation, plus a job-detail “Try Premium for ₹0” alert. These are not separate primary billing pages because their billing behavior is navigation or placeholder UI.

## 11. Individual Subscription UI Audit

- **Landing pricing:** prices are blank/static; buttons open registration, not checkout. `landing/pricing/api.js` only reads local auth state. No `/api/v1/plans` call is made.
- **Company-owner subscription:** fetches `/api/company/{companyId}/subscription`, falls back to `companyId || 1`, loads public company plans, and posts upgrade to `/api/company/{companyId}/subscription/upgrade`. The audited backend search found no matching company subscription controller, so the end-to-end path is unverified/broken from this repository evidence. It also falls back to `localStorage` plan data.
- **Company invoices:** UI/API exists, but its backend endpoint mapping could not be verified in the audited subscription controllers; mark as unverified.
- **Admin billing:** `api.js` calls `/api/app/admin/billing/subscriptions` and `/stats`, while the verified backend controller is `/api/super-admin/billing/**`; this is a route mismatch unless another controller exists outside the audited inventory.
- **Super-admin billing:** broad dashboard maps to the verified `/api/super-admin/billing/**` controller, but the page contains hard-coded KPI/fallback values and frontend error fallbacks that can make a failed backend appear empty or healthy.

## 12. Subscription Button and Form Audit

| Interaction | Current behavior | Assessment |
|---|---|---|
| Get Started Free / Upgrade to Pro | Opens auth registration modal | No purchase flow |
| Company “Manage plan” | Scrolls to plan comparison | UI-only unless upgrade API succeeds |
| Company “Upgrade” | Posts plan ID and company ID | Backend route not verified; server ownership not demonstrated |
| Super-admin create plan | Posts plan form to `/api/super-admin/billing/plans` | Implemented, role-protected |
| Super-admin create order | Sends plan/customer IDs | Customer ID supplied by client; default `1` |
| Verify payment | Sends order/payment/signature | Fail-open if configured secret empty |
| Refund | Sends transaction and amount | Admin-only, but provider helper is synthetic |
| Invoice download | Calls download endpoint | Returns hard-coded text, not persisted invoice PDF |
| Renewal/manual renewal | Calls admin endpoint | Creates synthetic success transaction |

## 13. Frontend-to-Backend API Mapping

| UI client | Request | Verified backend |
|---|---|---|
| Company-owner API | `GET /api/v1/plans?audience=COMPANY` | `PlanCatalogController` — verified |
| Company-owner API | `GET /api/company/{id}/subscription` | Not found in billing controller inventory |
| Company-owner API | `POST /api/company/{id}/subscription/upgrade` | Not found in billing controller inventory |
| Admin API | `/api/app/admin/billing/**` | No matching verified controller found |
| Super-admin API | `/api/super-admin/billing/**` | `SuperAdminBillingController` — verified |
| Landing pricing | No plan API request | Static page only |
| Webhook provider | `POST /api/v1/webhooks/payments/razorpay` | `PaymentWebhookController` — verified |

## 14. Subscription API Inventory

The verified mappings are:

- Public catalog: `GET /api/v1/plans`.
- Webhook: `POST /api/v1/webhooks/payments/razorpay`.
- Super-admin overview/active subscription/plans/add-ons/subscriptions: `GET/POST/DELETE/PATCH /api/super-admin/billing/...`.
- Payment: transaction listing/detail, Razorpay create-order, verify-payment, connection test.
- Invoices: stats/list/detail/void/resend/download.
- Refunds: stats/list/detail/process.
- Settings/providers/modes/health/webhook stats/currencies.
- Renewals: stats/list/process-due/manual renew/change-plan.
- Notifications: stats/list/detail/retry/process-retries.
- Analytics: summary/time-series/plans/usage/export.
- Quotas and security audit: quotas, security stats/logs/detail/export.

All super-admin billing mappings inherit `@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")` from `SuperAdminBillingController.java:20-24`. The endpoint count is 33 mappings in that controller, 1 public catalog, and 1 webhook: 35 verified mappings overall.

## 15. Backend Service and Business Logic Analysis

`SuperAdminBillingService` is a large orchestration service covering plan CRUD, subscriptions, payments, invoices, refunds, settings, webhooks, renewals, audit, and analytics. This centralization makes the implementation easy to discover but mixes administrative reporting with financial state transitions.

`EntitlementService` evaluates active subscription by company/user and parses JSON limits. It provides default free limits and a job-posting exception. `consumeCredits` is transactional, but the evidence does not show row locking or a durable idempotency key.

Notification and analytics services are present and have tests. Razorpay helper correctly contains HMAC calculation, but refund initiation only returns a generated `rfp_` string and does not call Razorpay.

## 16. Subscription Lifecycle and State Machines

Observed status values are defined by `SubscriptionStatus` and referenced in renewal logic: `ACTIVE`, `TRIALING`, `IN_GRACE_PERIOD`, `CANCEL_SCHEDULED`, `CANCELED`, `EXPIRED`, and `PAST_DUE`.

```mermaid
stateDiagram-v2
  [*] --> ACTIVE: verifyPayment (if accepted)
  ACTIVE --> ACTIVE: synthetic renewal succeeds
  ACTIVE --> IN_GRACE_PERIOD: renewal exception
  IN_GRACE_PERIOD --> ACTIVE: synthetic retry succeeds
  IN_GRACE_PERIOD --> PAST_DUE: retry >= 3 or grace elapsed
  ACTIVE --> CANCELED: due and autoRenew=false
  ACTIVE --> CANCELED: admin cancel path
  CANCEL_SCHEDULED --> CANCELED: due
  TRIALING --> ACTIVE: renewal path
```

This is a code-derived flow, not evidence of a complete business transition policy. No customer-facing upgrade/downgrade state machine, proration, trial activation endpoint, or provider subscription state synchronization was found.

## 17. Authentication and Authorization

Spring Security disables CSRF globally (`SecurityConfig.java:53`) and permits all plan and payment webhook routes (`SecurityConfig.java:120-124`). Public plan catalog is intentional for browsing. Webhook public exposure is normal only when signature verification is mandatory; here it is conditional on a nonblank secret.

Admin billing is protected by both route-level `/api/super-admin/**` authorization and controller-level `@PreAuthorize`. No method-level ownership checks exist for administrative IDs because the controller is intentionally global admin scope. The fallback actor string `superadmin@hyrrapp.com` is unsafe if authentication is absent (`SuperAdminBillingController.java:53` and repeated methods).

## 18. Tenant Isolation and Ownership Security

The subscription entity stores nullable company/user IDs, and repositories can query by either owner. However, there is no verified customer-scoped controller that derives the owner from the authenticated principal. The company-owner UI supplies `companyId`, and order creation accepts `customerId` and `customerType` from the body. This creates a probable IDOR/tenant-isolation risk if any non-admin route is later exposed without an ownership guard.

Administrative list endpoints intentionally return all customer billing data to authorized admins. Responses serialize raw entities, including provider IDs, signatures, raw provider JSON, customer email, and billing data. The exact runtime JSON exposure depends on Jackson configuration, but the controller return types make exposure probable.

## 19. Pricing and Payment Integrity

Order creation reads the plan price server-side, which is positive. However, it does not verify plan status, audience/customer ownership, currency allowlist, or uniqueness/idempotency. Payment verification validates HMAC only when `razorpay_key_secret` is nonblank; otherwise `verified` remains `true`. There is no provider-side amount/currency lookup before activation.

Plan updates are not versioned. Existing subscriptions preserve `currentPrice`, but plan changes overwrite that value and do not create proration, adjustment, or historical price records. Checkout and landing pricing are not joined to a customer purchase flow.

## 20. Redis and Subscription Cache Consistency

Redis is configured globally with optional cache type/TTL and is used by shared infrastructure such as rate limiting. No `@Cacheable`, subscription-specific key, plan-price cache, entitlement cache, subscription-status cache, or billing invalidation call was found in the billing package.

Therefore:

1. A plan price change is database-backed; stale Redis billing data is not evidenced, but browser/localStorage fallback data can remain stale (`subscription-billing.api.js:39-46`).
2. A cancelled subscription is read from the database by `EntitlementService`; stale Redis ACTIVE access was not found because billing does not use Redis for status.
3. Cross-instance cache consistency is not applicable to current billing logic, but the absence of a deliberate cache policy should be documented before adding caching.
4. Checkout uses the current database plan price when called; historical invoices snapshot transaction amount, but invoice generation itself is not idempotent.

## 21. Subscription Billing and Payment Integration

Razorpay is the only provider represented in the billing entities. The helper verifies HMAC signatures correctly in isolation. Actual order creation is not a Razorpay API call; it creates a local random `order_...` ID. Actual refunds are not provider calls; `initiateRazorpayRefund` returns a random `rfp_...` ID. Webhook processing does not parse event payloads, persist event IDs, update transactions, or activate/cancel subscriptions.

Recurring billing is application-managed in appearance, but it does not charge a provider. It creates a succeeded local transaction and invoice, then advances the subscription.

## 22. Invoices, Renewals, Cancellations, and Refunds

Invoice generation snapshots amount, tax, currency, customer fields, and line-item JSON. It uses an in-memory sequence and defaults customer/address values. The download endpoint ignores persisted invoice data and returns fixed text and fixed amounts.

Cancellation updates the subscription and sends a notification. The exact cancellation policy behavior is present for refund processing, but end-of-period versus immediate entitlement effects are not comprehensively enforced.

Refund validation prevents an amount exceeding the calculated remaining balance within one ordinary transaction, but no row lock/idempotency key protects concurrent requests. Provider refund execution is synthetic. Refund state is persisted as succeeded after the helper returns an ID, so provider reconciliation is not authoritative.

## 23. Subscription Events and Background Jobs

| Process | Trigger | Implementation | Retry/idempotency | Assessment |
|---|---|---|---|---|
| Subscription renewals | Daily `@Scheduled(cron="0 0 1 * * ?")` | `SubscriptionRenewalScheduler` | No distributed lock or event id | Duplicate execution can create duplicate local success transactions |
| Billing notification retries | Every 15 minutes | `BillingNotificationScheduler` | Service-level retry exists | Better coverage, but failure recovery is not independently durable here |
| Payment webhook | HTTP request | `PaymentWebhookController` | No event persistence/deduplication | Critical gap; event is acknowledged without business processing |

The manual `POST /renewals/process-due` endpoint allows an administrator to run the same renewal job. Overlapping scheduler/manual execution is not guarded.

## 24. Subscription Audit Logging

Plan, payment verification, refunds, settings, renewals, and plan changes call `logAudit`. Audit logs are queryable and exportable through admin APIs. The service stores a fixed `actorRole` of `SUPER_ADMIN`, which misrepresents ordinary `ADMIN` actors and system scheduler activity. No immutable append-only database policy, actor principal ID, request correlation ID, or webhook event audit record was verified.

## 25. Subscription Testing and Verification

Eleven billing test classes were found: `UsageLimitEnforcementTest`, `TransactionManagementTest`, `SuperAdminBillingServiceTest`, `SubscriptionRenewalsTest`, `RefundManagementTest`, `PaymentMethodsManagementTest`, `InvoiceManagementTest`, `EntitlementServiceTest`, `BillingSecurityAuditTest`, `BillingNotificationTest`, and `BillingAnalyticsTest`.

The attempted command was `./mvnw.cmd -q -Dtest='com.hyrrapp.modules.billing.*' test`. It did not execute tests: the wrapper failed in the current PowerShell environment with “Cannot index into a null array” / “Cannot start maven from wrapper.” No test pass/fail result is claimed. No real payment, refund, webhook, or database operation was executed.

Coverage gaps include fail-open payment verification, webhook signature absence, webhook idempotency, amount/currency mismatch, duplicate renewal, cross-tenant access, duplicate refund races, plan deletion with subscribers, invoice numbering across instances, and customer UI/API contract tests.

## 26. Security Findings Register

| ID | Severity | Confidence | Finding/evidence | Recommendation |
|---|---|---|---|---|
| SEC-01 | Critical | Confirmed | Empty Razorpay secret makes payment verification succeed (`SuperAdminBillingService.java:371-374`). | Fail closed; require secret and provider amount/status verification. |
| SEC-02 | Critical | Confirmed | Webhook signature is optional when secret empty; handler does not process events (`1060-1078`). | Require secret/signature, persist event ID, parse allowlisted events, process idempotently. |
| SEC-03 | Critical | Confirmed | Renewal creates `SUCCEEDED` transaction/provider IDs without charging provider (`1300-1321`). | Use provider subscription/invoice charge and reconcile authoritative result. |
| SEC-04 | High | Confirmed | Customer ID/type supplied by request and defaulted to `1` (`SuperAdminBillingController.java:146-154`). | Derive ownership from authenticated principal; remove defaults. |
| SEC-05 | High | Confirmed | Admin API returns raw payment/invoice entities. | Use redacted DTOs; never expose signatures/raw provider payloads unnecessarily. |
| SEC-06 | High | Confirmed | Refund helper fabricates provider refund IDs (`RazorpayHelperService.java:60-66`). | Call provider API, persist request/idempotency key, reconcile status. |
| SEC-07 | High | Probable | No active-subscription uniqueness or optimistic lock. | Add database constraints/locking and race tests. |
| SEC-08 | Medium | Confirmed | Invoice download is hard-coded and not tied to invoice record. | Generate/download persisted invoice document by authorized invoice owner. |
| SEC-09 | Medium | Confirmed | Audit actor role is hard-coded `SUPER_ADMIN`. | Capture authenticated role, principal ID, correlation ID. |

## 27. Functional Defects and Integration Gaps

| ID | Area | Current behavior | Severity | Recommendation |
|---|---|---|---|---|
| DEF-01 | Customer checkout | Landing buttons only open registration; no verified customer checkout | P1 | Implement end-to-end customer order/payment flow |
| DEF-02 | Company billing | UI calls company subscription endpoints not found in audited backend | P1 | Add/verify controller and tenant ownership tests |
| DEF-03 | Admin UI | `/api/app/admin/billing/**` differs from verified `/api/super-admin/billing/**` | P1 | Align route contract or remove dead UI client |
| DEF-04 | Webhooks | Acknowledged without state transition | P0 | Durable, verified, idempotent event processor |
| DEF-05 | Renewals | Local synthetic success | P0 | Provider-managed or real application-managed payment |
| DEF-06 | Plans | No update-price endpoint/versioning; delete can orphan subscribers | P1 | Immutable versions and archive-only behavior |
| DEF-07 | Invoice download | Fixed hard-coded amounts/customer and text content type | P1 | Render persisted invoice data and secure document access |
| DEF-08 | Redis | No billing cache policy or invalidation | P2 | Keep DB authoritative; add cache only with versioned invalidation |
| DEF-09 | Entitlements | Some usage overview values are fixed strings (`5 / 15`, `2 / 10`) | P1 | Compute actual meter values from usage data |
| DEF-10 | Refund concurrency | In-progress check is not locked/idempotent | P0 | Add unique idempotency key and transactional locking |

## 28. Current Subscription Architecture Diagrams

### Model relationships

See the ER diagram in section 8. The relationships are scalar-ID associations; no JPA relationship metadata was verified.

### Checkout/payment confirmation

```mermaid
sequenceDiagram
  participant UI as Admin UI
  participant API as SuperAdminBillingController
  participant S as SuperAdminBillingService
  participant DB as Billing DB
  participant RP as Razorpay
  UI->>API: create-order(planId, customerId, customerType)
  API->>S: createPaymentOrder
  S->>DB: save PENDING transaction
  S-->>UI: local order ID + amount
  UI->>API: verify-payment(order, payment, signature)
  API->>S: verifyPayment
  S->>S: HMAC only if secret nonblank
  S->>DB: mark SUCCEEDED, create subscription/invoice
  Note over S,RP: No provider order/status lookup is shown
```

### Redis flow

No subscription Redis flow exists in the audited package. Browser localStorage is used as a stale fallback for plan data.

## 29. Implementation Status and Module Counts

| Artifact | Count | Status |
|---|---:|---|
| Functional subscription modules | 11 | Mostly partial |
| JPA entities | 10 | Present, scalar relationships |
| Database tables from `@Table` | 10 | ORM-derived; live schema not verified |
| Enums | 9 | Present |
| DTOs | 3 | Analytics only |
| Repositories | 10 | Present |
| Services/interfaces | 9 | Present |
| Controllers | 3 | Plan, webhook, super-admin billing |
| Scheduled jobs | 2 | Renewal and notification retry |
| Primary UI pages | 5 | Mixed static/functional |
| Verified API mappings | 35 | 33 super-admin billing + 1 public catalog + 1 webhook |
| Billing tests | 11 | Present, not executed successfully |
| Billing Redis caches | 0 found | Missing |
| Durable webhook-event models | 0 found | Missing |
| Price/version models | 0 found | Missing |

## 30. Subscription Readiness Scorecard

Scale: 0 none, 1 placeholder, 2 partial, 3 functional with gaps, 4 strong, 5 production-ready.

| Area | Score | Evidence and limitation |
|---|---:|---|
| Models | 2 | Broad entities, no FKs/versioning |
| Plan management | 3 | CRUD/status/catalog, no immutable versions |
| Pricing correctness | 1 | Server price exists, but no authoritative checkout/versioning |
| Lifecycle | 2 | Status fields/jobs, incomplete transitions |
| Checkout | 1 | Local order creation only |
| Payment verification | 1 | HMAC helper, fail-open configuration |
| Billing/invoices | 2 | Persistence exists, download placeholder |
| Renewals | 1 | Synthetic success transactions |
| Refunds | 1 | Validation exists, provider call mocked |
| Entitlements | 2 | JSON limits and defaults, partial usage data |
| UI/API integration | 2 | Admin path present; customer paths mismatch/unverified |
| Auth/tenant isolation | 2 | Admin RBAC, customer ownership not proven |
| Redis consistency | 1 | No billing cache implementation |
| Audit/notifications | 3 | Services/tests present, actor fidelity gaps |
| Testing | 2 | Test inventory exists; execution blocked and critical scenarios missing |
| **Overall** | **2/5** | Not production-ready for paid subscriptions |

## 31. Prioritized Implementation Roadmap

| Task | Priority | Required improvement | Acceptance criteria |
|---|---|---|---|
| P0-01 | P0 | Fail-closed payment and webhook verification | Missing secrets reject; amount/currency/order match tested |
| P0-02 | P0 | Durable webhook event processing | Event table, signature, dedupe, replay/retry, state transitions |
| P0-03 | P0 | Real provider recurring charge/reconciliation | No local success without provider confirmation |
| P0-04 | P0 | Refund idempotency and provider integration | Concurrent duplicate requests produce one provider refund |
| P0-05 | P0 | Tenant-scoped customer billing APIs | Auth principal, company ownership, IDOR tests |
| P1-01 | P1 | Complete checkout and frontend contract | Pricing selection through activation works in integration test |
| P1-02 | P1 | Immutable plan/price versions | Existing invoices/subscriptions retain historical snapshots |
| P1-03 | P1 | Invoice document generation | Download contains persisted customer, tax, amount, and invoice number |
| P1-04 | P1 | Database constraints and locking | FKs, active uniqueness, optimistic/pessimistic concurrency tests |
| P1-05 | P1 | Align admin/company UI routes | Every UI request maps to a verified controller |
| P2-01 | P2 | Renewal retry/recovery and distributed locking | Overlap-safe jobs and restart-safe processing |
| P2-02 | P2 | Usage metering and entitlement accuracy | No fixed usage strings; limits derive from usage records |
| P2-03 | P2 | Redacted DTOs and accurate audit actors | Sensitive provider fields excluded; actor/role preserved |
| P3-01 | P3 | Optional versioned cache | DB-authoritative cache with post-commit invalidation and tests |

## 32. Recommended Improvements

Separate customer billing from super-admin operations; introduce a payment domain service and provider adapter; persist order/payment/webhook/refund idempotency keys; use immutable plan and price records; add subscription status transition methods; secure invoice access by tenant; replace raw entity responses with DTOs; and make scheduled jobs lock/retry/reconcile safely.

## 33. Subscription Production-Readiness Checklist

- [ ] Provider secrets required and fail closed.
- [ ] Provider order, amount, currency, and status verified server-side.
- [ ] Webhooks authenticated, parsed, persisted, deduplicated, and replayable.
- [ ] Renewals charge the provider or are explicitly provider-managed.
- [ ] Customer and company ownership derived server-side.
- [ ] Active-subscription and refund invariants enforced in the database.
- [ ] Plan/price history immutable.
- [ ] Invoice documents generated from persisted records.
- [ ] Raw provider signatures/responses redacted from ordinary API responses.
- [ ] Scheduled jobs overlap-safe and restart-safe.
- [ ] Entitlement usage is measured, not hard-coded.
- [ ] UI routes match backend routes.
- [ ] Billing security, concurrency, tenant, and payment tests execute successfully.

## 34. Final Findings

HirrApp has a real billing foundation and a broad administrative UI, but it currently behaves more like an internal billing management prototype than a complete subscription platform. The decisive blockers are payment fail-open behavior, synthetic renewals/refunds, non-processing webhooks, missing tenant-scoped customer operations, and placeholder invoice delivery. These must be resolved before charging customers or representing subscription state as financially authoritative.

The attempted billing test run did not start because the Maven wrapper failed in the available PowerShell environment. Runtime database schema, deployed security filters, provider configuration, and external Razorpay behavior remain unverified.

## 35. Appendix: Subscription File Evidence Index

### Backend

- `src/main/java/com/hyrrapp/modules/billing/entity/SubscriptionPlanEntity.java`
- `src/main/java/com/hyrrapp/modules/billing/entity/SubscriptionEntity.java`
- `src/main/java/com/hyrrapp/modules/billing/entity/PaymentTransactionEntity.java`
- `src/main/java/com/hyrrapp/modules/billing/entity/InvoiceEntity.java`
- `src/main/java/com/hyrrapp/modules/billing/entity/RefundEntity.java`
- `src/main/java/com/hyrrapp/modules/billing/entity/AddonProductEntity.java`
- `src/main/java/com/hyrrapp/modules/billing/entity/AddonPurchaseEntity.java`
- `src/main/java/com/hyrrapp/modules/billing/entity/CreditLedgerEntity.java`
- `src/main/java/com/hyrrapp/modules/billing/entity/BillingSettingEntity.java`
- `src/main/java/com/hyrrapp/modules/billing/entity/BillingAuditLogEntity.java`
- `src/main/java/com/hyrrapp/modules/billing/repository/`
- `src/main/java/com/hyrrapp/modules/billing/service/SuperAdminBillingService.java`
- `src/main/java/com/hyrrapp/modules/billing/service/EntitlementService.java`
- `src/main/java/com/hyrrapp/modules/billing/service/RazorpayHelperService.java`
- `src/main/java/com/hyrrapp/modules/billing/service/SubscriptionRenewalScheduler.java`
- `src/main/java/com/hyrrapp/modules/billing/service/BillingNotificationScheduler.java`
- `src/main/java/com/hyrrapp/modules/billing/controller/PlanCatalogController.java`
- `src/main/java/com/hyrrapp/modules/billing/controller/PaymentWebhookController.java`
- `src/main/java/com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java`
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
- `src/main/resources/application.yaml`
- `src/main/resources/application-prod.yaml`

### Frontend

- `src/main/resources/static/landing/pricing/`
- `src/main/resources/static/app/company-owner/business/subscription-billing/`
- `src/main/resources/static/app/company-owner/business/invoices/`
- `src/main/resources/static/app/admin/billing/`
- `src/main/resources/static/app/superadmin/billing/`
- `src/main/resources/static/app/company-admin/settings/`
- `src/main/resources/static/app/company-admin/layout/profile-menu/`

### Tests

- `src/test/java/com/hyrrapp/modules/billing/` — 11 billing-specific test classes listed in section 25.

### Verification limitations

No live database connection, production configuration, deployed Redis instance, Razorpay account, browser execution, or successful Maven test run was available. No secrets or secret values were included in this report.
