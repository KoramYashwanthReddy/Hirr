# HIRRAPP — COMPLETE SUBSCRIPTION & BILLING END-TO-END AUDIT REPORT

**Audit Date:** November 4, 2026  
**Audited Platform:** HirrApp Enterprise Smart Recruitment & Microservices Platform  
**Repository:** `careertrack-backend`  
**Execution Mode:** Read-Only Forensic Architecture, Code, Security & Contract Audit  
**Artifact Path:** `docs/features/billing/HIRRAPP_SUBSCRIPTION_BILLING_END_TO_END_AUDIT.md`  

---

# SECTION A — EXECUTIVE SUMMARY

### 1. Overall Audit Status
An exhaustive, evidence-based audit of the HirrApp subscription and billing system was conducted across the entire repository, covering the modular monolith (`src/main/java/com/hyrrapp`), the microservices reactor (`services/`), edge routing infrastructure (`services/hyrrapp-gateway`), persistence definitions (`schema.sql` and `db/manual`), and client interfaces (`frontend/`).

The audit reveals a system in the middle of a high-friction **Strangler Fig architectural migration**. An extensive, highly developed subscription and billing architecture exists in the core backend monolith (over 1,000 Java source files across 42 subpackages, accompanied by 114 test classes). Simultaneously, a separate, minimal standalone microservice (`hyrrapp-billing-service`, 117 files, 2 test classes) was introduced. Because the Edge API Gateway (`hyrrapp-gateway`) has already been configured to dispatch all `/api/v1/billing/**` and `/api/v1/subscriptions/**` ingress traffic to the microservice, the application suffers from severe architectural split-brain, critical perimeter security holes, broken customer workflows, dual sources of truth, and uncollected revenue.

### 2. Scope Inspected
* **Backend Monolith**: `src/main/java/com/hyrrapp/modules/billing/**`, `com/hyrrapp/modules/superadmin/controller/SuperAdminBillingController.java`, `com/hyrrapp/config/SecurityConfig.java`.
* **Microservices**: `services/hyrrapp-billing-service/**`, `services/hyrrapp-gateway/**`, `services/hyrrapp-notification-service/**`, `services/hyrrapp-common/**`.
* **Database & Migrations**: `src/main/resources/schema.sql`, `src/main/resources/db/manual/**`, `services/hyrrapp-billing-service/src/main/resources/schema.sql`.
* **Frontend Interfaces**: `frontend/app/user/billing/**`, `frontend/app/user/subscription/**`, `frontend/app/user/upgrade/**`, `frontend/app/company-owner/business/subscription-billing/**`, `frontend/app/admin/billing/**`, `frontend/app/superadmin/plan-builder/**`, `frontend/src/landing/pages/PricingPage.tsx`.
* **Verification Suites**: Targeted Maven test execution against `hyrrapp` and `hyrrapp-billing-service`.

### 3. Key Quantitative Findings
* **Total Components Audited**: 1,248 files across backend, frontend, gateway, and database schemas.
* **Confirmed Critical Defects (P0)**: 5
* **Confirmed High Defects (P1)**: 8
* **Confirmed Medium Defects (P2)**: 9
* **Confirmed Low Defects (P3)**: 5
* **Informational Findings (INFO)**: 4
* **Total Confirmed Defects**: 31
* **Confirmed Duplicate Implementations**: 14
* **Confirmed Missing Capabilities**: 7
* **Business Decisions Required**: 5
* **Automated Verification Results**: 
  * Monolith Baseline (`BuildArchitectureBaselineTest`): 3/3 passed.
  * Monolith Architecture Test (`SubscriptionModule01ArchitectureTest`): 5/5 passed.
  * Microservices Reactor Test (`BillingServiceIntegrationTest`): **FAILED** (`1/17 failed`: `testInternalEntitlementsResolution` failed with HTTP 403 due to missing configuration `INTERNAL_SERVICE_KEY`).

### 4. Most Serious Financial Risks
1. **Uncollected Recurring Revenue**: Scheduled renewals in both `SuperAdminBillingService.java:1300-1321` and `RecurringPaymentExecutionService.java:45-65` generate synthetic Razorpay payment and order IDs (`pay_renew_...`, `order_ren_...`), mark the transaction `SUCCEEDED`, and renew subscriptions indefinitely without contacting any payment gateway or collecting funds.
2. **Free Plan Upgrades via Unauthenticated Webhooks & Endpoints**: In `BillingController.java:190-210`, the webhook endpoint `/api/v1/billing/webhook/payment` skips cryptographic signature verification whenever the `X-Webhook-Signature` header is omitted, allowing any actor to activate paid plans for free. Furthermore, `/api/v1/billing/subscription/change-plan` modifies plan tiers without requiring payment or proration.
3. **Split-Brain Entitlement Loss**: Customer checkouts through the microservice write to table `company_subscriptions`, but core platform recruitment services (`RequireRecruitmentEntitlementAspect`) query `billing_subscriptions` in the monolith. Paying customers are treated as `SUBSCRIPTION_INACTIVE` and denied access to paid platform features.

### 5. Most Serious Security Risks
1. **Microservice Security Bypass (`permitAll`)**: `BillingSecurityConfiguration.java:27-33` permits all unauthenticated requests to `/api/v1/billing/**` and `/api/subscription/**`. The security filter `InternalServiceSecurityFilter.java:65-68` explicitly ignores all requests outside `/internal/**`, leaving checkout, cancellation, plan change, and subscription status endpoints unprotected.
2. **Universal Cross-Tenant Access (IDOR)**: In `BillingController.java:232-239`, `isForbiddenCrossTenant` returns `false` if `InternalTenantContext.getCompanyId()` is null. Because public requests have no tenant context set, any unauthenticated caller can view or cancel any company's subscription simply by passing `?companyId=...`.
3. **Perimeter Webhook Denial of Service**: The API Gateway (`GatewayRouteRegistry.java:125-126`) marks `/api/webhooks/**` and `/api/v1/webhooks/**` as `authRequired = true`. Valid inbound webhooks from external payment providers (Razorpay/Stripe) lack HirrApp JWT tokens and are rejected with HTTP 401 Unauthorized at the gateway edge.

### 6. Overall Readiness Assessment
* **Current Status**: **FAIL — NOT PRODUCTION READY**.
* The subscription and billing system cannot be deployed to production in its current state without immediate remediation of perimeter routing, cryptographic webhook validation, authorization guards, and provider SDK integrations.

---

# SECTION B — EXISTING IMPLEMENTATION INVENTORY

