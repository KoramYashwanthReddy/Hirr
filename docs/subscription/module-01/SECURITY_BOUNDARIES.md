# HirrApp Subscription Platform — Security & Authorization Boundaries

**Document Version:** 1.0.0  
**Module:** Module 01 — Subscription Platform Architecture & Existing-System Reconciliation  
**Security Standard:** Zero-Trust Architecture, Role-Based Access Control (RBAC), Fail-Closed Cryptographic Verification  

---

## 1. Application Role Matrix & Permissions

HirrApp defines strict application roles enforced both at the Spring Security filter chain level (`SecurityConfig.java`) and method level (`@PreAuthorize`):

| Role Identifier | Role Scope | Billing Permissions | Prohibited Actions |
|---|---|---|---|
| `ROLE_SUPER_ADMIN` | Platform Wide | Full access: plan creation/deletion, payment gateway keys, global invoices, manual refunds, audit log export, architecture status | None |
| `ROLE_ADMIN` | Platform Operations | Operational billing access: view all subscriptions, transactions, invoices, trigger notifications retry, view architecture status | Modifying core payment gateway secrets |
| `ROLE_COMPANY_OWNER` | Tenant Organization | View company subscription, change plan, add seats, view company invoices, manage billing address | Accessing other company data; accessing super-admin console |
| `ROLE_COMPANY_ADMIN` | Tenant Organization | View company subscription status and usage quotas | Triggering company cancellations or refunds |
| `ROLE_RECRUITER` | Tenant Operations | Consume job posting quotas, view remaining candidate reach-out credits | Viewing financial invoices or modifying payment methods |
| `ROLE_HIRING_MANAGER` | Tenant Operations | Consume interview scheduling quotas | Viewing financial invoices or plan pricing |
| `ROLE_INTERVIEWER` | Tenant Operations | View assigned interview schedules | Any billing or quota modification |
| `ROLE_CANDIDATE` | Individual User | View individual candidate plans, purchase candidate feature add-ons | Accessing company billing data or administrative APIs |

---

## 2. Tenant Isolation & IDOR Protection

* **Customer ID Derivation:** For all non-superadmin billing endpoints, the target customer ID (individual user ID or organization company ID) must be derived directly from the authenticated `SecurityContextHolder.getContext().getAuthentication()` principal or JWT claims.
* **Payload Disregard:** Any `customerId` or `companyId` submitted in request payloads that conflicts with the authenticated JWT identity is automatically rejected with HTTP 403 Forbidden.
* **Security Audit Alerting:** Cross-tenant access attempts immediately dispatch a `TENANT_ISOLATION_VIOLATION` security incident with severity `HIGH` via `BillingSecurityAuditService`.

---

## 3. Cryptographic Fail-Closed Enforcement (SEC-01 & SEC-02)

### A. Payment Signature Verification (SEC-01)
* **Rule:** Payment verification must never fail open.
* **Implementation:** In `SuperAdminBillingService.verifyPayment`:
  1. If `razorpay_key_secret` is empty or unconfigured, the transaction status is marked `FAILED` with `failureReason = "Payment provider secret not configured (fail-closed)"` and a `SecurityException` is thrown.
  2. If the secret is present, `razorpayHelper.verifyPaymentSignature(orderId, paymentId, signature, secret)` computes the HMAC-SHA256 digest over `${orderId}|${paymentId}` and performs constant-time comparison against `signature`.
  3. If verification fails, the transaction is marked `FAILED` and `SecurityException` is thrown.

### B. Webhook Signature Verification (SEC-02)
* **Rule:** Payment webhooks must never be processed without verified signatures.
* **Implementation:** In `SuperAdminBillingService.processWebhook`:
  1. If `razorpay_webhook_secret` is unconfigured, the processor logs a security warning and returns `status: "rejected"` with `message: "Webhook secret not configured"`.
  2. If the signature header is missing or does not match the computed HMAC digest of the raw request body, the event is immediately rejected with HTTP 400.

---

## 4. Sensitive Data Masking & Redaction

* **Billing Settings:** When retrieving settings via `GET /api/super-admin/billing/settings`, any setting where `isSecret = true` (or matching keys `razorpay_key_secret`, `razorpay_webhook_secret`, `stripe_secret_key`) has its value redacted to `••••••••`.
* **API DTOs:** Payment transaction DTOs returned to non-admin clients must never serialize provider signatures, internal private keys, or raw provider payload strings.
* **Log Redaction:** Application logs must never write raw credit card numbers, CVVs, API secret keys, or customer passwords.

---

## 5. Automated Security Verification

The security boundaries defined above are verified by automated tests:

| Security Test Case | Test Class | Verification Objective | Result |
|---|---|---|---|
| `testVerifyPaymentFailClosedWhenSecretMissing` | `SubscriptionModule01ArchitectureTest` | Verify payment verification fails closed when secret is absent | **PASSED** |
| `testVerifyPaymentFailClosedWhenSignatureMismatch` | `SubscriptionModule01ArchitectureTest` | Verify tampered signature is rejected and marked FAILED | **PASSED** |
| `testWebhookFailClosedWhenSecretMissing` | `SubscriptionModule01ArchitectureTest` | Verify missing webhook secret rejects event processing | **PASSED** |
| `testGetSettingsSecretMasking` | `SuperAdminBillingServiceTest` | Verify secret keys are masked with bullet dots | **PASSED** |
| `testLogTenantViolationSecurityAlert` | `BillingSecurityAuditTest` | Verify cross-organization access logs security alert | **PASSED** |
