# Module 31: Organization Billing & Tenant Isolation Engine — Architecture Specification

## 1. Executive Summary

Module 31 establishes the enterprise-grade **Organization Billing & Tenant Isolation Engine** within HirrApp. Building upon the foundational billing account ownership framework introduced in Module 6 and integrating with Modules 26–30 (Entitlement, Capability Registry, Usage Metering, Quota Enforcement, and Period Usage Aggregation/Overage), Module 31 guarantees strict multi-tenant boundaries, role-based billing authorization, audited legal entity profile management, and secure ownership transitions.

---

## 2. Domain Concept Reconciliation

Module 31 strictly distinguishes and reconciles the core domain entities:

```mermaid
classDiagram
    class Company {
        +Long id
        +String name
        +String domain
        +String status
    }

    class CompanyMember {
        +Long id
        +CompanyRole role
        +CompanyMemberStatus status
        +User user
        +Company company
    }

    class BillingAccountEntity {
        +Long id
        +String accountNumber
        +BillingAccountType accountType
        +Long companyId
        +Long userId
        +BillingAccountStatus status
    }

    class OrganizationBillingProfileEntity {
        +Long id
        +Company company
        +BillingAccountEntity billingAccount
        +String legalCompanyName
        +String taxId
        +String taxIdType
        +String billingContactEmail
        +String currency
    }

    class BillingOwnershipTransferEntity {
        +Long id
        +String transferToken
        +User currentOwnerUser
        +User targetOwnerUser
        +BillingOwnershipTransferStatus status
        +LocalDateTime expiresAt
    }

    class SubscriptionEntity {
        +Long id
        +Long billingAccountId
        +Long companyId
        +Long planId
        +SubscriptionStatus status
    }

    Company "1" <--> "1" BillingAccountEntity : Designated Account
    Company "1" <--> "1" OrganizationBillingProfileEntity : Legal Profile
    Company "1" <--> "*" CompanyMember : Memberships
    BillingAccountEntity "1" <--> "*" SubscriptionEntity : Subscriptions
    Company "1" <--> "*" BillingOwnershipTransferEntity : Ownership Transfers
```

### Key Entity Distinctions
1. **Organization (`Company`)**: The tenant business entity utilizing HirrApp.
2. **Billing Account (`BillingAccountEntity`)**: The financial container responsible for commercial subscriptions, invoices, payment transactions, and credits (`ACCOUNT_TYPE = COMPANY`).
3. **Billing Profile (`OrganizationBillingProfileEntity`)**: Legal company registration, GSTIN/EIN tax IDs, billing address, currency, and primary billing contact person.
4. **Company Membership (`CompanyMember`)**: Defines the user's role (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`) and active status.
5. **Billing Ownership Transfer (`BillingOwnershipTransferEntity`)**: Cryptographically tokenized, time-bounded (7 days), audited ownership handovers.

---

## 3. Strict Multi-Tenant Isolation & IDOR Defenses

Tenant isolation is enforced strictly at the service and data access layers via `BillingOwnershipGuard`:

1. **Context Resolution**: The caller's identity is resolved authoritatively from the signed JWT principal (`SecurityContextHolder`).
2. **Membership Verification**: The caller must have an active `CompanyMember` record for the requested `companyId`.
3. **No Blind Trust**: Request parameters such as `companyId`, `billingAccountId`, or `subscriptionId` in query strings or payloads are NEVER trusted as proof of ownership.
4. **Denial by Default**: Access to invoices, transactions, subscriptions, and usage summaries of other organizations produces an immediate non-leaking `TenantAccessViolationException` (HTTP 403).

---

## 4. Role Authorization Matrix

| Operation | Company Owner | Company Admin | Recruiter / Interviewer | Super Admin |
| :--- | :---: | :---: | :---: | :---: |
| View Billing Overview | Allowed | Allowed | Denied (403) | Allowed |
| View Invoices & Download | Allowed | Allowed | Denied (403) | Allowed |
| View Payment Transactions | Allowed | Allowed | Denied (403) | Allowed |
| View Usage & Quota Status | Allowed | Allowed | Denied (403) | Allowed |
| Update Billing Profile | Allowed | Allowed | Denied (403) | Allowed |
| Initiate Ownership Transfer | Allowed | Denied (403) | Denied (403) | Allowed |
| Cancel Ownership Transfer | Allowed | Denied (403) | Denied (403) | Allowed |
| Accept Ownership Transfer | Designated Recipient | Denied (403) | Denied (403) | Denied |
| Super Admin Directory & Diag | Denied (403) | Denied (403) | Denied (403) | Allowed |

---

## 5. Integration with Modules 26–30

- **Module 26 (Entitlements)**: Entitlement evaluations resolve the company's designated billing account and active subscription tier.
- **Module 27 (Feature Capability Registry)**: Plan capability flags inherit tenant scope.
- **Module 28 (Usage Metering)**: Authoritative consumption is recorded against `billingAccountId` and tagged with `companyId`.
- **Module 29 (Quota Enforcement)**: The billing overview displays realtime quota consumption, near-limit alerts, and threshold violations.
- **Module 30 (Usage Aggregation & Overage)**: Billing period summaries and overages attach strictly to the organization's billing account.
