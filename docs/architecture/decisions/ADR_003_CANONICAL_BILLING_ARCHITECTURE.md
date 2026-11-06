# Architecture Decision Record (ADR) 003
# HirrApp Canonical Billing Architecture & Duplicate Elimination

* **Status**: ACCEPTED
* **Date**: 2026-11-04
* **Deciders**: Enterprise Billing Architect, Principal Software Architect, Application Security Engineer
* **Scope**: Billing, Subscriptions, Payments, API Gateway, Schedulers, and Frontend Integrations

---

## 1. Context and Problem Statement

HirrApp is an enterprise recruitment and applicant tracking platform built on Java 21 and Spring Boot. During architectural analysis and threat modeling of the subscription and billing systems, a critical structural bifurcation was uncovered:

1. **The Modular Monolith (`com.hyrrapp.modules.billing`)**:
   - Contains an enterprise-grade, comprehensive billing implementation (1,081 files, 114 test classes).
   - Features complete tax invoice generation (conforming to PDF-1.4 standards via PDFBox), immutable financial snapshots, credit balance ledgers (`AccountCreditBalanceEntity`), subscription plan changes with real-time proration calculations (`SubscriptionPlanChangeService`), dynamic multi-version plan catalog (`billing_subscription_plans`), and strict recruitment quota enforcement (`RequireRecruitmentEntitlementAspect`).
   - Authoritative database tables: `billing_subscriptions`, `billing_subscription_plans`, `billing_invoices`, `payment_transactions`, `account_credit_balances`.

2. **The Billing Microservice (`services/hyrrapp-billing-service`)**:
   - Contains a rudimentary subscription microservice (39 files, 4 test classes).
   - Lacks customer tax invoice generation, PDF downloads, account credit ledgers, proration calculations, and coupon redemption engines.
   - Operates on a separate, uncoordinated database table (`company_subscriptions`).

3. **Routing and Cutover Inconsistencies**:
   - The API Gateway (`services/hyrrapp-gateway`) previously directed all `/api/v1/billing/**` traffic to the billing microservice (`billing`).
   - Because the microservice lacked customer invoice controllers, checkout session previews, and account credit endpoints, frontend requests from `/app/user/billing/` and `/app/user/upgrade/` returned **HTTP 404 Not Found**, severing invoice downloads and checkout operations.

4. **Conflicting Background Schedulers**:
   - The monolith runs `SubscriptionRenewalScheduler` nightly at 01:00 AM on `billing_subscriptions`.
   - The microservice runs `SubscriptionExpiryScheduler` hourly on `company_subscriptions`.
   - Running both schedulers concurrently against the same physical PostgreSQL instance creates conflicting subscription states and race conditions.

5. **Frontend Currency and Pricing Discrepancies**:
   - The landing page (`frontend/src/landing/pages/PricingPage.tsx`) displayed hardcoded USD prices (`$0`, `$10/mo`, `$12/mo`), directly contradicting the backend's approved plan catalog and pricing invariants (`FREE` = ₹1, `PREMIUM` = ₹5, `PRO` = ₹15).

---

## 2. Decision Drivers

* **Single Source of Truth**: The system must have exactly one authoritative owner and system of record for subscriptions, quotas, and financial transactions.
* **Preservation of Business Rules**: Approved commercial plan tiers (`FREE`, `PREMIUM`, `PRO`) and pricing invariants must remain strictly preserved.
* **Zero Disruption to Customer Invoicing**: Customers must be able to view itemized invoices, download signed PDF-1.4 documents, and execute checkouts without 404 errors.
* **Concurrency and Scheduler Safety**: Duplicate sweeps must be eliminated to prevent data divergence and double-billing or premature expiration.
* **Security & Fail-Closed Ingress**: Cryptographic webhook verification (HMAC-SHA256) and tenant boundary isolation must be maintained without bypasses.

---

## 3. Considered Options

1. **Option A: Force All Traffic to Incomplete Microservice**:
   - Abandon the monolith billing module and redirect all gateway routes to `hyrrapp-billing-service`.
   - *Rejected*: The microservice lacks ~85% of necessary billing capabilities (PDF generation, proration, account credit balances, coupon engines, recruitment aspect integration). Implementing these from scratch would delay production readiness and risk data loss.

