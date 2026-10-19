# HirrApp Subscription Platform — Domain Boundaries & Architectural Rules

**Document Version:** 1.0.0  
**Module:** Module 01 — Subscription Platform Architecture & Existing-System Reconciliation  

---

## 1. Domain Ownership Specifications

### A. Subscription Catalog Domain
* **Responsibilities:** Plan catalog definitions, audience segmentation (`COMPANY`, `INDIVIDUAL_USER`), interval definitions, published plan pricing, feature & quota specification.
* **Owned Data:** `SubscriptionPlanEntity`, `billing_subscription_plans`.
* **Public Interfaces:** `PlanCatalogService` (`getAllActivePlans`, `getPlanByCode`, `getPlanById`).
* **Dependencies:** None (foundation domain).
* **Prohibited Responsibilities:** Must not process payments, modify customer subscription state, or evaluate live usage.
* **Events Published:** `PlanCreatedEvent`, `PlanStatusUpdatedEvent`.
* **Events Consumed:** None.
* **Authorization Requirements:** Public read (`GET /api/v1/plans`); write operations strictly restricted to `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`.
* **Testing Requirements:** Duplicate plan code rejection, decimal-safe price parsing, active/inactive filtering.

### B. Customer and Billing Account Domain
* **Responsibilities:** Customer billing profile, billing addresses, tax identification (GSTIN), billing contacts, organization hierarchy.
* **Owned Data:** Tenant billing metadata in `CompanyEntity` and `UserEntity`.
* **Public Interfaces:** `BillingAccountService` (`getAccountBillingProfile`, `updateBillingAddress`).
* **Dependencies:** Auth & Identity module (`User`, `Company`).
* **Prohibited Responsibilities:** Must not directly execute card charges or issue refunds.
* **Events Published:** `BillingAddressUpdatedEvent`, `TaxIdUpdatedEvent`.
* **Events Consumed:** `CompanyRegisteredEvent`.
* **Authorization Requirements:** Strict tenant isolation: authenticated principal ID must match account owner ID or carry Super Admin authority.
* **Testing Requirements:** Cross-tenant IDOR attack simulation, GSTIN format validation.

### C. Subscription Lifecycle Domain
* **Responsibilities:** Subscription state machine (`TRIALING`, `ACTIVE`, `IN_GRACE_PERIOD`, `PAST_DUE`, `CANCEL_SCHEDULED`, `CANCELED`, `EXPIRED`), renewal cycle calculation, auto-renew management.
* **Owned Data:** `SubscriptionEntity`, `billing_subscriptions`.
* **Public Interfaces:** `SubscriptionLifecycleService` (`createSubscription`, `transitionStatus`, `scheduleCancellation`, `renewSubscription`).
* **Dependencies:** Subscription Catalog, Billing Account, Financial Records.
* **Prohibited Responsibilities:** Must not calculate external provider gateway fees or render PDF documents.
* **Events Published:** `SubscriptionActivatedEvent`, `SubscriptionRenewedEvent`, `SubscriptionCanceledEvent`, `SubscriptionExpiredEvent`.
* **Events Consumed:** `PaymentSucceededEvent`, `PaymentFailedEvent`.
* **Authorization Requirements:** Tenant owner or platform administrator.
* **Testing Requirements:** State machine transition validation, grace period calculations, auto-renew toggling.

### D. Payment Processing Domain
* **Responsibilities:** Payment order orchestration, provider adapters (Razorpay, Stripe), payment verification, webhook authentication.
* **Owned Data:** `PaymentTransactionEntity`, `billing_payment_transactions`.
* **Public Interfaces:** `PaymentService` (`createPaymentOrder`, `verifyPaymentSignature`, `processWebhook`).
* **Dependencies:** Billing Setting (for gateway credentials), Crypto helpers.
* **Prohibited Responsibilities:** Must not activate subscriptions directly without verifying provider signatures; must not bypass failed verification.
* **Events Published:** `PaymentSucceededEvent`, `PaymentFailedEvent`, `RefundProcessedEvent`.
* **Events Consumed:** None (initiates financial workflows).
* **Authorization Requirements:** Fail-closed HMAC validation for webhooks; authenticated customer for order creation; Super Admin for payment overrides.
* **Testing Requirements:** Fail-closed signature tests (SEC-01, SEC-02), provider order ID uniqueness, currency allowlist.