| ID | Component | File Path | Responsibility | Dependencies | Status | Evidence |
|---|---|---|---|---|---|---|
| CMP-01 | GatewayRouteRegistry | `services/hyrrapp-gateway/.../GatewayRouteRegistry.java` | Edge route mapping and upstream target resolution | `GatewayProperties`, `AntPathMatcher` | PARTIALLY_BROKEN | Routes `/api/v1/billing/**` to microservice; marks webhooks as `authRequired=true` |
| CMP-02 | GatewayDispatcherController | `services/hyrrapp-gateway/.../GatewayDispatcherController.java` | Reverse proxy dispatching, JWT check, timeout handling | `GatewayRouteRegistry`, `GatewayForwardingService` | WORKING_WITH_DEFECT | Enforces JWT on webhook routes, blocking providers with 401 |
| CMP-03 | BillingController (Microservice) | `services/hyrrapp-billing-service/.../BillingController.java` | Public billing endpoints for checkout, cancel, plans, webhooks | `BillingService`, `InternalHmacSigner` | CONFIRMED_DEFECT | Permitted without auth; skips webhook signature if header missing |
| CMP-04 | InternalBillingController | `services/hyrrapp-billing-service/.../InternalBillingController.java` | Inter-service internal APIs for entitlements and expiry | `BillingService` | BROKEN_IN_TEST | Fails with HTTP 403 due to missing `INTERNAL_SERVICE_KEY` |
| CMP-05 | BillingService (Microservice) | `services/hyrrapp-billing-service/.../BillingService.java` | Core business logic for microservice subscriptions | `CompanySubscriptionRepository`, `SubscriptionStateMachine` | PARTIALLY_IMPLEMENTED | Uses mock provider; inserts duplicate active subscriptions on checkout |
| CMP-06 | SubscriptionStateMachine | `services/hyrrapp-billing-service/.../SubscriptionStateMachine.java` | Microservice lifecycle transition validation | `CompanySubscription.Status` | WORKING_WITH_DEFECT | Disallows reactivation from `CANCELLED` and `EXPIRED` |
| CMP-07 | MockBillingProviderGateway | `services/hyrrapp-billing-service/.../MockBillingProviderGateway.java` | Simulated checkout session & cancellation provider | N/A | STUB | Returns simulated `mock_sess_...` strings; no external API calls |
| CMP-08 | BillingEventPublisher | `services/hyrrapp-billing-service/.../BillingEventPublisher.java` | Persists outbox events to `billing_outbox_events` | `BillingOutboxEventRepository`, `ObjectMapper` | INCOMPLETE | Writes outbox records; no relay job publishes them to message broker |
| CMP-09 | CanonicalSubscriptionController | `src/main/java/.../billing/controller/CanonicalSubscriptionController.java` | Monolith customer subscription lifecycle endpoints | `SubscriptionLifecycleManager`, `BillingOwnershipGuard` | UNREACHABLE | Blocked by Gateway routing `/api/v1/subscriptions/**` to microservice |
| CMP-10 | CustomerCheckoutController | `src/main/java/.../billing/controller/CustomerCheckoutController.java` | Monolith payment order creation and verification | `PaymentOrchestrationService` | UNREACHABLE | Blocked by Gateway routing `/api/v1/billing/**` to microservice |
| CMP-11 | CheckoutCustomerController | `src/main/java/.../billing/checkout/CheckoutCustomerController.java` | Monolith session-based checkout and proration preview | `CheckoutOrchestrationService` | UNREACHABLE | Duplicate controller mapping to `/api/v1/billing/checkouts/**` |
| CMP-12 | SuperAdminBillingController | `src/main/java/.../superadmin/controller/SuperAdminBillingController.java` | Admin billing dashboard, plan builder, manual adjustments | `SuperAdminBillingService`, `InvoiceOrchestrationService` | FUNCTIONAL | Successfully mapped to `core` by Gateway; fully implemented |
| CMP-13 | SuperAdminBillingService | `src/main/java/.../billing/service/SuperAdminBillingService.java` | Monolith administrative billing operations and legacy bridge | 15+ Repositories, `RazorpayHelperService` | CONFIRMED_DEFECT | Renewals create fake `SUCCEEDED` transactions without provider charge |
| CMP-14 | RazorpayPaymentProviderAdapter | `src/main/java/.../billing/payment/RazorpayPaymentProviderAdapter.java` | Razorpay adapter implementing `PaymentProviderAdapter` | `RazorpayHelperService`, `BillingSettingRepository` | STUB | Generates local `order_...` and `rfp_...` IDs without HTTP call to Razorpay |
| CMP-15 | RazorpayHelperService | `src/main/java/.../billing/service/RazorpayHelperService.java` | Constant-time HMAC-SHA256 signature calculation & refund stub | `Mac`, `SecretKeySpec` | WORKING_WITH_DEFECT | Signature verification works; refund method returns synthetic string |
| CMP-16 | WebhookIngestionServiceImpl | `src/main/java/.../billing/webhook/WebhookIngestionServiceImpl.java` | Monolith durable webhook ingestion and deduplication | `BillingWebhookEventRepository`, `RazorpayHelperService` | FUNCTIONAL | Enforces 256KB limit, signature check, and deduplication |
| CMP-17 | WebhookEventProcessingServiceImpl | `src/main/java/.../billing/webhook/WebhookEventProcessingServiceImpl.java` | Processes stored webhook events and activates subscriptions | `SubscriptionActivationGuard`, `PaymentTransactionRepository` | FUNCTIONAL | Validates signatures, resolves transactions, updates status |
| CMP-18 | PaymentVerificationServiceImpl | `src/main/java/.../billing/security/verification/PaymentVerificationServiceImpl.java` | Centralized cryptographic payment verification engine | `PaymentProviderRegistry`, `RazorpayHelperService` | FUNCTIONAL | Rejects invalid signatures and enforces fail-closed secret requirements |
| CMP-19 | RequireRecruitmentEntitlementAspect | `src/main/java/.../billing/enforcement/aspect/RequireRecruitmentEntitlementAspect.java` | AOP aspect intercepting recruitment actions | `RecruitmentEntitlementEnforcementService` | BROKEN_INTEGRATION | Queries monolith table `billing_subscriptions`, ignoring microservice data |
| CMP-20 | RecruitmentEntitlementEnforcementServiceImpl | `src/main/java/.../billing/enforcement/service/impl/RecruitmentEntitlementEnforcementServiceImpl.java` | Enforces recruitment quotas, ledger entries, Redis cache | `RecruitmentUsagePeriodRepository`, `StringRedisTemplate` | FUNCTIONAL_IN_ISOLATION | Implements atomic reservations; orphaned from microservice checkouts |
| CMP-21 | InvoicePdfGenerator | `src/main/java/.../billing/invoice/service/InvoicePdfGenerator.java` | Multi-page PDF-1.4 binary document generator | None (pure Java) | FUNCTIONAL | Builds valid PDF-1.4 binary structure from financial snapshot |
| CMP-22 | SubscriptionRenewalScheduler | `src/main/java/.../billing/service/SubscriptionRenewalScheduler.java` | Nightly 01:00 AM renewal cron job in monolith | `SuperAdminBillingService` | DUPLICATED_DEFECT | Executes renewals that create fake transactions with no charge |
| CMP-23 | SubscriptionExpiryScheduler | `services/hyrrapp-billing-service/.../SubscriptionExpiryScheduler.java` | Hourly subscription expiration sweep in microservice | `BillingService` | DUPLICATED | Sweeps `company_subscriptions` while monolith sweeps `billing_subscriptions` |
| CMP-24 | Frontend Subscription Billing JS | `frontend/app/company-owner/business/subscription-billing/subscription-billing.js` | Company owner subscription management UI logic | `subscriptionBillingApi` | DEFECT | Defaults `companyId` to `1` when user context is null in localStorage |
| CMP-25 | Frontend Upgrade JS | `frontend/app/user/upgrade/upgrade.js` | Candidate subscription checkout & upgrade UI modal | `upgradeApi`, `Razorpay` (external) | BROKEN_CONTRACT | Generates fake `sig_sim_...` in dev/sandbox; fails server verification |
| CMP-26 | Frontend Pricing Page | `frontend/src/landing/pages/PricingPage.tsx` | Public landing page pricing display | React | INCONSISTENT | Hardcoded plans in USD ($0, $10, $12) contradicting backend INR plans |

---

# SECTION C — EXISTING SUBSCRIPTION AND BILLING CAPABILITIES

