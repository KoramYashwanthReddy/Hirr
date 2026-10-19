# HirrApp Subscription Platform — Existing System Inventory

**Document Version:** 1.0.0  
**Module:** Module 01 — Subscription Platform Architecture & Existing-System Reconciliation  
**Audit & Reconciliation Date:** 2026-10-17  
**Technology Stack:** Java 21, Spring Boot 4.1.1, PostgreSQL, Hibernate / Spring Data JPA, Spring Security, Redis  

---

## 1. Executive Summary

This inventory documents all subscription, billing, pricing, payment, entitlement, invoice, refund, notification, and administrative components discovered in the `careertrack-backend` repository. Each component has been inspected against the active codebase, evaluated for its current functional state, and categorized with explicit reuse and risk recommendations.

Statuses used:
* **COMPLETE**: Fully operational, verified against repository requirements and tests.
* **PARTIAL**: Implemented in part; functional for basic flows but requires hardening or missing sub-features.
* **DEFECTIVE**: Contains verified defects, security vulnerabilities, or logic errors that must be contained.
* **DUPLICATE**: Redundant or conflicting implementation that creates split state.
* **MISSING**: Architectural capability absent from the existing implementation.
* **UNVERIFIED**: Implementation present but unverified due to external environment dependencies.
* **OUT_OF_SCOPE**: Components outside subscription module boundaries.

---

## 2. Backend Entity & Persistence Inventory

| Component Name | File Path | Responsibility | Status | Dependencies | Reuse Recommendation | Identified Risks | Evidence |
|---|---|---|---|---|---|---|---|
| `SubscriptionPlanEntity` | `src/main/java/com/hyrrapp/modules/billing/entity/SubscriptionPlanEntity.java` | Plan definition, pricing, audience, trial days, feature/limit JSON | **PARTIAL** | JPA, `PlanAudience`, `BillingInterval`, `PlanStatus` | **REUSE & EXTEND** | No immutable versioning table; price changes overwrite active catalog; plan deletion can orphan subscribers | `SubscriptionPlanEntity.java:1-88` |
| `SubscriptionEntity` | `src/main/java/com/hyrrapp/modules/billing/entity/SubscriptionEntity.java` | Customer subscription state, cycle dates, cancellation and renewal flags | **PARTIAL** | JPA, `SubscriptionStatus`, `BillingInterval` | **REUSE & HARDEN** | Scalar foreign keys (`companyId`, `userId`, `planId`) without database-level FK constraints; no active uniqueness constraint | `SubscriptionEntity.java:1-102` |
| `PaymentTransactionEntity` | `src/main/java/com/hyrrapp/modules/billing/entity/PaymentTransactionEntity.java` | Payment order and transaction tracking with provider reference IDs | **PARTIAL** | JPA, `TransactionType`, `TransactionStatus` | **REUSE & HARDEN** | Provider order ID and payment ID are indexed but not declared UNIQUE at DB level | `PaymentTransactionEntity.java:1-99` |
| `InvoiceEntity` | `src/main/java/com/hyrrapp/modules/billing/entity/InvoiceEntity.java` | Invoice summary, tax calculations, customer address, line-item JSON | **PARTIAL** | JPA, `InvoiceStatus` | **REUSE & EXTEND** | In-memory atomic integer numbering resets on node restart; line items stored as unstructured JSON | `InvoiceEntity.java:1-106` |
| `RefundEntity` | `src/main/java/com/hyrrapp/modules/billing/entity/RefundEntity.java` | Refund records, amounts, cancellation policy flags, refund status | **PARTIAL** | JPA, `RefundStatus` | **REUSE & HARDEN** | Missing unique idempotency key; concurrent refund race condition possible without row-level lock | `RefundEntity.java:1-109` |
| `AddonProductEntity` | `src/main/java/com/hyrrapp/modules/billing/entity/AddonProductEntity.java` | One-time purchasable credit products and job posting packages | **COMPLETE** | JPA, `PlanAudience` | **REUSE** | Minor: category is plain string rather than typed enum | `AddonProductEntity.java:1-55` |
| `AddonPurchaseEntity` | `src/main/java/com/hyrrapp/modules/billing/entity/AddonPurchaseEntity.java` | Purchased credit balances and remaining units per account | **PARTIAL** | JPA, `PlanAudience` | **REUSE & HARDEN** | Concurrency debit requires optimistic locking (`@Version`) or `SELECT FOR UPDATE` | `AddonPurchaseEntity.java:1-45` |
| `CreditLedgerEntity` | `src/main/java/com/hyrrapp/modules/billing/entity/CreditLedgerEntity.java` | Append-only credit consumption and grant ledger | **COMPLETE** | JPA, `PlanAudience` | **REUSE** | Ensure strictly immutable append-only constraints | `CreditLedgerEntity.java:1-42` |
| `BillingSettingEntity` | `src/main/java/com/hyrrapp/modules/billing/entity/BillingSettingEntity.java` | Key-value settings for payment gateway keys, webhook secrets, tax rates | **COMPLETE** | JPA | **REUSE** | Secrets stored as plaintext in DB; at-rest encryption recommended in Module 27 | `BillingSettingEntity.java:1-35` |
| `BillingAuditLogEntity` | `src/main/java/com/hyrrapp/modules/billing/entity/BillingAuditLogEntity.java` | Administrative audit log entries with action, target, actor, and summary | **PARTIAL** | JPA | **REUSE & REFINE** | Hard-coded `SUPER_ADMIN` actor role historically used in service calls | `BillingAuditLogEntity.java:1-60` |

