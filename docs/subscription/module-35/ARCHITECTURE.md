# Module 35: Subscription Overrides, Exceptions & Approval Workflow Engine — Architecture

## 1. System Overview

HirrApp Module 35 provides an enterprise-grade, auditable, centralized subsystem that enables authorized personnel to request, review, approve, reject, schedule, activate, expire, revoke, and audit temporary or permanent exceptions to standard subscription behavior.

The engine governs four core categories:
1. **Lifecycle Exceptions**: Temporary access extensions, approved grace-period extensions, controlled suspension exemptions, approved expiry-date adjustments.
2. **Entitlement Exceptions**: Temporary feature grants, temporary capability overrides, controlled plan-capability exceptions.
3. **Capacity & Quota Exceptions**: Temporary quota increases, approved usage-limit adjustments, seat-limit overrides, contract-authorized capacity adjustments.
4. **Billing Exceptions**: Approved billing schedule adjustments, contract-authorized commercial adjustments, administrative corrections.

---

## 2. Architectural Principles & Hard Invariants

### 2.1 Separation of Duties
- Requesters can NEVER self-approve their own exception requests. Even Super Admins attempting to approve their own request are rejected with an explicit `ExceptionSeparationOfDutiesViolationException`.

### 2.2 Financial Invariance
- A subscription access or grace period override **NEVER** marks an unpaid invoice as paid.
- It **NEVER** creates fake payment records, fictitious gateway transaction IDs, or phantom ledger entries.
- Immutable finalized invoices are preserved without modification.

### 2.3 Deterministic Precedence Hierarchy
When evaluating effective capabilities, limits, and access:
```
Priority 1: Active, Unexpired, Approved Subscription Exception (Highest Precedence)
Priority 2: Active Enterprise Contract Version Terms (Committed Seats, Custom Pricing)
Priority 3: Organization-Level Dedicated Overrides
Priority 4: Base Catalog Subscription Plan Defaults (Lowest Precedence)
```

### 2.4 Tenant Isolation & Confidentiality
- Organization owners/admins can only inspect exceptions explicitly belonging to their company (`companyId`).
- Internal risk notes and Super Admin deliberation comments are stripped (`null`) for all non-platform-admin callers.

---

## 3. High-Level Component Topology

```
+-----------------------------------------------------------------------------------+
|                              Client Interfaces                                    |
|   +------------------------------------+   +----------------------------------+   |
|   |  Super Admin Billing Console       |   | Company Owner Business Portal    |   |
|   |  (/app/superadmin/billing/)        |   | (/app/company-owner/.../exceptions) |
+---+------------------------------------+---+----------------------------------+---+
                                         |
                                  REST APIs (JWT + RBAC)
                                         |
+----------------------------------------v------------------------------------------+
|                        REST Controllers & Security Guard                          |
|   - SuperAdminSubscriptionExceptionController (/api/v1/admin/subscription-exceptions)  |
|   - SubscriptionExceptionCustomerController (/api/v1/organizations/{id}/exceptions)  |
|   - BillingOwnershipGuard (Tenant isolation & platform admin checks)              |
+----------------------------------------+------------------------------------------+
                                         |
+----------------------------------------v------------------------------------------+
|                       Business & Domain Engine Services                           |
|   - SubscriptionExceptionLifecycleService:                                        |
|       * 11-State State Machine validation                                         |
|       * Separation of duties enforcement                                          |
|       * Draft lifecycle, submission, review, approval, rejection, revocation      |
|   - SubscriptionOverrideEvaluationService:                                        |
|       * Multi-tier precedence resolution                                          |
|       * Real-time access evaluation preserving delinquent payment statuses        |
|       * Feature entitlement, seat limit, and quota overrides                     |
|   - SubscriptionExceptionSchedulerService:                                        |
|       * Hourly scheduled activation of future-dated exceptions                    |
|       * Automatic expiration of overdue exceptions                                |
+----------------------------------------+------------------------------------------+
                                         |
+----------------------------------------v------------------------------------------+
|                   Data Persistence Layer (PostgreSQL)                             |
|   - subscription_exceptions (Main aggregate with optimistic locking)             |
|   - subscription_exception_approvals (Approval/rejection decision audit trail)    |
|   - subscription_exception_history (State transition timeline)                    |
|   - subscription_exception_applications (Domain service application logs)        |
+-----------------------------------------------------------------------------------+
```