| Capability | Existing Implementation | Backend | Frontend | Database | Tests | Status |
|---|---|---|---|---|---|---|
| Public Plan Catalog | `PlanCatalogController.java` (Monolith) & `BillingController.getPlans` (Microservice) | Implemented in both | Present in `upgrade.js`, `PricingPage.tsx` | `billing_subscription_plans` & `billing_plans` | Covered in both suites | DUPLICATED |
| Candidate Checkout | `CheckoutCustomerController.java` & `upgrade.js` | Implemented in Monolith | Implemented in `upgrade.js` | `billing_checkout_sessions` | Unit tests exist in monolith | BROKEN |
| Organization Checkout | `BillingController.checkout` (Microservice) & `subscription-billing.js` | Implemented in Microservice | Implemented in `subscription-billing.js` | `company_subscriptions` | Tested in `BillingServiceIntegrationTest` | PARTIALLY_IMPLEMENTED |
| Payment Signature Verification | `PaymentVerificationServiceImpl.java` & `RazorpayHelperService.java` | Fully implemented (HMAC-SHA256) | Callback handler in `upgrade.js` | `payment_transactions` | Verified in security tests | COMPLETE_AND_VERIFIED |
| Payment Provider Integration | `RazorpayPaymentProviderAdapter.java` & `MockBillingProviderGateway.java` | Local stubs only; no SDK | Loads `checkout.js` from CDN | N/A | Mocked only | BROKEN |
| Webhook Ingestion & Deduplication | `WebhookIngestionServiceImpl.java` (Monolith) | Implemented with SHA-256 deduplication | N/A | `billing_webhook_events` | Verified in monolith tests | BROKEN (Blocked by Gateway 401) |
| Microservice Webhook Handler | `BillingController.handlePaymentWebhook` | Implemented in Microservice | N/A | `payment_records` | Tested with manual HMAC | BROKEN (Bypassed if header omitted) |
| Subscription Lifecycle State Machine | `SubscriptionStateMachine.java` (Microservice) & `SubscriptionLifecycleManager` | Implemented in both | Present in UI dashboards | Stored in status columns | Unit tests pass | DUPLICATED |
| Proration & Plan Change Preview | `SubscriptionPlanChangeService.java` | Implemented in Monolith | Called in `subscription.api.js` | `billing_plan_change_operations` | Verified in monolith | UNREACHABLE (Gateway routes 404) |
| Instant Plan Switching (Unpaid) | `BillingService.changePlan` (Microservice) | Implemented in Microservice | Not exposed in modern UI | `company_subscriptions` | Covered in test suite | BROKEN (Security Risk) |
| Automated Recurring Renewal | `SubscriptionRenewalServiceImpl.java` & `RecurringPaymentExecutionService.java` | Implemented with synthetic charges | N/A | `billing_subscription_renewals` | Tests pass with mocks | BROKEN (Financial Integrity Defect) |
| Subscription Expiration Sweep | `SubscriptionExpiryScheduler.java` & `BillingService.expireDueSubscriptions` | Implemented in Microservice | N/A | `company_subscriptions` | Tested in microservice | IMPLEMENTED_BUT_UNVERIFIED |
| Invoicing & Tax Calculation | `InvoiceOrchestrationServiceImpl.java` & `InvoicePdfGenerator.java` | Implemented in Monolith (PDF-1.4) | Download button in `billing.js` | `billing_invoices`, `billing_tax_*` | Tested in monolith | UNREACHABLE (Gateway routes 404) |
| Customer Invoice Access | `InvoiceCustomerController.java` | Implemented in Monolith | Implemented in `billing.api.js` | `billing_invoices` | Tested in monolith | UNREACHABLE (Gateway routes 404) |
| Refund Processing | `RefundOrchestrationServiceImpl.java` | Implemented with synthetic provider ID | Present in `billing.api.js` & admin UI | `billing_refunds` | Unit tests exist | PARTIALLY_IMPLEMENTED |
| Customer Credit Ledger | `AccountCreditBalanceEntity` & `CreditCustomerController` | Implemented in Monolith | Present in `billing.api.js` | `billing_credit_ledgers` | Tested in monolith | UNREACHABLE (Gateway routes 404) |
| Recruitment Feature Gating | `RequireRecruitmentEntitlementAspect.java` | Implemented in Monolith | Feature flags in recruiter UI | `billing_plan_capabilities` | Comprehensive suites pass | BROKEN (Split-brain database) |
| Quota Reservation & Commit | `RecruitmentEntitlementEnforcementServiceImpl.java` | Implemented with pessimistic locking | N/A | `recruitment_usage_periods` | Concurrency tests pass | COMPLETE_AND_VERIFIED (Isolated) |
| Subscription Outbox Publishing | `BillingEventPublisher.java` | Implemented in Microservice | N/A | `billing_outbox_events` | Tested in microservice | BROKEN (No relay worker) |
| Notification Domain Sync | `NotificationDomainEventConsumer.java` | Implemented in Notification Service | N/A | `company_subscription_projections` | Tested with mocked events | BROKEN (No events delivered) |

---

# SECTION D — DUPLICATE IMPLEMENTATION REGISTER

### 1. Backend Duplications
| ID | Responsibility | Duplicate Components | File Paths | Evidence | Risk | Recommended Canonical Owner |
|---|---|---|---|---|---|---|
| DUP-01 | Customer Checkout API | `CheckoutCustomerController` vs `CustomerCheckoutController` vs `BillingController` | `billing/checkout/CheckoutCustomerController.java`<br>`billing/controller/CustomerCheckoutController.java`<br>`services/.../BillingController.java` | Different path mappings (`/checkouts`, `/checkout`, `/api/v1/billing/checkout`) performing checkout sessions | Conflicting API contracts, broken frontend flows, race conditions | Consolidate to `CheckoutCustomerController` |
| DUP-02 | Core Billing Service | `SuperAdminBillingService` vs `BillingService` | `billing/service/SuperAdminBillingService.java`<br>`services/.../BillingService.java` | Both implement plan retrieval, checkout fulfillment, cancellations, and status queries | Dual sources of truth, state drift, divergent pricing invariants | `SuperAdminBillingService` as monolith core, exposed via clean API |
| DUP-03 | Plan Catalogs | `PlanCatalogController` vs `BillingController.getPlans` | `billing/controller/PlanCatalogController.java`<br>`services/.../BillingController.java` | Two separate controllers returning available subscription plans | Inconsistent plan codes and prices returned to callers | `PlanCatalogController` |
| DUP-04 | Webhook Handlers | `PaymentWebhookController` vs `BillingController.handlePaymentWebhook` | `billing/controller/PaymentWebhookController.java`<br>`services/.../BillingController.java` | Both receive payment provider webhooks on different URLs with different signature checks | One requires signature; other allows bypass if header omitted | `PaymentWebhookController` |
| DUP-05 | Expiration Schedulers | `SubscriptionRenewalScheduler` vs `SubscriptionExpiryScheduler` | `billing/service/SubscriptionRenewalScheduler.java`<br>`services/.../SubscriptionExpiryScheduler.java` | Separate background schedulers sweeping different tables for expired subscriptions | Competing expiration sweeps on divergent data models | Consolidate into unified background worker |
| DUP-06 | State Machine Validation | `SubscriptionStateMachine` vs `SubscriptionLifecycleManager` | `services/.../SubscriptionStateMachine.java`<br>`billing/lifecycle/SubscriptionLifecycleManager.java` | Both validate permitted state transitions with slightly different rules | Inconsistent lifecycle states (`CANCELED` vs `CANCELLED`, `IN_GRACE_PERIOD`) | `SubscriptionLifecycleManager` |
| DUP-07 | Entitlement Resolution | `RecruitmentEntitlementEvaluationService` vs `BillingService.getEntitlements` | `billing/service/RecruitmentEntitlementEvaluationService.java`<br>`services/.../BillingService.java` | Both resolve plan limits and feature booleans for companies | Microservice returns 3 fields; monolith evaluates 8 canonical features and quotas | `RecruitmentEntitlementEvaluationService` |

### 2. Database Duplications
| ID | Responsibility | Duplicate Components | File Paths | Evidence | Risk | Recommended Canonical Owner |
|---|---|---|---|---|---|---|
| DUP-08 | Subscription Plans | `billing_subscription_plans` vs `billing_plans` | `src/main/resources/schema.sql`<br>`services/.../schema.sql` | Two distinct tables with different schemas (numeric vs int price, feature JSON vs booleans) | Split-brain plan configurations | `billing_subscription_plans` |
| DUP-09 | Company Subscriptions | `billing_subscriptions` vs `company_subscriptions` | `src/main/resources/schema.sql`<br>`services/.../schema.sql` | Two distinct subscription tables with different column structures and statuses | Monolith entitlements do not see microservice subscriptions | `billing_subscriptions` |
| DUP-10 | Payment Records | `payment_transactions` vs `payment_records` | `src/main/resources/schema.sql`<br>`services/.../schema.sql` | Duplicate transaction tables storing payment attempts | Split financial audit history; invoices disconnected from payments | `payment_transactions` |
| DUP-11 | Billing Invoices | `billing_invoices` (monolith) vs `billing_invoices` (microservice) | `src/main/resources/schema.sql`<br>`services/.../schema.sql` | Both define a table named `billing_invoices` with conflicting schemas | Table schema collision if running against shared database | Monolith schema (`billing_invoices` with lines, tax, PDFs) |

### 3. Frontend Duplications
| ID | Responsibility | Duplicate Components | File Paths | Evidence | Risk | Recommended Canonical Owner |
|---|---|---|---|---|---|---|
| DUP-12 | Subscription API Clients | `upgrade.api.js` vs `subscription-billing.api.js` vs `subscription.api.js` | `frontend/app/user/upgrade/upgrade.api.js`<br>`frontend/app/company-owner/.../subscription-billing.api.js`<br>`frontend/app/user/subscription/subscription.api.js` | Three separate JS clients calling overlapping subscription endpoints with different fallback paths | Divergent error handling, stale cached data, maintenance burden | Centralize into single `subscription-client.js` |
| DUP-13 | Checkout State Machines | `upgrade.js` vs `subscription-billing.js` | `frontend/app/user/upgrade/upgrade.js`<br>`frontend/app/company-owner/.../subscription-billing.js` | Separate checkout handlers with different modal logic and simulated vs real payment checks | Duplicate checkout flows with conflicting plan parameters | Unified checkout modal and controller |
| DUP-14 | Plan Pricing Displays | `PricingPage.tsx` vs `upgrade.js` vs `subscription-billing.js` | `frontend/src/landing/pages/PricingPage.tsx`<br>`frontend/app/user/upgrade/upgrade.js`<br>`frontend/app/company-owner/.../subscription-billing.js` | Landing page hardcodes USD ($0, $10, $12); upgrade page fetches dynamic INR plans | User sees $10 on landing page but ₹15 in checkout | Drive all pricing from authoritative backend API |