2. **Option B: Dual-System Operation with Synchronous Event Sync**:
   - Keep both monolith and microservice active, synchronizing `billing_subscriptions` and `company_subscriptions` via Kafka/RabbitMQ or DB triggers.
   - *Rejected*: Highly fragile, introduces distributed 2PC or eventual consistency latency, dual-maintenance burden, and split-brain subscription states.

3. **Option C (Chosen): Modular Monolith as Canonical Billing Owner with Precision Gateway Routing**:
   - Select the mature modular monolith (`com.hyrrapp.modules.billing`) as the authoritative owner and canonical system of record.
   - Reconfigure API Gateway route ordering using Spring's most-specific path matching so customer invoices, PDF downloads, checkouts, proration, and account options route to `core`, while generic microservice compatibility endpoints remain available.
   - Disable microservice background schedulers by default in production.
   - Align frontend pricing interfaces with backend INR plans.

---

## 4. Decision Outcome

### Canonical Owner & System of Record
* The **Modular Monolith** (`com.hyrrapp.modules.billing`) is designated as the **Authoritative System of Record** for all subscriptions, payments, invoices, credit balances, and entitlement checks.
* The authoritative database tables are:
  - `billing_subscriptions`
  - `billing_subscription_plans`
  - `billing_invoices`
  - `billing_checkout_sessions`
  - `payment_transactions`
  - `account_credit_balances`

### API Gateway Routing Resolution
`services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayRouteRegistry.java` routes the entire public billing and subscription API surface to `core`, including generic and legacy aliases. This keeps plans, customer checkout, admin billing, invoices, lifecycle changes, and entitlements on one owner. The public webhook aliases also route to `core` without JWT authentication; the billing webhook controller validates the provider signature and durably records the event before acknowledging it.

The billing microservice remains available for explicitly internal compatibility operations only. Its public subscription API is not an alternate source of truth and must not be reintroduced into gateway routing until it implements the canonical payment, invoicing, and entitlement contracts against the authoritative billing store.

### Scheduler Deconfliction
* `services/hyrrapp-billing-service/src/main/java/com/hyrrapp/billing/service/SubscriptionExpiryScheduler.java` is updated to `@ConditionalOnProperty(name = "hyrrapp.billing.scheduling.enabled", havingValue = "true", matchIfMissing = false)`.
* In `services/hyrrapp-billing-service/src/main/resources/application.yaml`, `hyrrapp.billing.scheduling.enabled: ${BILLING_SCHEDULING_ENABLED:false}` ensures the microservice scheduler is dormant by default in production, leaving `SubscriptionRenewalScheduler` in the monolith as the sole executor.

### Frontend Pricing Alignment
* `frontend/src/landing/pages/PricingPage.tsx` dynamically loads plans from `/api/v1/plans?audience=INDIVIDUAL_USER` and falls back to canonical plans in INR:
  - `FREE`: Free Starter (₹1 token)
  - `PREMIUM`: Premium Candidate (₹5 / mo)
  - `PRO`: Pro Organization / ATS (₹15 / mo)
* Hardcoded USD prices (`$0`, `$10`, `$12`) are eliminated.

---

## 5. Consequences & Verification

* **Positive**:
  - Eliminates HTTP 404s on customer invoice listing, PDF generation, and checkout session creation.
  - Guarantees transactional integrity: invoice generation, payment receipt, and quota gating share the same PostgreSQL transactions.
  - Zero scheduler race conditions or duplicate sweeps.
  - Consistent pricing displayed across marketing landing pages and authenticated checkout modals.
  - No public API route can create or mutate a second subscription record in `company_subscriptions`.
* **Negative / Trade-offs**:
  - Billing microservice remains a secondary component rather than a standalone standalone autonomous service until full feature parity and database migration are orchestrated in future phases.
* **Automated Test Verification**:
  - `GatewayRouteInventoryAndCompatibilityTest`: 78 tests passed.
  - `RazorpayWebhookSecurityTest`: 9 tests passed.
  - `Module26SubscriptionLifecycleAndBillingTest` & `BillingServiceIntegrationTest`: 42 tests passed.
  - Monolith Billing Test Suite (`DurableWebhookIngestionSecurityTest`, `SubscriptionModule01ArchitectureTest`, `PlanCatalogControllerTest`): 24 tests passed.

