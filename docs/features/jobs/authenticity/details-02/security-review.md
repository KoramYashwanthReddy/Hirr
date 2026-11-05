# MODULE 46: APPLICATION SECURITY & FINANCIAL COMPLIANCE REVIEW

**Target Subsystem:** Module 46 — Billing, Payments, Subscriptions & Entitlements  
**Security Framework:** OWASP Top 10, ASVS Level 2, PCI DSS SAQ-A Guidance  

---

## 1. Threat Modeling & Security Controls

| Threat Scenario | Vector / Surface | Implemented Defense Mechanism | Verification Test Evidence | Status |
|---|---|---|---|---|
| **Client-Side Price Tampering** | Manipulating amount in checkout request | Checkout controller disregards client amounts; authoritative price and taxes are recalculated server-side. | `UnifiedCheckoutAndPlanSelectionSecurityTest.testScenarioB_PriceTamperingDefense` | **PASS** |
| **Forged Payment Webhook** | Attacker posting fake `payment.captured` | Cryptographic HMAC SHA256 signature verification over raw request body; fails closed on missing/invalid secret. | `DurableWebhookIngestionSecurityTest.testInvalidSignature_RejectedWith400` | **PASS** |
| **Webhook Replay Attack** | Re-sending captured webhook payloads | Unique index on `billing_webhook_events(provider_event_id)` ensures durable deduplication. | `DurableWebhookIngestionSecurityTest.testDuplicateWebhook_SuppressedGracefully` | **PASS** |
| **Cross-Tenant IDOR on Invoices** | Requesting another company's invoice ID | `BillingOwnershipGuard.assertCanAccessInvoice` verifies tenant boundary and role permissions. | `UnifiedCheckoutAndPlanSelectionSecurityTest.testCrossTenantInvoiceAccessDenied` | **PASS** |
| **Cross-Tenant Subscription Tampering** | Changing subscription of another company | Authenticated user verified against `CompanyMember` status and role; ambient tenancy strictly rejected. | `AllRolesPremiumAndProFeatureMatrixTest.testCrossTenantMembershipDenied` | **PASS** |
| **Separation of Duties Violation** | Operator approving self-requested refund | `RefundApprovalServiceImpl` forbids approval when `requesterId == approverId`. | `RefundOrchestrationSecurityTest.testSelfApprovalProhibited` | **PASS** |
| **DoS via Massive Payload** | Submitting multi-megabyte payloads to webhook | Strict 256 KB payload boundary in `WebhookIngestionServiceImpl`. | `DurableWebhookIngestionSecurityTest.testPayloadExceedingLimit_Rejected` | **PASS** |
| **Posting Quota Race Condition** | Concurrent publishing requests bypassing cap | Mutex lock on `companyId` in `CompanyJobServiceImpl` and atomic DB checks. | `PremiumIntegrationTestingAndFinalVerificationTest.testScenario3_ConcurrentStress` | **PASS** |

---

## 2. Cardholder Data & PCI DSS Scope Minimization

1. **SAQ-A Architecture:** HirrApp does **NOT** collect, process, transmit, or store Primary Account Numbers (PAN), expiration dates, or Card Verification Values (CVV).
2. **Hosted / Tokenized Checkout:** Payment interactions take place via hosted gateway modals (Razorpay / Stripe) or tokenized payment IDs.
3. **Sensitive Logging Redaction:** `SafeHttpLoggingFilter` and `SensitiveDataRedactor` scrub all headers, payloads, and parameters matching sensitive credential patterns before logs are written.
