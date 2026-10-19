# Module 41: Subscription API Authorization & Ownership Enforcement Engine

## 1. Executive Summary

HirrApp Module 41 establishes the production-grade, centralized **Subscription API Authorization & Ownership Enforcement Engine**. It provides a 7-layer defense-in-depth security model across all subscription, billing, payment, invoice, refund, credit wallet, usage metering, quota, and company seat endpoints.

The core security principle enforced is:
> **Authentication proves WHO is making the request. Authorization and ownership enforcement determine WHAT that authenticated identity is permitted to do. Never confuse the two.**

A caller presenting a valid JWT bearer token is **never** presumed to have access to resources referenced by client-supplied identifiers (`subscriptionId`, `billingAccountId`, `companyId`, `invoiceId`, `transactionId`). Every protected operation resolves the caller's authoritative identity server-side and validates explicit ownership boundaries, active tenant membership, role privileges, and delegated permissions.

---

## 2. 7-Layer Defense-in-Depth Architecture

```
                   HTTP Request + JWT Bearer Token
                                 │
                                 ▼
┌─────────────────────────────────────────────────────────────────┐
│ Layer 1: Authentication & Principal Resolution                   │
│ • Validates non-null, non-anonymous security context            │
│ • Resolves authoritative User entity from database/JWT          │
│ • Rejects unauthenticated/anonymous calls (Fail-Closed)         │
└────────────────────────────────┬────────────────────────────────┘
                                 │
                                 ▼
┌─────────────────────────────────────────────────────────────────┐
│ Layer 2: Role & Permission Enforcement                           │
│ • Checks platform roles (USER, ADMIN, SUPER_ADMIN)              │
│ • Validates delegated company BillingPermission catalog         │
│ • Restricts high-risk actions to Company Owner / Admin          │
└────────────────────────────────┬────────────────────────────────┘
                                 │
                                 ▼
┌─────────────────────────────────────────────────────────────────┐
│ Layer 3: Object-Level Resource Ownership (IDOR / BOLA Defense)  │
│ • Verifies individual user ownership (userId == actor.id)       │
│ • Verifies company ownership (companyId == member.companyId)    │
│ • Rejects forged IDs without disclosing existence               │
└────────────────────────────────┬────────────────────────────────┘
                                 │
                                 ▼
┌─────────────────────────────────────────────────────────────────┐
│ Layer 4: Tenant & Organization Active Membership                │
│ • Checks CompanyMember status == ACTIVE in PostgreSQL           │
│ • Rejects SUSPENDED, INACTIVE, REMOVED, or DELETED members      │
│ • Prevents cross-tenant parameter switching                     │
└────────────────────────────────┬────────────────────────────────┘
                                 │
                                 ▼
┌─────────────────────────────────────────────────────────────────┐
│ Layer 5: Billing Account Scope Validation                       │
│ • Distinguishes INDIVIDUAL vs COMPANY account types             │
│ • Ensures nested resources (invoices, credits, usage) match     │
│   the verified parent account                                   │
└────────────────────────────────┬────────────────────────────────┘
                                 │
                                 ▼
┌─────────────────────────────────────────────────────────────────┐
│ Layer 6: Business-State & Lifecycle Restrictions                │
│ • Restricts mutating operations on cancelled/expired accounts   │
│ • Enforces optimistic concurrency locks on state transitions    │
└────────────────────────────────┬────────────────────────────────┘
                                 │
                                 ▼
┌─────────────────────────────────────────────────────────────────┐
│ Layer 7: Entitlement & Quota Restrictions                       │
│ • Verifies capability feature flags and numeric limits          │
│ • Enforces reservation ownership before release/commit          │
└────────────────────────────────┬────────────────────────────────┘
                                 │
                                 ▼
┌─────────────────────────────────────────────────────────────────┐
│ Immutable Security Authorization Audit Log                       │
│ • Writes every IDOR attempt, cross-tenant denial, and           │
│   privileged action to billing_security_authorization_audits    │
└─────────────────────────────────────────────────────────────────┘
```

---

## 3. Core Components

1. **`BillingOwnershipGuard` (`com.hyrrapp.modules.billing.security.BillingOwnershipGuard`)**:
   - Centralized boundary enforcement component.
   - Enforces object-level ownership on `SubscriptionEntity`, `BillingAccountEntity`, `InvoiceEntity`, `PaymentTransactionEntity`.
   - Validates active company membership via `CompanyMemberRepository` and delegated permissions via `BillingPermissionAssignmentRepository`.
   - Automatically writes security audit entries on all denials and privileged administrative actions.

2. **`SubscriptionAuthorizationService` & `SubscriptionAuthorizationServiceImpl` (`com.hyrrapp.modules.billing.security`)**:
   - High-level enterprise authorization service interface.
   - Wraps guards with explicit semantic action names (`READ_SUBSCRIPTION`, `CANCEL_SUBSCRIPTION`, `VIEW_INVOICE`, `RELEASE_QUOTA_RESERVATION`).
   - Guarantees fail-closed error handling and audit correlation.

3. **`BillingSecurityAuthorizationAuditEntity` & Repository (`com.hyrrapp.modules.billing.security`)**:
   - JPA entity mapped to table `billing_security_authorization_audits`.
   - Captures `auditId`, `actorUserId`, `actorEmail`, `action`, `resourceType`, `resourceId`, `tenantId`, `outcome`, `severity`, `denialReason`, `ipAddress`, and `createdAt`.

4. **`SuperAdminAuthorizationAuditController` (`com.hyrrapp.modules.billing.controller`)**:
   - Protected endpoint at `/api/v1/billing/admin/security/authorization`.
   - Requires `ROLE_ADMIN` or `SUPER_ADMIN`.
   - Exposes `/audits` (filtered pagination), `/recent` (top 50 incidents), and `/metrics` (breakdowns of IDOR, tenant, and role violations).

---

## 4. Architectural Invariants

- **Zero Trust in Client Identifiers**: Client-supplied `userId`, `organizationId`, or `billingAccountId` are treated as untrusted hints, never proof of authorization.
- **Fail-Closed by Default**: Any missing, expired, or unresolvable authentication or membership context raises a `TenantAccessViolationException`.
- **Privileged Accountability**: When Super Admins or Platform Admins perform cross-tenant inspections or modifications, an `ALLOWED_PRIVILEGED_ADMIN` audit record is permanently written.
- **Cache Hits Do Not Bypass Authorization**: Object-level permissions are evaluated on authoritative PostgreSQL entities and validated session identity.
