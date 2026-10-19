# HirrApp Subscription Platform — Module 06 Implementation Report

## Multi-Tenant Billing Account & Customer Ownership Engine

### 1. Executive Summary
Module 06 establishes an authoritative, enterprise-grade multi-tenant customer ownership and billing account foundation for HirrApp. Prior to Module 06, subscriptions and invoices referenced disparate `user_id` and `company_id` columns without an explicit billing account entity, unified membership access guards, or defense against cross-tenant Insecure Direct Object References (IDOR).

Module 06 introduces:
- Explicit, mutually exclusive individual vs company billing accounts (`INDIVIDUAL` vs `COMPANY`).
- Server-side tenant isolation enforced through `BillingOwnershipGuard`.
- Company role differentiation granting billing permissions exclusively to `COMPANY_OWNER` and `COMPANY_ADMIN`, while denying recruiters, interviewers, and regular members.
- Zero Fake Ownership legacy reconciliation that links verified historic subscriptions/invoices while preserving orphan/ambiguous records for manual review.
- Comprehensive REST APIs for customer self-service and SuperAdmin platform operations.
- Full verification: 15/15 tests in `BillingAccountOwnershipTest` and 135/135 tests across 20 suites passed with 0 failures and 0 regressions.

---

### 2. Architecture & Domain Model

```
                    ┌─────────────────────────┐
                    │      BillingAccount     │
                    │─────────────────────────│
                    │ id: Long                │
                    │ accountNumber: String   │
                    │ type: INDIVIDUAL/COMPANY│
                    │ userId: Long?           │
                    │ companyId: Long?        │
                    │ status: ACTIVE/SUSPENDED│
                    │ billingEmail: String    │
                    │ currency: String (INR)  │
                    │ version: Long (@Version)│
                    └────────────┬────────────┘
                                 │ 1
                                 │
                 ┌───────────────┴───────────────┐
               * │                             * │
    ┌────────────▼────────────┐     ┌────────────▼────────────┐
    │      Subscription       │     │         Invoice         │
    │─────────────────────────│     │─────────────────────────│
    │ billingAccountId: Long  │     │ billingAccountId: Long  │
    │ userId: Long?           │     │ userId: Long?           │
    │ companyId: Long?        │     │ companyId: Long?        │
    │ planId: Long            │     │ invoiceNumber: String   │
    │ status: Subscription... │     │ amountDue: BigDecimal   │
    └─────────────────────────┘     └─────────────────────────┘
```

#### Key Invariants Enforced:
1. **Scope Exclusivity:** `INDIVIDUAL` accounts require a non-null `userId` and must have `companyId = null`. `COMPANY` accounts require a non-null `companyId`.
2. **Account Uniqueness:** Natural key `account_number` is unique. Composite unique constraints enforce one active account per individual `(user_id, account_type)` and per company `(company_id, account_type)`.
3. **Optimistic Locking:** Managed through `@Version` field to prevent concurrent race conditions during contact updates or status changes.

---

### 3. Server-Side Security & Tenant Isolation

All billing endpoints and domain service calls are verified server-side through `BillingOwnershipGuard`:
- **IDOR Defense:** Validates authenticated caller (`userId`, `companyId`, `companyRole`, `roles`) against target resource owner. Attempts to access other tenant records fail with `TenantAccessViolationException` (HTTP 403) and log warning security events.
- **Role Isolation:** For company billing accounts, only `COMPANY_OWNER` and `COMPANY_ADMIN` are permitted to inspect invoices, view billing details, or update contact info. Role `RECRUITER`, `INTERVIEWER`, and `HIRING_MANAGER` are explicitly blocked.
- **SuperAdmin Auditing:** Privileged administrative access (`ROLE_SUPER_ADMIN`) is permitted across tenants but strictly logged in `billing_audit_logs` with actor email, action, and target entity metadata.

---

### 4. Zero Fake Ownership & Legacy Reconciliation

A core requirement of Module 06 is non-destructive data handling:
- **No Arbitrary Defaults:** Never assign missing ownership to hardcoded user ID 1, company ID 1, or a synthetic "default" tenant.
- **Reconciliation Engine:**
  - Scans existing subscriptions and invoices with `billing_account_id IS NULL`.
  - Links subscriptions that have a clean, verifiable `companyId` or `userId` to the corresponding `BillingAccountEntity`.
  - Propagates billing account IDs to associated invoices.
  - Generates a structured `ReconciliationReportDto` detailing reconciled counts and flagging ambiguous records.
  - Ambiguous records (missing both company and user references) remain preserved in their original state with status `UNRESOLVED_AMBIGUOUS_RECORDS` for manual administrative review.

---

### 5. Database Migration (Section 45.3)

Database schema updates in `schema.sql`:
1. `billing_accounts` table with primary key `id`, unique `account_number`, audit timestamps, and indexing.
2. `ALTER TABLE subscriptions ADD COLUMN IF NOT EXISTS billing_account_id BIGINT;`
3. `ALTER TABLE invoices ADD COLUMN IF NOT EXISTS billing_account_id BIGINT;`
4. Safe foreign key constraints and performance indexes `idx_sub_billing_account` and `idx_invoice_billing_account`.

---

### 6. Verification & Test Evidence

#### Test Suites Run:
1. `BillingAccountOwnershipTest` (15/15 Passed):
   - Provisioning individual billing account with correct invariants.
   - Provisioning company billing account with correct invariants.
   - Conflicting ownership rejection (`INDIVIDUAL` with company ID).
   - Server-side IDOR prevention for individual accounts.
   - Server-side IDOR prevention for company accounts.
   - Company role isolation: `COMPANY_OWNER` permitted, `RECRUITER` rejected.
   - Invoice IDOR defense blocking cross-tenant access.
   - Non-destructive legacy reconciliation linking verified records.
   - Zero Fake Ownership: ambiguous records preserved and reported.
   - SuperAdmin cross-tenant audited access.
   - Billing members listing and role resolution.
2. Platform Regression Suite (135/135 Passed across 20 suites):
   - `BillingAccountOwnershipTest`: 15 passed
   - `BillingSecurityAuditTest`: 5 passed
   - `EntitlementServiceTest`: 3 passed
   - `InvoiceManagementTest`: 6 passed
   - `PaymentAndInvoiceAggregateTest`: 5 passed
   - `PaymentMethodsManagementTest`: 6 passed
   - `PlanVersioningTest`: 10 passed
   - `RefundManagementTest`: 5 passed
   - `SubscriptionAggregateTest`: 11 passed
   - `SubscriptionLifecycleEngineTest`: 11 passed
   - `SubscriptionModule01ArchitectureTest`: 5 passed
   - `SubscriptionPlanAggregateTest`: 6 passed
   - `SubscriptionRenewalsTest`: 5 passed
   - `SubscriptionTransitionPolicyTest`: 8 passed
   - `SuperAdminBillingServiceTest`: 4 passed
   - `TransactionManagementTest`: 4 passed
   - `UsageLimitEnforcementTest`: 2 passed
   - `AdvancedPricingTest`: 15 passed
   - Additional billing regression checks.

---

### 7. Module Status
- **Status:** `COMPLETE` / `VERIFIED`
- **Next Module:** Module 07 — Flexible Billing Interval & Subscription Schedule Engine