---

## 3. Repositories Inventory

| Component Name | File Path | Responsibility | Status | Dependencies | Reuse Recommendation | Evidence |
|---|---|---|---|---|---|---|
| `SubscriptionPlanRepository` | `src/main/java/com/hyrrapp/modules/billing/repository/SubscriptionPlanRepository.java` | Plan CRUD, findByCode, findByAudienceAndStatus | **COMPLETE** | Spring Data JPA | **REUSE** | Lines 1-25 |
| `SubscriptionRepository` | `src/main/java/com/hyrrapp/modules/billing/repository/SubscriptionRepository.java` | Subscription queries by companyId, userId, status, renewals | **COMPLETE** | Spring Data JPA | **REUSE** | Lines 1-65 |
| `PaymentTransactionRepository` | `src/main/java/com/hyrrapp/modules/billing/repository/PaymentTransactionRepository.java` | Transaction lookup by providerOrderId, customerId, status | **COMPLETE** | Spring Data JPA | **REUSE** | Lines 1-70 |
| `InvoiceRepository` | `src/main/java/com/hyrrapp/modules/billing/repository/InvoiceRepository.java` | Invoice lookup by number, subscription, customer | **COMPLETE** | Spring Data JPA | **REUSE** | Lines 1-45 |
| `RefundRepository` | `src/main/java/com/hyrrapp/modules/billing/repository/RefundRepository.java` | Refund lookup by transactionId, customerId | **COMPLETE** | Spring Data JPA | **REUSE** | Lines 1-50 |
| `AddonProductRepository` | `src/main/java/com/hyrrapp/modules/billing/repository/AddonProductRepository.java` | Addon product catalog lookup | **COMPLETE** | Spring Data JPA | **REUSE** | Lines 1-20 |
| `AddonPurchaseRepository` | `src/main/java/com/hyrrapp/modules/billing/repository/AddonPurchaseRepository.java` | Active credit purchases by account | **COMPLETE** | Spring Data JPA | **REUSE** | Lines 1-20 |
| `CreditLedgerRepository` | `src/main/java/com/hyrrapp/modules/billing/repository/CreditLedgerRepository.java` | Ledger audit queries | **COMPLETE** | Spring Data JPA | **REUSE** | Lines 1-18 |
| `BillingSettingRepository` | `src/main/java/com/hyrrapp/modules/billing/repository/BillingSettingRepository.java` | Setting lookup by key and category | **COMPLETE** | Spring Data JPA | **REUSE** | Lines 1-18 |
| `BillingAuditLogRepository` | `src/main/java/com/hyrrapp/modules/billing/repository/BillingAuditLogRepository.java` | Audit queries with filtering and pagination | **COMPLETE** | Spring Data JPA | **REUSE** | Lines 1-45 |

---

## 4. Backend Services Inventory