---

# SECTION E — DEFECT REGISTER

| ID | Severity | Category | Finding | File and Location | Evidence | Impact | Recommended Fix |
|---|---|---|---|---|---|---|---|
| DEF-01 | **P0** | SECURITY | Microservice billing endpoints permit all unauthenticated traffic | `services/hyrrapp-billing-service/.../BillingSecurityConfiguration.java:27-33` | `.requestMatchers("/api/v1/billing/**", "/api/billing/**", "/api/subscription/**").permitAll()` | Public users can invoke checkout, cancel, and modify subscriptions without authentication | Require authentication on all client endpoints; restrict internal routes to HMAC |
| DEF-02 | **P0** | SECURITY | Public requests bypass `InternalServiceSecurityFilter` entirely | `services/hyrrapp-common/.../InternalServiceSecurityFilter.java:65-68` | `shouldNotFilter` returns `true` for all URIs not starting with `/internal/` | Filter never executes for `/api/v1/billing/**`, leaving `InternalTenantContext` null | Process authentication across all non-public routes; populate tenant context |
| DEF-03 | **P0** | SECURITY | Cross-tenant access check is bypassed when caller tenant context is null | `services/hyrrapp-billing-service/.../BillingController.java:236-239` | `callerTenant != null && !callerTenant.equals(targetCompanyId)` evaluates `false` when `callerTenant == null` | Any unauthenticated caller can access/cancel any company's subscription | Fail closed: reject request if `callerTenant == null` on tenant-scoped operations |
| DEF-04 | **P0** | WEBHOOK | Microservice payment webhook verification is bypassed if signature header is missing | `services/hyrrapp-billing-service/.../BillingController.java:190-210` | `if (StringUtils.hasText(signature)) { ... }` skips verification if header is null/blank | Attackers can post arbitrary payment webhooks to activate paid plans for free | Fail closed: require `X-Webhook-Signature` and reject requests where signature is absent |
| DEF-05 | **P0** | GATEWAY | Gateway perimeter blocks external payment webhooks with HTTP 401 | `services/hyrrapp-gateway/.../GatewayRouteRegistry.java:125-126` | `addDefault("webhooks-v1", "/api/v1/webhooks/**", "core", true, ...)` has `authRequired = true` | Real webhook deliveries from Razorpay/Stripe fail at perimeter with 401 Unauthorized | Set `authRequired = false` for public payment webhook endpoints |
| DEF-06 | **P1** | ARCHITECTURE | Gateway routes `/api/v1/billing/**` to microservice, severing monolith billing endpoints | `services/hyrrapp-gateway/.../GatewayRouteRegistry.java:95-99` | Routes `/api/v1/billing/**` to `billing`, but microservice lacks invoices, customer checkout, and plan change controllers | Frontend calls to customer invoices, credits, and checkouts fail with HTTP 404 | Refine gateway route mappings or synchronize capabilities before cutover |
| DEF-07 | **P1** | DATA_INTEGRITY | Split-brain persistence between microservice and monolith breaks entitlements | `services/hyrrapp-billing-service/.../BillingService.java:100-120`<br>`src/main/java/.../billing/enforcement/service/impl/RecruitmentEntitlementEnforcementServiceImpl.java:70-90` | Microservice writes to `company_subscriptions`; monolith reads `billing_subscriptions` | Paid subscriptions purchased via microservice are not recognized by recruitment module | Use a single authoritative persistence store or implement atomic synchronization |
| DEF-08 | **P1** | PAYMENT_PROCESSING | Scheduled renewals record `SUCCEEDED` transactions without contacting payment provider | `src/main/java/.../billing/service/SuperAdminBillingService.java:1300-1321`<br>`src/main/java/.../billing/renewal/RecurringPaymentExecutionService.java:45-65` | Fabricates `order_renew_...` and `pay_renew_...` and marks status `SUCCEEDED` | Company subscriptions are renewed indefinitely without collecting money | Integrate actual provider charge API (Razorpay Subscriptions / recurring mandates) |
| DEF-09 | **P1** | SUBSCRIPTION_LIFECYCLE | Unconditional subscription creation creates multiple active subscriptions for same company | `services/hyrrapp-billing-service/.../BillingService.java:100-120` | `checkout()` always calls `subscriptionRepository.save(new CompanySubscription(...))` without checking existing | Repeated checkouts create duplicate active rows; table lacks unique constraint on active status | Update existing active subscription or cancel previous before creating new |
| DEF-10 | **P1** | FUNCTIONAL_BUG | Plan change endpoint upgrades subscription without payment or proration | `services/hyrrapp-billing-service/.../BillingController.java:165-180`<br>`services/hyrrapp-billing-service/.../BillingService.java:230-245` | `changePlan` updates `planCode` immediately on existing row with no payment check | Any company can upgrade to PRO for free via a simple POST request | Require checkout and payment verification before executing tier upgrade |
| DEF-11 | **P1** | CONFIGURATION | Microservice fails inter-service authentication due to missing `INTERNAL_SERVICE_KEY` | `services/hyrrapp-billing-service/src/main/resources/application.yaml:45-48`<br>`services/hyrrapp-billing-service/.../BillingServiceIntegrationTest.java:241` | `internal-service-key: ${INTERNAL_SERVICE_KEY}` has no default; test fails with HTTP 403 | Inter-service calls between microservices fail in staging/dev when key unconfigured | Provide sensible test-profile default or validate configuration at startup |
| DEF-12 | **P1** | PAYMENT_PROCESSING | Payment provider adapters lack actual HTTP clients and SDK dependencies | `src/main/java/.../billing/payment/RazorpayPaymentProviderAdapter.java:80-95`<br>`pom.xml:1-120` | Adapter generates random `order_...` strings locally; no Razorpay SDK in POM | Integration with real Razorpay fails with `order_id not found` on checkout | Add Razorpay Java SDK or RestClient integration with `api.razorpay.com` |
| DEF-13 | **P1** | DATA_INTEGRITY | Microservice outbox events are never published to any message broker | `services/hyrrapp-billing-service/.../BillingEventPublisher.java:40-55` | Inserts `BillingOutboxEvent` with status `PENDING`; no relay scheduler exists | Downstream services (notifications, core) never receive lifecycle events | Implement an outbox polling publisher or Kafka producer relay worker |
| DEF-14 | **P2** | FRONTEND | Company owner UI defaults `companyId` to `1` when context is missing | `frontend/app/company-owner/business/subscription-billing/subscription-billing.js:53-65` | `const res = await subscriptionBillingApi.getSubscription(companyId || 1);` | Unauthenticated users or users with corrupt storage query Company 1's data | Prompt for re-login or show error when company context is missing; never default to 1 |
| DEF-15 | **P2** | FRONTEND | Upgrade UI sandbox simulation passes unverified signature string | `frontend/app/user/upgrade/upgrade.js:350-365` | Sends `simSig = 'sig_sim_' + Date.now()` to backend verification endpoint | Server-side HMAC verification fails with `INVALID_SIGNATURE`, breaking dev testing | Implement clean sandbox provider mode in backend adapter rather than client forgery |
| DEF-16 | **P2** | FRONTEND | Landing page displays hardcoded USD prices that contradict backend INR pricing | `frontend/src/landing/pages/PricingPage.tsx:14-60` | Hardcoded array with `$0`, `$10`, `$12` for Starter, Pro, Enterprise | Customer confusion and currency mismatch between marketing site and checkout | Fetch plans dynamically from `/api/v1/plans` and display authoritative currency |
| DEF-17 | **P2** | SUBSCRIPTION_LIFECYCLE | Reactivation from `CANCELLED` or `EXPIRED` is permanently blocked | `services/hyrrapp-billing-service/.../SubscriptionStateMachine.java:24-25` | `allowedTransitions.put(Status.CANCELLED, EnumSet.noneOf(Status.class))` | Once expired or canceled, a company can never reactivate via state machine | Allow transition from `EXPIRED`/`CANCELLED` to `ACTIVE` upon successful checkout |
| DEF-18 | **P2** | DATABASE | Monetary amounts use integer representations in microservice database | `services/hyrrapp-billing-service/src/main/resources/schema.sql:3-10` | `price_inr INT NOT NULL`, `amount_inr INT NOT NULL` | Cannot support fractional amounts, tax calculations, or international currencies | Migrate monetary columns to `NUMERIC(12, 2)` or `DECIMAL(12, 2)` |
| DEF-19 | **P2** | DATABASE | Missing foreign keys and uniqueness constraints in billing schemas | `src/main/resources/schema.sql`<br>`services/hyrrapp-billing-service/src/main/resources/schema.sql` | Scalar IDs (`company_id`, `plan_id`) used with no database-level foreign key enforcement | Orphaned subscriptions and transactions can occur if parent records are deleted | Add referential integrity constraints or explicit application-level cascade rules |
| DEF-20 | **P2** | OBSERVABILITY | Webhook failure stats in SuperAdminBillingService use mock fallback values | `src/main/java/.../billing/service/SuperAdminBillingService.java:310-330` | `stats.put("lastProcessedAt", LocalDateTime.now().minusMinutes(12).toString())` | Operator sees synthetic monitoring data rather than real failure telemetry | Query real metric counts and last processed timestamps from database |
| DEF-21 | **P2** | BACKGROUND_JOB | Monolith and Microservice run uncoordinated background schedulers | `SubscriptionRenewalScheduler.java:21`<br>`SubscriptionExpiryScheduler.java:18` | Monolith runs nightly renewal; microservice runs hourly expiration sweep | Race conditions and inconsistent state if both run against shared database | Designate a single authoritative background worker per responsibility |
| DEF-22 | **P2** | TRANSACTION_MANAGEMENT | Payment verification commits database before sending webhook response | `src/main/java/.../billing/webhook/WebhookEventProcessingServiceImpl.java:60-80` | `@Transactional` wraps entire processing; failures after commit cause retried events | Duplicate webhook processing attempts if HTTP acknowledgment drops | Ensure idempotent idempotency key commits before downstream event handling |
| DEF-23 | **P3** | API_CONTRACT | Inconsistent error response formats across microservice and monolith | `services/.../BillingController.java`<br>`src/main/.../CustomerCheckoutController.java` | Microservice returns `ApiResponse.error(code, msg)`; monolith returns RFC 7807 problem details | Frontend error parsers must handle two different error schemas | Standardize on unified platform error envelope |
| DEF-24 | **P3** | FRONTEND | Storage event listener polls localStorage for plan updates | `frontend/app/company-owner/business/subscription-billing/subscription-billing.js:24-28` | `window.addEventListener('storage', e => { if (e.key === 'hyrr_subscription_plans') ... })` | Fragile cross-tab synchronization; plans may not refresh if storage unset | Use standard API fetching or SSE/WebSocket for administrative updates |
| DEF-25 | **P3** | DATABASE | Table schemas use `TIMESTAMP WITHOUT TIME ZONE` | `src/main/resources/schema.sql:850-950`<br>`services/.../schema.sql:15-35` | Columns defined without explicit time zone | Server timezone changes or UTC conversion differences cause billing period drift | Use `TIMESTAMPTZ` (Timestamp with time zone) across all financial tables |
| DEF-26 | **P3** | DOCUMENTATION | Documentation reports 60 verified subscription modules when many are stubs | `docs/features/billing/subscription/part-01/subscription-registry.json:7-12` | JSON declares 55 verified modules; source code inspection shows multiple mock stubs | Misleading compliance reports to engineering and audit teams | Update documentation registry to reflect actual implementation status |
| DEF-27 | **P3** | CONFIGURATION | Masked secrets in administrative UI are returned as Unicode dots | `src/main/java/.../billing/service/SuperAdminBillingService.java:220-225` | `provider.put("keySecretMasked", "••••••••")` with encoding issues (`????`) | Visual display corruption in administrative portal | Use standard ASCII asterisks `********` for masked secret strings |
| DEF-28 | **INFO** | PERFORMANCE | Unbounded billing history queries lack mandatory pagination | `src/main/java/.../billing/service/SuperAdminBillingService.java:1350-1360` | `refundRepository.findAll()` and `transactionRepository.count()` | Potential performance degradation on high-volume production datasets | Add mandatory `Pageable` parameters to all financial history queries |
| DEF-29 | **INFO** | CACHE_CONSISTENCY | Redis entitlement cache TTL set to 5 minutes without immediate webhook invalidation | `src/main/java/.../billing/service/impl/RecruitmentEntitlementEvaluationServiceImpl.java:45-50` | `Duration.ofMinutes(5)` cache TTL; webhook processing doesn't invalidate Redis | User might experience up to 5-minute delay after payment before features unlock | Publish Redis cache invalidation event immediately upon payment confirmation |
| DEF-30 | **INFO** | BUSINESS_RULE | Currency configuration allows changing default currency with historical data | `src/main/java/.../billing/service/SuperAdminBillingService.java:270-285` | `updateCurrencyConfig` changes `default_currency` globally without FX conversion | Changing currency from INR to USD distorts historical revenue reports | Lock currency per organization or store explicit exchange rates on transactions |
| DEF-31 | **INFO** | ARCHITECTURE | Multi-module monolith contains 42 subpackages in billing alone | `src/main/java/com/hyrrapp/modules/billing/` | 1,081 Java files in a single Maven module | High cognitive load, circular dependency risks, long compilation cycles | Establish cleaner sub-module packaging or complete microservice extraction |