### E. Financial Records Domain (Invoices & Refunds)
* **Responsibilities:** Invoice snapshotting, itemization, tax breakdown calculation, refund tracking, credit notes.
* **Owned Data:** `InvoiceEntity`, `RefundEntity`, `billing_invoices`, `billing_refunds`.
* **Public Interfaces:** `InvoiceService`, `RefundService` (`generateInvoice`, `getInvoicesForCustomer`, `processRefund`).
* **Dependencies:** Payment Processing, Subscription Lifecycle.
* **Prohibited Responsibilities:** Must not alter historical finalized invoices; must not simulate provider refunds without real confirmation.
* **Events Published:** `InvoiceIssuedEvent`, `RefundCompletedEvent`.
* **Events Consumed:** `PaymentSucceededEvent`.
* **Authorization Requirements:** Customer owner for their invoices; Super Admin for refunds and global invoices.
* **Testing Requirements:** Invoice tax arithmetic accuracy, refund remaining-balance boundary checks, concurrent refund protection.

### F. Entitlements and Usage Domain
* **Responsibilities:** Feature gating, quota enforcement (active job postings, candidate contacts), pre-paid credit ledger balance management.
* **Owned Data:** `AddonProductEntity`, `AddonPurchaseEntity`, `CreditLedgerEntity`.
* **Public Interfaces:** `EntitlementService` (`canPostJob`, `enforceJobPostingQuota`, `consumeCredits`, `grantCredits`).
* **Dependencies:** Subscription Lifecycle, Subscription Catalog.
* **Prohibited Responsibilities:** Must not bill credit cards or alter payment transaction records.
* **Events Published:** `QuotaExceededEvent`, `CreditsConsumedEvent`.
* **Events Consumed:** `SubscriptionActivatedEvent`, `AddonPurchasedEvent`.
* **Authorization Requirements:** Caller within tenant context.
* **Testing Requirements:** Atomic credit debit, tier fallback evaluation, soft and hard quota enforcement.

### G. Security and Audit Domain
* **Responsibilities:** Centralized security audit logging, tenant isolation verification, sensitive setting masking, operational security alerting.
* **Owned Data:** `BillingSettingEntity`, `BillingAuditLogEntity`, `billing_settings`, `billing_audit_logs`.
* **Public Interfaces:** `BillingSecurityAuditService` (`logSecurityEvent`, `getAuditLogs`, `exportAuditLogsCsv`).
* **Dependencies:** Auth module (`SecurityContext`).
* **Prohibited Responsibilities:** Must not expose unmasked secrets in external API responses.
* **Events Published:** `SecurityAlertTriggeredEvent`.
* **Events Consumed:** All domain mutation events.
* **Authorization Requirements:** Strictly `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`.
* **Testing Requirements:** Secret masking verification, audit filter querying, CSV export safety.

---

## 2. Core Architectural Rules

### Rule 1 — Controllers
Controllers must strictly coordinate HTTP requests, parameter extraction, and responses. They must delegate all financial calculations, state transitions, and authorization checks to domain services. Controllers must never implement financial business logic directly.

### Rule 2 — Services
Services own business logic and enforce domain invariants. Services must be cohesive and avoid redundant forwarding layers that add complexity without encapsulation.

### Rule 3 — Repositories
Repositories handle database access and persistence operations. Controllers must never access JPA repositories directly; all data access must pass through authorized service methods.

### Rule 4 — DTOs
External API contracts must use explicit request and response DTOs. Controllers must never expose raw JPA entities, internal persistence metadata, or unmasked credentials in API responses.

### Rule 5 — Transactions
All multi-table mutations (such as subscription activation + transaction update + invoice snapshotting) must execute within an atomic `@Transactional` boundary. Database transactions must never assume that external payment provider HTTP calls can be rolled back atomically.

### Rule 6 — External Providers
All payment provider specific operations (Razorpay, Stripe) must be encapsulated behind provider adapter interfaces. Provider-specific failure codes must be translated into standardized domain exceptions.

### Rule 7 — Events
Domain state changes may publish Spring application events (`PaymentSucceededEvent`, `SubscriptionCanceledEvent`) to decouple auxiliary tasks (emails, notifications, analytics). Distributed event messaging must be introduced only when justifiable.

### Rule 8 — Frontend
Frontend components must consume documented APIs. The browser client is never authoritative for prices, subscription status, tenant ownership, or quota limits.

### Rule 9 — Configuration
Payment provider API secrets, webhook secrets, and private credentials must reside exclusively server-side in secure configuration or encrypted database records. Never expose secrets to browser JavaScript bundles.

### Rule 10 — Dependencies
Domain dependencies must flow downward from orchestration to domain foundations (e.g., Lifecycle -> Catalog). Circular dependencies between domains are strictly prohibited.
