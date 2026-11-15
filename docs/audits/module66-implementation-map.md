# Module 66 — Billing Support Service & Subscription Case Management

## 1. Module Overview
- **Module ID**: 66 of 120
- **Phase**: 13 (Technical Support & Problem Management) / Billing Support Track
- **Package**: `com.hyrrapp.modules.support.billing`
- **Scope**: Production-grade full-stack Billing Support Service and Subscription Case Management enabling support specialists and finance leads to investigate, diagnose, manage, escalate, and resolve billing/subscription incidents.

## 2. Core Functional Pillars
1. **Billing Support Case Classification**:
   - Master case entity `support_billing_cases` with 16 standardized categories.
   - Authoritative linkage to User, Company, Subscription, Invoice, and Payment Transaction records.
2. **Billing Support Workspace**:
   - Real-time operational dashboard with 8 KPI counters, advanced filters, multi-column sorting, and server-side pagination.
3. **Subscription Investigation & Diagnostics**:
   - Read-oriented context lookup against authoritative `billing_subscriptions`, `billing_subscription_plans`, and `billing_subscription_entitlements`.
   - Detection of common subscription discrepancies (e.g. inactive post-payment, missing entitlements, renewal failures).
4. **Payment Transaction Investigation**:
   - Integration with `billing_payment_transactions` with strict masking of credit cards, CVVs, and payment credentials.
5. **Invoice & Billing History Investigation**:
   - Access to `billing_invoices` with tenant isolation and discrepancy analysis.
6. **Controlled Refund Inquiries**:
   - Request tracking linked to payment transactions with eligibility checks, escalation to finance, and prevention of simulated fake refunds.
7. **Lifecycle State Machine**:
   - Validated backend transitions across 11 states: `OPEN` -> `ASSIGNED` -> `INVESTIGATING` -> `AWAITING_CUSTOMER` / `AWAITING_PROVIDER` / `AWAITING_FINANCIAL_ACTION` -> `ESCALATED` -> `RESOLUTION_PROPOSED` -> `RESOLVED` / `REOPENED` / `CLOSED`.
8. **Internal Notes vs Customer Communications**:
   - Distinct persistence for confidential staff investigation notes vs customer-facing messages.
9. **Structured Escalations**:
   - Tracked escalations to Finance Operations, Payment Gateway Ops, Legal/Compliance, and Billing Engineering.
10. **Security & Auditor Zero-Mutation Guard**:
    - Role-based permissions (`BILLING_SUPPORT_SPECIALIST`, `SUPPORT_AGENT`, `SUPPORT_LEAD`, `SUPPORT_ADMIN`, `ADMIN`).
    - Read-only enforcement for `SUPPORT_AUDITOR` and `SUPPORT_QUALITY_AUDITOR`.
    - Automated sanitization of secrets, tokens, and payment card numbers via `BillingSecretSanitizer`.

## 3. Database Persistence (Migration `V277_1`)
- `support_billing_cases`
- `support_billing_investigations`
- `support_billing_refund_inquiries`
- `support_billing_escalations`
- `support_billing_internal_notes`
- `support_billing_communications`
- `support_billing_case_events`

