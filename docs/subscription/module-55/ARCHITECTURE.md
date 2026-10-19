# HirrApp Module 55 — Financial Reconciliation, Exception Queue & Operational Reporting Engine
## Architecture & System Design Document

---

## 1. Executive Summary

Module 55 implements an enterprise-grade **Financial Reconciliation, Exception Queue & Operational Reporting Engine** for HirrApp's multi-tenant SaaS billing platform. Building directly on the foundational entity structures established in Module 20 (`billing_reconciliation_runs`, `billing_reconciliation_discrepancies`), Module 55 elevates financial data integrity to institutional standards.

The engine introduces:
1. **Multi-Domain Discrepancy Detection**: Deep cross-entity reconciliation spanning payment gateways, subscriptions, immutable invoices, renewal schedules, financial ledgers, seat allocations, webhooks, dunning recovery, and revenue analytics.
2. **Deterministic Exception Queue**: Fingerprinting (`FP-...`) ensuring no duplicate active alerts, severity-based SLA target tracking and dynamic breach alerting, chronological investigation notes threads, and audit-justified temporary suppressions.
3. **Remediation Safety & Dual Control**: Zero-mutation dry-run simulation previews, server-side separation of duties (preventing operators from approving their own remediation), and authoritative domain service invocation.
4. **Super Admin Operational Console**: Executive KPI summary cards, filterable real-time exception queue, execution run manager, investigation drawer with raw evidence JSON, dry-run & approval modals, and aging reports with CSV export.

---

## 2. High-Level Architecture Diagram

```
                                  +---------------------------------------+
                                  |     Super Admin Operations Console    |
                                  |  /app/superadmin/billing/reconciliation/ |
                                  +---------------------------------------+
                                                     |
                                              HTTPS / JSON REST
                                                     v
                                  +---------------------------------------+
                                  |     ReconciliationAdminController     |
                                  |  (/api/super-admin/billing/reconcile) |
                                  +---------------------------------------+
                                                     |
                                      +--------------+--------------+
                                      |                             |
                                      v                             v
                   +----------------------------------+   +-----------------------------------+
                   | ReconciliationOrchestrationService|   |  ReconciliationRepairService     |
                   | - Run Scheduling & Execution     |   |  - Zero-Mutation Dry-Run Previews |
                   | - Exception Fingerprint Dedupe   |   |  - Separation of Duties Guard     |
                   | - SLA Calculation & Breach Alert |   |  - Authoritative Domain Repairs   |
                   | - Triage, Notes & Suppressions   |   +-----------------------------------+
                   +----------------------------------+                     |
                                      |                                     |
                                      v                                     |
                   +----------------------------------+                     |
                   |    DiscrepancyDetectionService   |                     |
                   | - Rule Scanner across 10 Domains |                     |
                   +----------------------------------+                     |
                                      |                                     |
      +-------------------------------+-------------------------------+     |
      |             |              |             |            |       |     |
      v             v              v             v            v       v     v
+-----------+ +------------+ +-----------+ +-----------+ +---------+ +----------+
| Payment   | | Subscription| | Immutable | | Renewal   | | Entitle-| | Recovery |
| Gateway & | | Lifecycle  | | Invoices  | | Schedules | | ments   | | & Dunning|
| Ledger    | | & Accounts | | & Taxes   | | & Outbox  | | & Seats | | Cases    |
+-----------+ +------------+ +-----------+ +-----------+ +---------+ +----------+
```

---

## 3. Core Component Responsibilities

### 3.1. DiscrepancyDetectionServiceImpl
- Iterates over specified `ReconciliationScope` (or `GLOBAL`).
- Executes 10 distinct detection engines:
  1. `detectPaymentDiscrepancies`: Verifies payment verification outcomes, detects gateway amount mismatches, captures stuck `PENDING`/`PROCESSING` states, identifies unverified `SUCCEEDED` charges, and catches duplicate provider payment IDs.
  2. `detectSubscriptionAndLifecycleDiscrepancies`: Flags active subscriptions without verified payments, detects overdue `CANCEL_SCHEDULED` and `IN_GRACE_PERIOD` states, identifies orphaned accounts, and flags unbilled corporate accounts.
  3. `detectRenewalDiscrepancies`: Identifies stuck `PROCESSING` renewals and duplicate open occurrences for the same period.
  4. `detectEntitlementDiscrepancies`: Flags active subscriptions lacking entitlements and detects revoked/expired subscriptions that illegally retain active entitlement access.
  5. `detectRecoveryDiscrepancies`: Detects abandoned payment recovery cases for canceled subscriptions.
  6. `detectWebhookDiscrepancies`: Identifies dead-letter webhook events (> 5 failures) requiring administrative attention.
  7. `detectInvoiceDiscrepancies`: Validates immutable snapshot balance equation (`total == subtotal - discount + tax - credits`), flags paid invoices without payment references, and detects credit ledger drift.
  8. `detectSeatAndUsageDiscrepancies`: Verifies company seat allocations against subscribed plan entitlements.
  9. `detectBackgroundJobDiscrepancies`: Detects failed or abandoned billing background jobs.
  10. `detectAnalyticsDiscrepancies`: Verifies revenue snapshot consistency against active recurring commitments.

### 3.2. ReconciliationOrchestrationServiceImpl
- Coordinates execution runs with UUID tracking (`REC-RUN-...`).
- Computes SHA-256 deterministic fingerprints (`FP-...`) based on Category, EntityType, EntityId, and Rule.
- Deduplicates occurrences: if an active discrepancy already exists for a fingerprint, updates `occurrenceCount = occurrenceCount + 1`, refreshes `lastSeenAt`, and checks for SLA breaches without creating redundant rows.
- Implements SLA targets upon first detection:
  - `CRITICAL`: 4 hours
  - `HIGH`: 12 hours
  - `MEDIUM`: 48 hours
  - `LOW`: 120 hours
- Provides investigation notes thread management serialized as JSON.
- Manages temporary audit suppressions with explicit durations, reason requirements, and expiration checks.

### 3.3. ReconciliationRepairServiceImpl
- **Dry-Run Remediation Preview**: Generates detailed before-and-after state transitions, expected side effects, and risk ratings without issuing any database updates or external API calls.
- **Separation of Duties Enforcement**: Checks `assignedTo` on the discrepancy against the executing actor. If `discrepancy.getAssignedTo().equalsIgnoreCase(actor)`, throws `SecurityException`.
- **Authoritative Domain Repairs**: Realigns corrupt domain aggregates by calling authoritative lifecycle managers, recomputing invoice snapshot totals, updating payment ledger states, and cancelling invalid renewal or recovery cases.
- **Audit Logging**: Persists all manual and automated remediation attempts via `BillingSecurityAuditService`.

---

## 4. Security & Governance

1. **Role-Based Access Control**: All reconciliation endpoints require `ROLE_SUPER_ADMIN`.
2. **Dual Administrative Approval**: Critical severity exceptions and Financial Ledger discrepancies cannot be repaired without explicit dual administrative signoff (`remediationApprovedBy` must be distinct from `assignedTo`).
3. **Immutable Discrepancy Fingerprinting**: Prevents alert flooding and preserves the complete audit history of recurring systemic issues.
4. **Audit Trail Persistence**: All triage changes, notes, suppression events, dry-run requests, approvals, and repairs are permanently logged with timestamps, IP/user context, and before/after payloads.
