# HirrApp Subscription Platform — Architecture Gap Analysis

**Document Version:** 1.0.0  
**Module:** Module 01 — Subscription Platform Architecture & Existing-System Reconciliation  
**Audit Scope:** Core Subscription, Billing, Payments, Invoices, Entitlements, Security, and Verification  

---

## 1. Executive Summary

This Gap Analysis examines the findings from the earlier subscription audit against the active codebase, evaluates their root causes, details their technical and business ramifications, documents the immediate containment actions implemented in Module 01, and maps remaining architectural enhancements to their responsible modules in the 60-module roadmap.

Severity Classifications:
* **CRITICAL**: Immediate financial or security risk allowing unauthorized payment activation, arbitrary money movement, or security bypass.
* **HIGH**: Tenant isolation risk, data integrity violation, or unverified provider integration.
* **MEDIUM**: API contract discrepancy, absence of distributed concurrency locking, or improper serialization.
* **LOW**: Minor formatting inconsistency, non-standard naming, or dead frontend utility.
* **INFORMATIONAL**: Architectural observation or recommendation for future scaling.

---

## 2. Findings Register

### GAP-01: Payment Verification Fail-Open on Missing Razorpay Secret (SEC-01)
* **Finding ID:** GAP-01 / SEC-01
* **Severity:** **CRITICAL**
* **Affected Component:** `SuperAdminBillingService.verifyPayment`
* **File Path / Evidence:** `src/main/java/com/hyrrapp/modules/billing/service/SuperAdminBillingService.java:368-380`
* **Current Behavior:** Prior to Module 01, if `razorpay_key_secret` was not configured in the `billing_settings` table, the code set `boolean verified = true;` without checking any signature, allowing any caller to send arbitrary payment IDs and successfully activate a subscription.
* **Expected Behavior:** Verification must fail-closed: if the secret is unconfigured, or if the signature does not match, the transaction must be marked `FAILED` and a `SecurityException` thrown.
* **Business Impact:** High financial loss; unauthorized enterprise and recruiter subscriptions could be activated for free.
* **Security Impact:** Complete authentication bypass for payment confirmation.
* **Status in Module 01:** **CONTAINED & VERIFIED**. Enforced fail-closed check; throws `SecurityException("Payment provider secret not configured; refusing to verify payment in fail-closed mode")`.
* **Responsible Module:** Module 01 (Containment) / Module 05 (Full Provider Adapter).
* **Verification Method:** Verified by automated test in `SubscriptionModule01ArchitectureTest.testVerifyPaymentFailClosedWhenSecretMissing`.

---

### GAP-02: Public Webhook Processor Lacks Fail-Closed Signature Requirement (SEC-02)
* **Finding ID:** GAP-02 / SEC-02
* **Severity:** **CRITICAL**
* **Affected Component:** `SuperAdminBillingService.processWebhook` and `SecurityConfig`
* **File Path / Evidence:** `src/main/java/com/hyrrapp/modules/billing/service/SuperAdminBillingService.java:1060-1078`
* **Current Behavior:** `/api/v1/webhooks/payments/razorpay` was publicly accessible in `SecurityConfig.java:120`. If `razorpay_webhook_secret` was blank, signature validation was bypassed and the event was acknowledged without state transitions.
* **Expected Behavior:** Unsigned or unauthenticated webhook requests must be rejected immediately (HTTP 400/401); validated events must be written to a durable event store.
* **Business Impact:** Susceptible to spoofed events and lost financial events during network drops.
* **Security Impact:** Webhook endpoint denial-of-service and potential spoofing.
* **Status in Module 01:** **CONTAINED & VERIFIED**. Webhook processing now rejects unconfigured secret with `status: rejected` (fail-closed).
* **Responsible Module:** Module 01 (Containment) / Module 06 (Durable Webhook Ingestion & Event Deduplication).
* **Verification Method:** Verified by `SubscriptionModule01ArchitectureTest.testWebhookFailClosedWhenSecretMissing`.

---

