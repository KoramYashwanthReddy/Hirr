# HirrApp Module 47: Customer Subscription Management & Lifecycle Architecture

## 1. Executive Summary

Module 47 provides the production-grade, authoritative customer subscription management portal for HirrApp. It bridges the backend subscription domain (Modules 03, 04, 05, 06, 07, 08, 09, 16, 17, 18, 19, 20, 22, 26, 31, 32, 33, 36, 37, 40, 41, 45, and 46) to a unified, multi-tenant UI accessible by candidates and company billing administrators.

Every action, badge, date, and proration calculation is strictly server-authoritative. The client never calculates proration or invents transitional states.

---

## 2. Architectural Blueprint

```
+---------------------------------------------------------------------------------------------------+
|                                  Customer Management Layer                                        |
|  - Candidate Portal: /app/user/subscription/index.html & subscription.js                          |
|  - Company Owner Portal: /app/company-owner/business/subscription-billing/                        |
|  - User Settings Integration: manage-premium.js & Topbar Profile Navigation                       |
+---------------------------------------------------------------------------------------------------+
                                            | (REST / JSON + JWT Bearer)
                                            v
+---------------------------------------------------------------------------------------------------+
|                                  API & Authorization Layer                                        |
|  - BillingOwnershipGuard: assertAccountAccess(), assertCompanyAccess(), resolvePrincipal()         |
|  - SubscriptionLifecycleCustomerController:                                                       |
|      * GET  /api/v1/billing/subscriptions/customer/current?companyId=...                          |
|      * GET  /api/v1/billing/subscriptions/customer/cancel/preview                                  |
|      * POST /api/v1/billing/subscriptions/customer/cancel/confirm                                  |
|      * POST /api/v1/billing/subscriptions/customer/cancel/reverse                                  |
|      * POST /api/v1/billing/subscriptions/customer/resume                                          |
|      * GET  /api/v1/billing/subscriptions/customer/history                                         |
|  - SubscriptionPlanChangeController:                                                              |
|      * GET  /api/v1/billing/subscriptions/{subId}/plan-change/eligible-plans                       |
|      * POST /api/v1/billing/subscriptions/{subId}/plan-change/preview                              |
|      * POST /api/v1/billing/subscriptions/{subId}/plan-change/confirm                              |
|  - DunningCustomerController & InvoiceCustomerController                                          |
+---------------------------------------------------------------------------------------------------+
                                            |
                                            v
+---------------------------------------------------------------------------------------------------+
|                                   Core Service Engine                                             |
|  - SubscriptionLifecycleManager (Enriched Customer Lifecycle Summary, Cancellation Preview,       |
|    Scheduled Reversal, Safe Resumption, Event History)                                            |
|  - SubscriptionPlanChangeService (Proration Calculation, Immediate Upgrades, Scheduled Downgrades) |
|  - PaymentRecoveryService (Dunning Cases, Retries, Idempotent Processing)                         |
|  - EntitlementProvisioningService & InvoiceGenerationService                                      |
+---------------------------------------------------------------------------------------------------+
                                            |
                                            v
+---------------------------------------------------------------------------------------------------+
|                                Persistence & Concurrency Layer                                    |
|  - PostgreSQL Tables: subscriptions, billing_accounts, subscription_plans, invoices,              |
|    plan_change_operations, payment_recovery_cases, subscription_lifecycle_events                  |
|  - Distributed Idempotency (Modules 36, 37) & Redis Cache Invalidation (Module 40)                |
+---------------------------------------------------------------------------------------------------+
```

---

## 3. Subscription Lifecycle State Machine & UI Semantics

| State (`SubscriptionStatus`) | Customer Label | Access Status | Permitted Customer Actions | Notes |
|:---|:---|:---|:---|:---|
| `ACTIVE` | Active | Full Entitlements | Change Plan, Cancel Subscription (Period End), View Invoices | Standard running subscription. Auto-renew enabled. |
| `TRIAL` | Free Trial | Full Entitlements | Upgrade to Paid Plan, Cancel Trial | Authoritative `trialExpirationDate` displayed. |
| `CANCEL_SCHEDULED` | Scheduled to Cancel | Full Entitlements | Reverse Cancellation, Change Plan | Retains access until `currentPeriodEnd`. Reversal restores `ACTIVE` and re-enables `autoRenew`. |
| `PAST_DUE` | Payment Issue | Grace Access / Restricted | Retry Payment, Contact Support | Active Dunning Recovery banner shown with grace period deadline. |
| `SUSPENDED` | Suspended | No Access | Resolve Billing, Support | Suspended due to prolonged non-payment or administrative lock. |
| `CANCELLED` | Cancelled | Expired | Explore Plans, Start New Subscription | Paid period ended following scheduled cancellation. |
| `EXPIRED` | Expired | Expired | Subscribe Now (Checkout) | Lifecycle terminal state. Directs user to Unified Checkout. |

---

## 4. Multi-Tenant Authorization & IDOR Defense

1. **Individual Candidate Subscriptions**:
   - `billingOwnershipGuard.assertAccountAccess(user, billingAccountId)` ensures candidate can only access billing accounts where `account.userId == principal.id`.
2. **Company Organization Subscriptions**:
   - `billingOwnershipGuard.assertCompanyAccess(user, companyId)` validates that the authenticated user belongs to the company and holds `COMPANY_OWNER` or `COMPANY_ADMIN` privileges.
3. **Immutability of Context**:
   - The frontend cannot switch subscriptions by injecting another company's ID in path variables or headers; every operation revalidates membership and billing account ownership at the repository layer.