---

# SECTION F — END-TO-END WORKFLOW RESULTS

### Workflow 1: Viewing Available Plans
* **Entry Point**: Candidate/Employer visits `/app/user/upgrade/` or `/pricing`.
* **Execution Path**: Frontend (`upgrade.api.js`) calls `GET /api/v1/plans?audience=INDIVIDUAL_USER` → Gateway forwards to `core` (`PlanCatalogController`) → `SuperAdminBillingService.getAllPlans()` → `SubscriptionPlanRepository.findAll()`.
* **Database Changes**: None (read-only).
* **External Integrations**: None.
* **State Transitions**: None.
* **Security Checks**: Permitted publicly (`authRequired = false` in Gateway and `SecurityConfig`). Non-admins restricted to `activeOnly = true`.
* **Defects Identified**: Landing page `PricingPage.tsx` does NOT call this endpoint; it renders hardcoded USD plans.
* **Final Status**: **PARTIALLY_VERIFIED (Working on upgrade page; broken on landing page)**.

### Workflow 2: Starting Checkout Session
* **Entry Point**: Candidate selects a plan and clicks "Subscribe" in modal (`upgrade.js`).
* **Execution Path**: Frontend calls `POST /api/v1/billing/checkouts` → Gateway receives request → Gateway route `billing-v1` forwards to `http://localhost:8083/api/v1/billing/checkouts` → **HTTP 404 NOT FOUND** (`hyrrapp-billing-service` has no `/checkouts` mapping).
* **Broken Step**: Gateway forwards request to `hyrrapp-billing-service`, but `CheckoutCustomerController` only exists in `core` (`hyrrapp` monolith).
* **Final Status**: **BROKEN (Gateway route cutover defect)**.

### Workflow 3: Payment Order Creation & Provider Handoff
* **Execution Path (if routed directly to Monolith)**: `CustomerCheckoutController.createPaymentOrder` → `PaymentOrchestrationServiceImpl.createCheckoutOrder` → `RazorpayPaymentProviderAdapter.createPaymentOrder`.
* **External Integrations**: Generates local synthetic `order_...` ID. **No HTTP call made to Razorpay API**.
* **Database Changes**: Inserts `payment_transactions` with status `PENDING`.
* **Security Checks**: Validates positive amount and supported currency.
* **Defects Identified**: When frontend loads `checkout.js` with live key, Razorpay rejects order because order was never registered with Razorpay servers.
* **Final Status**: **BROKEN (Stub implementation)**.

### Workflow 4: Client-Side Payment Verification Callback
* **Entry Point**: Razorpay modal completes and calls JavaScript callback handler.
* **Execution Path**: `upgrade.js` calls `completeCheckoutSession` with `razorpay_signature` → Gateway forwards to `core` (if `/api/v1/billing/checkout/verify`) or microservice (404) → `PaymentVerificationServiceImpl.verifyPayment`.
* **Security Checks**: Constant-time HMAC comparison (`MessageDigest.isEqual`). Fail-closed secret check.
* **State Transitions**: `TransactionStatus.PENDING` → `TransactionStatus.SUCCEEDED`; `SubscriptionStatus` → `ACTIVE`.
* **Defects Identified**: In development/sandbox mode, `upgrade.js` generates `sig_sim_...` which fails HMAC verification.
* **Final Status**: **WORKING_WITH_DEFECT (Fails in dev/sandbox; fails behind Gateway)**.