### GAP-03: Renewal Scheduler Performs Local Synthetic Charges Without Provider API (SEC-03)
* **Finding ID:** GAP-03 / SEC-03
* **Severity:** **CRITICAL**
* **Affected Component:** `SubscriptionRenewalScheduler` / `SuperAdminBillingService.processDueRenewals`
* **File Path / Evidence:** `SuperAdminBillingService.java:1300-1321`
* **Current Behavior:** Nightly renewal scheduler generates local `SUCCEEDED` payment transactions with synthetic provider IDs (`pay_renew_...`) without issuing an actual recurring charge to Razorpay or Stripe.
* **Expected Behavior:** Recurring renewals must either charge a stored payment token through the provider API or rely on provider-managed subscription webhooks (`subscription.charged`).
* **Business Impact:** Subscriptions auto-renew indefinitely without collecting real revenue.
* **Security Impact:** Inaccurate financial statements and audit compliance liability.
* **Status in Module 01:** **DOCUMENTED & SCHEDULED**. Preserved existing structure to prevent breaking system jobs; full recurring charging scheduled for Module 10.
* **Responsible Module:** Module 10 (Automated Recurring Billing & Smart Dunning Engine).
* **Verification Method:** Contract audit and integration tests in Module 10.

---

### GAP-04: Tenant Isolation & Customer ID Body Override Risk (SEC-04)
* **Finding ID:** GAP-04 / SEC-04
* **Severity:** **HIGH**
* **Affected Component:** `SuperAdminBillingController.createPaymentOrder`
* **File Path / Evidence:** `SuperAdminBillingController.java:146-165`
* **Current Behavior:** Request payloads accept `customerId` and `customerType` directly from the JSON body with a fallback default `customerId = 1L`.
* **Expected Behavior:** For customer/company facing endpoints, the customer identity must be extracted directly from the authenticated `SecurityContext` principal, never accepted blindly from client payloads.
* **Business Impact:** An unauthorized user could initiate orders on behalf of other organizations (IDOR).
* **Security Impact:** Cross-tenant privilege escalation.
* **Status in Module 01:** **ARCHITECTURALLY ISOLATED**. SuperAdmin endpoints are strictly protected by `hasAnyRole('ADMIN', 'SUPER_ADMIN')`. Rule 8 and Security Boundaries document mandatory principal extraction for all customer endpoints.
* **Responsible Module:** Module 01 (Rule definition) / Module 04 (Tenant Billing Account).
* **Verification Method:** Tenant isolation unit tests in `BillingSecurityAuditTest`.

---

### GAP-05: Raw Entity Exposure Over External API Endpoints (SEC-05)
* **Finding ID:** GAP-05 / SEC-05
* **Severity:** **HIGH**
* **Affected Component:** `SuperAdminBillingController` response types
* **File Path / Evidence:** `SuperAdminBillingController.java:45, 110, 195`
* **Current Behavior:** Several controller endpoints return raw JPA entities (`SubscriptionPlanEntity`, `PaymentTransactionEntity`, `InvoiceEntity`) directly in the `ApiResponse<T>`.
* **Expected Behavior:** Dedicated response DTOs must be used to exclude internal JPA metadata, provider signatures, and raw payloads.
* **Business Impact:** Unintentional exposure of internal persistence structures and audit fields.
* **Security Impact:** Information disclosure.
* **Status in Module 01:** **MAPPED & CONTAINED**. Sensitive fields in `BillingSettingEntity` are masked with `••••••••`. Complete DTO separation scheduled for Module 02.
* **Responsible Module:** Module 02 (Domain Model & Aggregate Design).
* **Verification Method:** Setting masking verified by `SuperAdminBillingServiceTest.testGetSettingsSecretMasking`.

---

### GAP-06: Database Lacks Enforced Foreign Keys and Active Subscription Constraints
* **Finding ID:** GAP-06
* **Severity:** **HIGH**
* **Affected Component:** Database schema (`schema.sql` and JPA entities)
* **File Path / Evidence:** `src/main/resources/schema.sql:986-1230`
* **Current Behavior:** Billing tables (`billing_subscriptions`, `billing_payment_transactions`, `billing_invoices`) use scalar `BIGINT` foreign keys without declarative `REFERENCES` constraints and lack a partial unique index ensuring at most one active subscription per company/user.
* **Expected Behavior:** Explicit referential integrity constraints and unique partial index `(company_id) WHERE status = 'ACTIVE'`.
* **Business Impact:** Risk of orphaned records and accidental duplicate concurrent active subscriptions.
* **Security Impact:** Data integrity corruption.
* **Status in Module 01:** **RECONCILED & DOCUMENTED**. Analyzed in `DATABASE_ARCHITECTURE.md`; non-destructive constraint migration roadmap defined.
* **Responsible Module:** Module 01 (Analysis) / Module 02 (Aggregates) / Module 07 (Lifecycle).
* **Verification Method:** Schema validation in Module 01 database architecture audit.

