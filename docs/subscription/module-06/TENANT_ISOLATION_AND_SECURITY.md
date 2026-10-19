# HirrApp Subscription Platform — Module 06: Tenant Isolation & Security Policy

## 1. Overview & Threat Model

Financial multitenancy carries existential business and regulatory risk. The HirrApp **Tenant Isolation & Security Policy** protects customer financial data against:
- **Insecure Direct Object Reference (IDOR)**: Preventing User A from accessing User B's billing account, subscriptions, transactions, or invoices by manipulating URL IDs or query parameters.
- **Privilege Escalation within Organizations**: Preventing recruiters or interviewers from viewing or changing corporate billing contacts, payment instruments, or invoice histories.
- **Synthetic/Fake Ownership**: Preventing automated migration systems from assigning orphan financial records to arbitrary tenants.

---

## 2. Server-Side Enforcement Architecture

All authorization checks are centralized in [`BillingOwnershipGuard`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/billing/security/BillingOwnershipGuard.java):

```mermaid
flowchart TD
    Req([Incoming Request with ID]) --> Auth[Resolve Authenticated Principal via Spring Security]
    Auth --> AdminCheck{Is Platform Admin?}
    AdminCheck -- Yes --> LogAudit[Log Cross-Tenant Administrative Audit Event] --> Allow([Permit Operation])
    AdminCheck -- No --> ScopeCheck{Account Scope}
    
    ScopeCheck -- Individual --> UserMatch{actor.id == account.userId?}
    UserMatch -- Yes --> Allow
    UserMatch -- No --> Deny[Throw TenantAccessViolationException 403]
    
    ScopeCheck -- Company --> MemberCheck{Is Active Company Member?}
    MemberCheck -- No --> Deny
    MemberCheck -- Yes --> RoleCheck{Role == OWNER or ADMIN?}
    RoleCheck -- Yes --> Allow
    RoleCheck -- No --> Deny
```

---

## 3. IDOR Prevention Matrix

| Operation | Checked Resource | Authorization Rule | Failure Consequence |
| :--- | :--- | :--- | :--- |
| `GET /api/v1/billing/account/{id}` | `BillingAccountEntity` | Actor must own account or be company owner/admin | `TenantAccessViolationException` (HTTP 403) |
| `PUT /api/v1/billing/account/{id}` | `BillingAccountEntity` | Actor must own account or be company owner/admin | `TenantAccessViolationException` (HTTP 403) |
| `GET .../invoices/{invoiceId}` | `InvoiceEntity` | Invoice must belong to caller's account & tenant | `TenantAccessViolationException` (HTTP 403) |
| `GET .../subscriptions` | `SubscriptionEntity` | All returned subscriptions scoped to tenant | Filtered query or Access Denied |
| `GET /company/{companyId}` | `Company` | Must have `COMPANY_OWNER` or `COMPANY_ADMIN` | `TenantAccessViolationException` (HTTP 403) |