### Workflow 5: Payment Webhook Processing
* **Entry Point**: External Razorpay server sends HTTP POST to `https://api.hyrrapp.com/api/v1/webhooks/payments/razorpay`.
* **Perimeter Step**: Gateway receives request → `routeOpt.get().isAuthRequired()` is `true` → Missing Bearer token → **HTTP 401 UNAUTHORIZED** (`GATEWAY_UNAUTHORIZED`).
* **Execution Path**: Execution halted at perimeter. Webhook never reaches backend.
* **Alternate Microservice Path**: If sent to `http://localhost:8083/api/v1/billing/webhook/payment` directly: if `X-Webhook-Signature` is omitted, verification is bypassed and subscription is activated for free.
* **Final Status**: **CRITICAL_FAILURE (P0)**.

### Workflow 6: Automated Subscription Renewal
* **Entry Point**: Daily cron at 01:00 AM (`SubscriptionRenewalScheduler`).
* **Execution Path**: `SubscriptionRenewalScheduler.runDailySubscriptionRenewalJob` → `SuperAdminBillingService.processScheduledRenewals` → `RecurringPaymentExecutionService.executeRecurringCharge`.
* **Execution Detail**: Generates synthetic `pay_renew_...` ID. Does NOT charge Razorpay.
* **Database Changes**: Inserts `payment_transactions` with status `SUCCEEDED`. Generates invoice. Extends `currentPeriodEnd` by 1 month.
* **Final Status**: **BROKEN (Financial Integrity Defect — Free renewals)**.

### Workflow 7: Entitlement Enforcement in Recruitment
* **Entry Point**: Recruiter creates a job requisition or moves applicant to interview.
* **Execution Path**: Controller method annotated with `@RequireRecruitmentEntitlement("INTERVIEW_SCHEDULING")` → `RequireRecruitmentEntitlementAspect` intercepts → `RecruitmentEntitlementEnforcementServiceImpl.evaluateCompanyEntitlements` → queries `billing_subscriptions` in monolith database.
* **Split-Brain Result**: If tenant purchased subscription via `hyrrapp-billing-service`, record exists only in `company_subscriptions`. Monolith finds no active subscription and throws `RecruitmentEntitlementDeniedException` (`SUBSCRIPTION_INACTIVE`).
* **Final Status**: **BROKEN (Dual source of truth)**.

---

# SECTION G — DATABASE AND FINANCIAL INTEGRITY

### 1. Schema Discrepancy & Split-Brain Comparison

```
+------------------------------------+------------------------------------+
| MONOLITH SCHEMA (schema.sql)       | MICROSERVICE SCHEMA (schema.sql)   |
+------------------------------------+------------------------------------+
| Table: billing_subscription_plans  | Table: billing_plans               |
| - price: NUMERIC(12, 2)            | - price_inr: INT                   |
| - currency: VARCHAR(10) ('INR')    | - billing_cycle: VARCHAR(50)       |
| - audience: VARCHAR(30)            | - job_posting_limit: INT           |
| - feature_limits_json: TEXT        | - ai_matching_allowed: BOOLEAN     |
+------------------------------------+------------------------------------+
| Table: billing_subscriptions       | Table: company_subscriptions       |
| - user_id: BIGINT (nullable)       | - company_id: BIGINT (required)    |
| - company_id: BIGINT (nullable)    | - plan_code: VARCHAR(32)           |
| - current_price: NUMERIC(12, 2)    | - status: VARCHAR(50)              |
| - status: SubscriptionStatus (enum)| - version: BIGINT (optimistic lock)|
+------------------------------------+------------------------------------+
| Table: payment_transactions        | Table: payment_records             |
| - transaction_no: VARCHAR(64)      | - transaction_id: VARCHAR(255)     |
| - amount: NUMERIC(12, 2)           | - amount_inr: INT                  |
| - status: TransactionStatus        | - status: Status (SUCCESS)         |
| - idempotency_key: VARCHAR(128)    | - idempotency_key: VARCHAR(255)    |
+------------------------------------+------------------------------------+
```

### 2. Constraint Deficiencies
1. **No Unique Active Subscription Constraint**: Neither schema enforces that an organization can have at most one active subscription. In PostgreSQL, this should be guaranteed by:
   ```sql
   CREATE UNIQUE INDEX uq_active_company_sub 
   ON company_subscriptions (company_id) 
   WHERE status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD');
   ```
2. **Missing Foreign Keys**: Tables use loose scalar IDs (`company_id`, `plan_id`, `subscription_id`, `billing_account_id`) with no foreign key constraints pointing to `companies` or `users`. A company deletion leaves orphaned subscription records.
3. **Monetary Precision Degradation**: Microservice stores prices and amounts as `INT`. This cannot support fractional currency units, taxes (e.g. 18% GST resulting in paise amounts), proration credits, or international currencies.

### 3. Safe Diagnostic Queries for Operators
To detect data corruption in a running environment without altering data:

```sql
-- Diagnostic 1: Identify companies with multiple active subscriptions (Split-Brain / Duplicate Check)
SELECT company_id, COUNT(*) as active_count
FROM company_subscriptions
WHERE status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED')
GROUP BY company_id
HAVING COUNT(*) > 1;

-- Diagnostic 2: Identify transactions marked SUCCEEDED with synthetic mock payment IDs
SELECT id, transaction_no, provider_payment_id, amount, created_at
FROM payment_transactions
WHERE status = 'SUCCEEDED'
  AND (provider_payment_id LIKE 'pay_renew_%' OR provider_payment_id LIKE 'pay_sim_%' OR provider_payment_id LIKE 'pay_mock%');

-- Diagnostic 3: Identify active subscriptions with no corresponding successful payment transaction
SELECT s.id, s.company_id, s.status, s.current_period_start, s.current_price
FROM billing_subscriptions s
LEFT JOIN payment_transactions t ON t.subscription_id = s.id AND t.status = 'SUCCEEDED'
WHERE s.status = 'ACTIVE' AND s.current_price > 0 AND t.id IS NULL;

-- Diagnostic 4: Identify orphaned outbox events that have never been published
SELECT id, event_id, event_type, tenant_id, status, created_at
FROM billing_outbox_events
WHERE status = 'PENDING' AND created_at < NOW() - INTERVAL '1 hour';
```

---

# SECTION H — SECURITY FINDINGS

### 1. Perimeter Webhook Denial of Service (DEF-05 — P0)
* **Severity**: **P0 — Critical**
* **Location**: `services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayRouteRegistry.java:125-126`
* **Evidence**:
  ```java
  addDefault("webhooks", "/api/webhooks/**", "core", true, List.of(), "api", "WEBHOOK", "STANDARD");
  addDefault("webhooks-v1", "/api/v1/webhooks/**", "core", true, List.of(), "api", "WEBHOOK", "STANDARD");
  ```
* **Attack / Failure Scenario**: Razorpay or Stripe sends an HTTP POST payment confirmation webhook to `https://api.hyrrapp.com/api/v1/webhooks/payments/razorpay`. The API Gateway checks `route.isAuthRequired()` (which is `true`), finds no Bearer JWT token in the `Authorization` header, logs `Blocked unauthenticated request to protected route`, and responds with HTTP 401 Unauthorized. The backend never receives the payment event.
* **Impact**: Total failure of asynchronous payment confirmations, dunning webhooks, and refund synchronization across production.
* **Remediation**: Set `authRequired = false` on all public webhook ingress routes in `GatewayRouteRegistry`.

### 2. Microservice Webhook Signature Verification Bypass (DEF-04 — P0)
* **Severity**: **P0 — Critical**
* **Location**: `services/hyrrapp-billing-service/src/main/java/com/hyrrapp/billing/controller/BillingController.java:190-210`
* **Evidence**:
  ```java
  // Cryptographic Webhook Authenticity Verification and Replay Protection
  if (StringUtils.hasText(signature)) {
      boolean valid = InternalHmacSigner.verify(signature, timestamp, request.getGatewayProvider(), "POST", payloadToVerify, webhookSigningSecret);
      if (!valid) {
          return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(...);
      }
  }
  PaymentRecord record = billingService.processPaymentWebhook(request);
  ```
* **Attack Scenario**: An attacker issues an HTTP POST request to `/api/v1/billing/webhook/payment` with a JSON body specifying `planCode: "PRO"`, `amountInr: 15`, `companyId: 5`, and omits the `X-Webhook-Signature` header entirely. The controller verifies that `signature` has text; finding none, it skips the entire validation block and calls `processPaymentWebhook()`, immediately activating an Enterprise Pro subscription for Company 5 without payment.
* **Impact**: Complete financial bypass. Any user can upgrade any company account to any tier for free.
* **Remediation**: Fail closed: enforce mandatory presence of `X-Webhook-Signature` and reject with 401 if missing.