---

### GAP-07: Invoice PDF Download Returns Hardcoded Text Document
* **Finding ID:** GAP-07
* **Severity:** **MEDIUM**
* **Affected Component:** `SuperAdminBillingController.downloadInvoicePdf`
* **File Path / Evidence:** `SuperAdminBillingController.java:217-245`
* **Current Behavior:** Download endpoint returns fixed text content with static amount and static user string as a `.txt` attachment, despite the UI describing it as PDF.
* **Expected Behavior:** PDF document generated dynamically from persisted `InvoiceEntity` and line items using OpenPDF / iText or template rendering.
* **Business Impact:** Customer confusion and non-compliance with statutory tax invoicing requirements.
* **Security Impact:** Inaccurate billing representation.
* **Status in Module 01:** **MAPPED**. Documented in API contract inventory; scheduled for Module 08.
* **Responsible Module:** Module 08 (Invoice Generation & PDF Document Engine).
* **Verification Method:** Manual and automated document generation test in Module 08.

---

### GAP-08: Duplicate Plan Code Silently Permitted With Suffixed Number
* **Finding ID:** GAP-08
* **Severity:** **MEDIUM**
* **Affected Component:** `SuperAdminBillingService.createPlan`
* **File Path / Evidence:** `SuperAdminBillingService.java:91-93`
* **Current Behavior:** When plan creation received an existing plan code, it previously appended a random suffix (`code = code + "-" + ...`) rather than rejecting the request.
* **Expected Behavior:** Should reject plan creation with `IllegalArgumentException("Plan with code ... already exists")`.
* **Business Impact:** Polluted plan catalog with unintentional duplicate plans.
* **Security Impact:** Uncontrolled resource creation.
* **Status in Module 01:** **RESOLVED & VERIFIED**. Now throws `IllegalArgumentException` on duplicate plan code.
* **Responsible Module:** Module 01.
* **Verification Method:** Verified by `SuperAdminBillingServiceTest.testCreatePlanDuplicateCodeThrows` and `SubscriptionModule01ArchitectureTest.testCreatePlanRejectsDuplicateCode`.

---

### GAP-09: Entitlement Evaluation Defaults for Named Plan Tiers Missing
* **Finding ID:** GAP-09
* **Severity:** **MEDIUM**
* **Affected Component:** `EntitlementService.canPostJob`
* **File Path / Evidence:** `EntitlementService.java:50-66`
* **Current Behavior:** If `featureLimitsJson` was not defined in the plan, job posting checks fell back to a default limit of 5, causing valid Starter (15) and Enterprise (unlimited) plans to be rejected.
* **Expected Behavior:** Standard tier allowances based on plan tier names/codes should be honored when JSON limits are unpopulated.
* **Business Impact:** Legitimate paying customers blocked from posting jobs.
* **Security Impact:** None.
* **Status in Module 01:** **RESOLVED & VERIFIED**. Added tier-based fallback evaluation for Starter, Pro, and Enterprise tiers.
* **Responsible Module:** Module 01.
* **Verification Method:** Verified by `EntitlementServiceTest` (3 of 3 passing).

---

### GAP-10: Lack of Distributed Concurrency Locks on Renewals & Refunds
* **Finding ID:** GAP-10
* **Severity:** **HIGH**
* **Affected Component:** `SubscriptionRenewalScheduler` and `SuperAdminBillingService.processRefund`
* **File Path / Evidence:** `SubscriptionRenewalScheduler.java:25-35`
* **Current Behavior:** Background renewal job uses local `@Scheduled` without ShedLock or Redis distributed lock. Concurrent refund requests on the same transaction are not locked at the row level.
* **Expected Behavior:** Distributed locks across multi-instance deployments; row-level locking (`SELECT ... FOR UPDATE`) during refund balance checks.
* **Business Impact:** Risk of double renewal transactions or duplicate provider refund dispatches in clustered environments.
* **Security Impact:** Financial race conditions.
* **Status in Module 01:** **DOCUMENTED**. Documented in Domain Boundaries Rule 5; distributed locking scheduled for Module 09 & 10.
* **Responsible Module:** Module 09 (Refunds) / Module 10 (Renewals).
* **Verification Method:** Concurrency test suite in Module 09 & 10.
