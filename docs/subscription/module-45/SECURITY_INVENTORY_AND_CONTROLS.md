# Module 45: Security Inventory & Controls Matrix

## Inventory of Protected Billing Components & Enforcement Controls

### 1. Component Security Inventory

| Component / Subsystem | Primary Security Boundary | Sensitive Assets & Invariants | Enforcing Control Class | Authorization Check |
|---|---|---|---|---|
| **Subscription Plan Catalog** | Public REST API (`/api/v1/plans`) | Active plan pricing, draft enterprise tiers | `PlanCatalogController` | SEC-45-01: Anonymous/non-admins restricted to `PlanStatus.ACTIVE` |
| **Billing Accounts** | Customer REST API (`/api/v1/billing/account`) | Tax IDs, contact emails, invoices, payment history | `BillingAccountController` | `BillingOwnershipGuard.assertCanAccessBillingAccount` |
| **Checkout & Payments** | Customer API (`/api/v1/billing/checkout`) | Plan prices, payment transactions, provider orders | `CustomerCheckoutController`, `PaymentOrchestrationServiceImpl` | `PricingEngineService.resolvePrice`, `subscriptionActivationGuard` |
| **Webhook Ingestion** | Ingress API (`/api/v1/webhooks/payments`) | Event payloads, signature proofs, financial events | `PaymentWebhookController`, `WebhookIngestionServiceImpl` | HMAC-SHA256 signature verification & deduplication |
| **Refunds & Reversals** | Customer API (`/api/v1/billing/refunds`) | Ledger balances, transaction refunds | `RefundCustomerController`, `RefundOrchestrationServiceImpl` | `BillingOwnershipGuard.assertCanManageBillingAccount` |
| **Quota & Entitlements** | Customer API (`/api/v1/billing/quotas`) | Consumption metrics, feature limits, reservations | `CustomerQuotaController`, `QuotaEvaluationServiceImpl` | Pessimistic account locking & entitlement evaluation |
| **Company Seats** | Customer API (`/api/v1/billing/company/{id}/seats`) | Allocated licenses, seat capacity limits | `CompanySeatCustomerController`, `CompanySeatServiceImpl` | `BillingOwnershipGuard.assertCanAccessCompanyBilling` & JVM lock |
| **Credits & Ledger** | Customer API (`/api/v1/billing/customer/credits`) | Account credit balances, immutable financial ledger | `CreditCustomerController`, `CreditBalanceServiceImpl` | `BillingOwnershipGuard.assertCanManageBillingAccount` |
| **Coupons & Promotions** | Customer API (`/api/v1/billing/coupons`) | Discount reservations, redemption keys | `CouponCustomerController`, `CouponServiceImpl` | SEC-45-02: Company & user ownership on coupon release |
| **Secrets & Telemetry** | Super Admin API (`/api/super-admin/billing/secrets`) | Encrypted provider keys, AES-GCM envelopes | `SuperAdminSecretsController`, `SecretValidationService` | `ROLE_SUPER_ADMIN` authorization, zero plaintext disclosure |
| **Audit Trails** | Internal Services & Super Admin UI | SHA-256 hash chains, administrative events | `BillingAuditTrailService`, `AuditIntegrityService` | Append-only immutability, tamper-evident hash chaining |