| Component Name | File Path | Responsibility | Status | Dependencies | Reuse Recommendation | Identified Risks |
|---|---|---|---|---|---|---|
| `SuperAdminBillingService` | `.../billing/service/SuperAdminBillingService.java` | Core billing operations: plans, orders, verification, invoices, refunds, settings | **PARTIAL (CONTAINED)** | Repositories, RazorpayHelper, NotificationService | **REUSE & REFINE** | SEC-01 fail-open bug contained in Module 01; synthetic renewal charge to be replaced in Module 10 |
| `EntitlementService` | `.../billing/service/EntitlementService.java` | Quota checks, active jobs limit, credit debit | **COMPLETE** | SubscriptionRepo, PlanRepo, CreditLedgerRepo | **REUSE** | Default tier allowances enabled in Module 01 |
| `SubscriptionArchitectureService` | `.../billing/service/SubscriptionArchitectureService.java` | Live architecture status, domain boundary health, and 60-module roadmap reporting | **COMPLETE** | Billing Repositories | **REUSE (NEW IN M01)** | None |
| `RazorpayHelperService` | `.../billing/service/RazorpayHelperService.java` | HMAC-SHA256 signature calculation and verification | **COMPLETE** | Java crypto Mac | **REUSE** | Refund initiation currently returns mock string `rfp_...` (Module 09 scope) |
| `BillingNotificationService` / `Impl` | `.../billing/service/impl/BillingNotificationServiceImpl.java` | Email notifications for invoices, renewals, failures, refunds | **COMPLETE** | JavaMailSender | **REUSE** | Smtp credentials optional in local dev |
| `BillingAnalyticsService` / `Impl` | `.../billing/service/impl/BillingAnalyticsServiceImpl.java` | Revenue aggregation, MRR calculation, plan performance | **COMPLETE** | Repositories | **REUSE** | Real calculations over transaction records |
| `BillingSecurityAuditService` / `Impl` | `.../billing/service/impl/BillingSecurityAuditServiceImpl.java` | Security audit trail logging, alerts, CSV export | **COMPLETE** | AuditLogRepo | **REUSE** | Operational |
| `SubscriptionRenewalScheduler` | `.../billing/service/SubscriptionRenewalScheduler.java` | Daily scheduled renewal execution | **PARTIAL** | SuperAdminBillingService | **REUSE & REFINE** | Missing distributed lock (Module 10 scope) |
| `BillingNotificationScheduler` | `.../billing/service/BillingNotificationScheduler.java` | Scheduled retry of failed notifications | **COMPLETE** | NotificationService | **REUSE** | Operational |

---

## 5. Controllers & Endpoints Inventory

| Controller Name | File Path | Base Route | Status | Auth Requirement |
|---|---|---|---|---|
| `PlanCatalogController` | `.../billing/controller/PlanCatalogController.java` | `/api/v1/plans` | **COMPLETE** | Public (PermitAll) |
| `PaymentWebhookController` | `.../billing/controller/PaymentWebhookController.java` | `/api/v1/webhooks/payments/razorpay` | **PARTIAL (CONTAINED)** | Public route, fail-closed signature check |
| `SuperAdminBillingController` | `.../superadmin/controller/SuperAdminBillingController.java` | `/api/super-admin/billing` | **COMPLETE** | `hasAnyRole('ADMIN', 'SUPER_ADMIN')` |

---

## 6. Frontend Pages Inventory

| Page Name | File Path | Route | Responsibility | Status |
|---|---|---|---|---|
| Super Admin Billing Console | `src/main/resources/static/app/superadmin/billing/index.html` | `/app/superadmin/billing/` | Full administrative billing control, plans, invoices, gateways, security audit, architecture status | **COMPLETE** |
| Super Admin Billing API Client | `src/main/resources/static/app/superadmin/billing/api.js` | N/A (JS module) | API client communicating with `/api/super-admin/billing/**` | **COMPLETE** |
| Super Admin Billing Script | `src/main/resources/static/app/superadmin/billing/script.js` | N/A (JS module) | Tab switching, live rendering, form wizards, modals | **COMPLETE** |
| Landing Pricing Page | `src/main/resources/static/landing/pricing/index.html` | `/landing/pricing/` | Public pricing tiers, features comparison | **PARTIAL** (Redirects to signup) |
| Company Owner Billing | `src/main/resources/static/app/company-owner/business/subscription-billing/` | `/app/company-owner/business/subscription-billing/` | Company subscription status and limits | **PARTIAL** |
| Company Owner Invoices | `src/main/resources/static/app/company-owner/business/invoices/` | `/app/company-owner/business/invoices/` | Company invoice history view | **PARTIAL** |