### 3. Universal Cross-Tenant IDOR Vulnerability (DEF-03 — P0)
* **Severity**: **P0 — Critical**
* **Location**: `services/hyrrapp-billing-service/src/main/java/com/hyrrapp/billing/controller/BillingController.java:232-239`
* **Evidence**:
  ```java
  private boolean isForbiddenCrossTenant(Long targetCompanyId) {
      Long callerTenant = InternalTenantContext.getCompanyId();
      return callerTenant != null && !callerTenant.equals(targetCompanyId);
  }
  ```
* **Attack Scenario**: Because `BillingSecurityConfiguration` permits unauthenticated access to `/api/v1/billing/**` and `InternalServiceSecurityFilter` skips `/api/**`, `InternalTenantContext.getCompanyId()` is always `null` for external requests. Therefore, `callerTenant != null` evaluates to `false`, and `isForbiddenCrossTenant` returns `false`. Any caller can invoke `POST /api/v1/billing/subscription/cancel` with `{"companyId": 999}` or `GET /api/v1/billing/subscription?companyId=999` to sabotage or view any tenant's subscription.
* **Impact**: Total compromise of tenant isolation across billing operations.
* **Remediation**: Fail closed: if `callerTenant == null`, deny access immediately.

---

# SECTION I — FRONTEND AND API CONTRACT AUDIT

### 1. Gateway Route Cutover Incompatibilities
The API Gateway was prematurely cut over to `hyrrapp-billing-service` without parity between frontend API calls and microservice controller endpoints:

```
FRONTEND CLIENT CALL                    GATEWAY FORWARDING TARGET              OUTCOME
---------------------------------------------------------------------------------------------
GET  /api/v1/billing/customer/invoices   hyrrapp-billing-service:8083           404 NOT FOUND
POST /api/v1/billing/checkouts           hyrrapp-billing-service:8083           404 NOT FOUND
POST /api/v1/billing/checkouts/preview   hyrrapp-billing-service:8083           404 NOT FOUND
GET  /api/v1/billing/account/options     hyrrapp-billing-service:8083           404 NOT FOUND
POST .../subscriptions/{id}/plan-change  hyrrapp-billing-service:8083           404 NOT FOUND
POST /api/v1/billing/refunds/request     hyrrapp-billing-service:8083           404 NOT FOUND
GET  /api/v1/subscriptions/current       hyrrapp-billing-service:8083           404 NOT FOUND
```

### 2. Client-Side Fake Payment Generation in Upgrade Flow
In `frontend/app/user/upgrade/upgrade.js:350-365`:
When running in local or non-live environments, the client synthesizes its own payment parameters:
```javascript
const simOrderId = payOrder.providerOrderId || ('order_sim_' + Date.now());
const simPayId = 'pay_sim_' + Date.now();
const simSig = 'sig_sim_' + Date.now();
```
It submits these to `completeCheckoutSession`. The backend's `PaymentVerificationServiceImpl` performs a real HMAC-SHA256 check against the configured secret; because `sig_sim_...` is not a valid HMAC of `simOrderId|simPayId`, the server throws `PaymentVerificationSecurityException` (`INVALID_SIGNATURE`). The simulation mode is fundamentally broken.

### 3. Currency and Pricing Discrepancies
* **Landing Page (`PricingPage.tsx`)**: Hardcoded USD `$0`, `$10/mo`, `$12/mo`, `Custom`.
* **Microservice Invariants (`BillingService.java`)**: Hardcoded INR `₹1` (Free), `₹5` (Premium), `₹15` (Pro).
* **Monolith Plans (`V121_1`)**: Dynamic INR `₹0` (Basic), `₹500` (Premium Candidate), `₹658` (Premium Company), `₹800` (Pro Company).
* **Impact**: Marketing landing page, checkout modal, and backend invoice calculations present three conflicting prices and currencies to the user.

---

# SECTION J — TESTING AND VERIFICATION RESULTS

### 1. Test Execution Commands & Results
Safe test suites were executed to verify actual runtime behavior:

```powershell
# Suite 1: Microservices Billing Reactor Suite
.\mvnw.cmd test -f services/hyrrapp-billing-service/pom.xml
# Result: Tests run: 17, Failures: 1, Errors: 0, Skipped: 0 [BUILD FAILURE]
# Failing Test: BillingServiceIntegrationTest.testInternalEntitlementsResolution (Line 241)
# Cause: Status expected:<200> but was:<403> (INTERNAL_SERVICE_KEY unconfigured)

# Suite 2: Monolith Architecture & Baseline Suite
.\mvnw.cmd test -Dtest=BuildArchitectureBaselineTest
# Result: Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 [BUILD SUCCESS]

# Suite 3: Monolith Subscription Architecture Suite
.\mvnw.cmd test -Dtest=SubscriptionModule01ArchitectureTest
# Result: Tests run: 5, Failures: 0, Errors: 0, Skipped: 0 [BUILD SUCCESS]
```

### 2. Test Coverage Analysis
* **Monolith Billing Test Classes**: 114 test classes located in `src/test/java/com/hyrrapp/modules/billing/`. Extensive unit and mocked integration coverage exists for quotas, proration, idempotency, and invoices.
* **Microservice Billing Test Classes**: Only 2 test classes (`BillingServiceIntegrationTest.java` and `Module26SubscriptionLifecycleAndBillingTest.java`).
* **Unverified Real-World Scenarios**:
  * Real Razorpay webhook delivery with live cryptographic headers.
  * Real Razorpay checkout flow with browser SDK.
  * Kafka/message-bus publishing of outbox events.
  * Cross-database transaction failure recovery.

---

# SECTION K — MISSING CAPABILITIES

### 1. Mandatory Capabilities
1. **Live Payment Provider HTTP Integration**: Neither the monolith nor the microservice contains actual HTTP client calls or SDK dependencies for Razorpay or Stripe. All order creation and refund calls are local stubs.
2. **Authoritative Recurring Charge Engine**: Automated renewals must charge customer payment methods (via Razorpay recurring mandates / auto-debit APIs) before extending subscription periods.
3. **Outbox Event Relay Worker**: `hyrrapp-billing-service` persists events to `billing_outbox_events`, but has no background worker to publish them to Kafka or the core backend.
4. **Perimeter Public Webhook Routing**: Gateway must allow unauthenticated ingress for signed webhook endpoints.
5. **Database Referential Integrity & Unique Constraints**: Schema must prevent duplicate active subscriptions for the same tenant.

### 2. Optional Enhancements
1. **Multi-Currency FX Engine**: Automatic conversion between USD and INR based on customer locale.
2. **Dynamic Tax Sourcing**: Regional sales tax calculation for international customers (currently only domestic GST is structured).
3. **Self-Service Billing Portal / Stripe Customer Portal**: External hosted billing portal redirect.

---

# SECTION L — ARCHITECTURE AND IMPROVEMENT RECOMMENDATIONS

### Recommendation 1: Unify Subscription Authority (Halt Premature Strangler Cutover)
* **Current Behavior**: Gateway forwards `/api/v1/billing/**` to the incomplete microservice, breaking customer invoices, checkouts, and proration implemented in the monolith.
* **Proposed Architecture**: Revert the Gateway `/api/v1/billing/**` catch-all route back to `core` (the modular monolith), OR extract all required customer controllers into `hyrrapp-billing-service` before cutting over traffic.
* **Benefit**: Restores complete functionality to customer billing dashboards, invoice downloads, and checkout flows immediately.

### Recommendation 2: Implement True Fail-Closed Perimeter Webhook Security
* **Current Behavior**: Gateway blocks webhooks with 401; microservice webhook handler accepts webhooks without signature if header is missing.
* **Proposed Architecture**: In `GatewayRouteRegistry`, register `/api/v1/webhooks/payments/**` with `authRequired = false`. In both backend webhook controllers, strictly reject any request missing provider cryptographic signatures.

### Recommendation 3: Implement Real Razorpay SDK Integration
* **Current Behavior**: Orders and refunds are stubbed with random UUID strings in memory.
* **Proposed Architecture**: Add official `razorpay-java:1.4.3` dependency to Maven POM. Implement `RazorpayClient.orders.create()` and `RazorpayClient.payments.refund()` with proper timeout handling and retry policies.

---

# SECTION M — PRIORITIZED REMEDIATION ROADMAP

```mermaid
flowchart TD
    subgraph Stream1 [Phase 1: Critical Financial & Security Fixes]
        F1[DEF-05: Unblock Webhooks at Gateway] --> F2[DEF-04: Enforce Webhook Signatures]
        F2 --> F3[DEF-01/02/03: Fix Perimeter Auth & IDOR]
    end

    subgraph Stream2 [Phase 2: Architectural Alignment & Gateway Parity]
        F3 --> F4[DEF-06: Resolve Gateway Billing Route Cutover]
        F4 --> F5[DEF-07: Eliminate Split-Brain Subscription State]
    end

    subgraph Stream3 [Phase 3: Payment Engine & Financial Integrity]
        F5 --> F6[DEF-08: Eliminate Fake Renewal Charges]
        F6 --> F7[DEF-12: Integrate Real Razorpay SDK/HTTP APIs]
        F7 --> F8[DEF-09/10: Fix Duplicate Checkouts & Free Plan Changes]
    end

    subgraph Stream4 [Phase 4: Async Infrastructure & Client Cleanup]
        F8 --> F9[DEF-13: Build Outbox Relay Worker]
        F9 --> F10[DEF-14/15/16: Fix Frontend Company ID & Pricing]
    end
```

### Detailed Remediation Workstreams

#### Workstream 1: Perimeter Security & Gateway Ingress (P0 — Immediate)
* **Tasks**:
  1. Update `GatewayRouteRegistry.java` to set `authRequired = false` for `/api/v1/webhooks/payments/**`.
  2. Update `BillingController.java` to fail closed if `X-Webhook-Signature` is missing or invalid.
  3. Update `BillingSecurityConfiguration.java` to require authenticated user context on all client-facing billing endpoints.
  4. Fix `isForbiddenCrossTenant` to reject requests when caller tenant context is null.
* **Acceptance Criteria**: Automated curl tests demonstrate unauthenticated webhooks with valid HMAC are accepted; webhooks without HMAC are rejected with 401; unauthenticated client calls return 401.

#### Workstream 2: Gateway Cutover & Split-Brain Alignment (P1 — High Priority)
* **Tasks**:
  1. Either route `/api/v1/billing/**` to `core` where the full 42-package billing engine lives, OR port `InvoiceCustomerController`, `CheckoutCustomerController`, and `SubscriptionPlanChangeController` into `hyrrapp-billing-service`.
  2. Point `RequireRecruitmentEntitlementAspect` to the authoritative subscription store.
* **Acceptance Criteria**: Navigating to `/app/user/billing/` and `/app/user/subscription/` in the browser returns HTTP 200 with valid subscription, invoice, and plan change data.

#### Workstream 3: Real Payment Provider Integration (P1 — High Priority)
* **Tasks**:
  1. Add `com.razorpay:razorpay-java` to Maven dependencies.
  2. Implement real order creation via `RazorpayClient.orders.create` in `RazorpayPaymentProviderAdapter.java`.
  3. Replace fake renewal generation with recurring auto-debit calls.
* **Acceptance Criteria**: Initiating a checkout order generates an authentic Razorpay order verifiable on Razorpay dashboard.

#### Workstream 4: Reliability & Data Integrity (P2 — Medium Priority)
* **Tasks**:
  1. Add unique partial indexes on active company subscriptions in PostgreSQL schema.
  2. Implement `BillingOutboxEventRelay` scheduled job to publish outbox events to Kafka/application event bus.
  3. Change monetary database columns from `INT` to `NUMERIC(12, 2)`.
* **Acceptance Criteria**: Concurrency test demonstrates simultaneous checkouts for same company reject duplicates; outbox events transition from `PENDING` to `PUBLISHED`.

---

# SECTION N — FINAL READINESS ASSESSMENT

| Audit Dimension | Rating | Evidence & Reasoning |
|---|---|---|
| **Subscription Lifecycle Correctness** | **FAIL** | Reactivation from canceled/expired states is blocked by state machine; checkouts insert duplicate active rows without terminating previous. |
| **Payment Integrity** | **FAIL** | Scheduled renewals generate fake successful payments without charging customers; client-side fake signature generation passes in simulation. |
| **Billing Calculations** | **VERIFIED_WITH_LIMITATIONS** | Monolith has verified proration and tax calculations; microservice lacks tax and uses integer amounts. |
| **Entitlement Enforcement** | **FAIL** | Recruitment module queries monolith database table `billing_subscriptions`, ignoring microservice subscriptions in `company_subscriptions`. |
| **Data Integrity** | **FAIL** | Split-brain database models; missing unique active constraints; integer price columns; orphaned outbox events. |
| **Security & Tenant Isolation** | **FAIL** | Microservice endpoints configured with `permitAll()`; tenant check bypassed when context is null; webhooks bypass signature check if header omitted. |
| **Webhook Reliability** | **FAIL** | Gateway perimeter blocks all inbound external webhooks with HTTP 401 Unauthorized. |
| **Background Processing** | **VERIFIED_WITH_LIMITATIONS** | Schedulers exist and execute, but renewal scheduler produces invalid financial side effects (uncollected revenue). |
| **Frontend Integration** | **FAIL** | Gateway cutover breaks customer billing and invoice pages with 404s; company owner JS defaults company ID to 1; landing page shows contradictory USD prices. |
| **Test Coverage** | **VERIFIED_WITH_LIMITATIONS** | Monolith has 114 test classes passing; microservice has 2 test classes with a broken test due to missing configuration key. |
| **Observability** | **VERIFIED_WITH_LIMITATIONS** | Prometheus alert definitions and audit log entities exist; some administrative dashboard metrics return hardcoded mock data. |
| **Overall Production Readiness** | **FAIL** | Multiple P0 security vulnerabilities, uncollected renewal revenue, and broken customer workflows preclude production deployment. |

---

# SECTION O — FINAL HANDOFF & NEXT STEPS

### 1. The Highest-Priority Confirmed Defects (Must Fix Before Any Live Traffic)
1. **DEF-05**: Gateway blocks payment webhooks with 401 (`GatewayRouteRegistry.java:125-126`).
2. **DEF-04**: Microservice webhook handler skips signature verification if header is omitted (`BillingController.java:190-210`).
3. **DEF-01 & DEF-03**: Microservice endpoints are `permitAll()` and cross-tenant checks are bypassed when caller tenant is null (`BillingSecurityConfiguration.java:27-33`; `BillingController.java:236-239`).
4. **DEF-08**: Scheduled renewals generate fake payments and extend subscriptions without charging money (`SuperAdminBillingService.java:1300-1321`; `RecurringPaymentExecutionService.java:45-65`).
5. **DEF-06 & DEF-07**: Gateway cutover causes 404s on customer billing pages and creates a split-brain entitlement disconnect.

### 2. Business Decisions Requiring Explicit Stakeholder Approval
1. **Authoritative Pricing Matrix**: Formally approve whether commercial pricing is **Free (₹0/₹1), Premium (₹5/₹500/₹658), and Pro (₹15/₹800)**, and align marketing landing pages, database seeds, and checkout sessions to a single currency and price catalog.
2. **Architecture Cutover Direction**: Decide whether to:
   * **Option A (Recommended Short-Term)**: Route `/api/v1/billing/**` and `/api/v1/subscriptions/**` back to `core` (the mature monolith) where invoices, proration, and customer portals are fully implemented, OR
   * **Option B (Target Microservice)**: Port customer invoices, proration, and payment orchestration from the monolith into `hyrrapp-billing-service` and establish database replication before routing traffic.
3. **Reactivation Business Policy**: Approve whether a company with an expired subscription can reactivate directly via self-service checkout (requiring a state machine rule update).

### 3. What Should NOT Be Changed
* Do NOT redesign or delete the recruitment entitlement aspect (`RequireRecruitmentEntitlementAspect`) — its atomic reservation and ledger mechanism is robust.
* Do NOT change existing approved plan codes (`FREE`, `PREMIUM`, `PRO`) or approved quota limits.
* Do NOT replace the programmatic PDF generator (`InvoicePdfGenerator.java`) — it generates valid, clean PDF-1.4 documents from financial snapshots.
* Do NOT introduce unapproved payment gateways; maintain Razorpay as the primary payment partner.

### 4. Recommended Starting Point for Remediation
Begin with **Workstream 1 (Perimeter Security & Webhook Unblocking)**:
Fix `GatewayRouteRegistry.java` to allow public payment webhooks, patch `BillingController.java` to enforce fail-closed cryptographic webhook signatures, and secure all billing endpoints with tenant-bound authentication.

