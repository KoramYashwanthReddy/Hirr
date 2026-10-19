# HirrApp Subscription Platform — Module 06: Multi-Tenant Billing Account & Ownership Architecture

## 1. Executive Summary

Module 06 establishes an enterprise-grade, secure, and unified **Multi-Tenant Billing Account & Customer Ownership Engine** for the HirrApp platform. Building upon the subscription domain model (Module 02), lifecycle state machine (Module 03), versioned plan catalog (Module 04), and point-in-time pricing engine (Module 05), Module 06 defines the definitive ownership boundary governing:
- Who is financially responsible for subscriptions and charges.
- Which individual or corporate organization owns a billing account.
- Which authenticated users hold authorized billing management permissions.
- How subscriptions, invoices, payment transactions, and refunds resolve strictly to verified tenant owners without data leakage or IDOR vulnerabilities.

---

## 2. Domain Entities & Tenancy Architecture

```mermaid
erDiagram
    USERS ||--o| BILLING_ACCOUNTS : "owns (INDIVIDUAL)"
    COMPANIES ||--o| BILLING_ACCOUNTS : "owns (COMPANY)"
    COMPANIES ||--o{ COMPANY_MEMBERS : "has"
    USERS ||--o{ COMPANY_MEMBERS : "belongs to"
    
    BILLING_ACCOUNTS ||--o{ BILLING_SUBSCRIPTIONS : "funds & owns"
    BILLING_ACCOUNTS ||--o{ BILLING_INVOICES : "billed to"
    BILLING_SUBSCRIPTIONS ||--o{ BILLING_INVOICES : "generates"
```

### 2.1 Ownership Scopes
1. **Individual Billing (`BillingAccountType.INDIVIDUAL`)**:
   - Directly linked to a single individual user (`user_id`).
   - Represents personal subscriptions (e.g. candidates, job seekers, individual career coaching).
   - Only the authenticated owner or platform administrators may view or update billing details.
2. **Company Billing (`BillingAccountType.COMPANY`)**:
   - Directly linked to an enterprise company organization (`company_id`).
   - Represents employer/corporate subscriptions, corporate recruiter seats, and job postings.
   - Company users with role `COMPANY_OWNER` or `COMPANY_ADMIN` are authorized billing managers.
   - Company members with non-billing roles (`RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`) are strictly barred from financial details.

---

## 3. Core Domain Entities & Invariants

### 3.1 `BillingAccountEntity`
- `accountNumber`: Deterministic formatted string (e.g., `BA-IND-101-ABCD1234` or `BA-CMP-501-WXYZ5678`).
- `accountType`: `INDIVIDUAL` or `COMPANY`.
- `userId` / `companyId`: Mutually exclusive based on `accountType`.
- `billingName`, `billingEmail`: Formal contact information for tax invoicing and payment receipts.
- `currency`: Default currency (`INR`), supporting multi-currency resolution.
- `version`: `@Version` optimistic locking protection against concurrent administrative edits.

### 3.2 Invariants Enforced
| Invariant | Enforcement Mechanism |
| :--- | :--- |
| **No Incompatible Owners** | Individual account requires `userId != null && companyId == null`; Company account requires `companyId != null && userId == null`. |
| **Unique Active Account** | Unique constraints `(user_id, account_type)` and `(company_id, account_type)`. |
| **Zero Fake Ownership** | Ambiguous legacy records with neither `companyId` nor `userId` are never assigned synthetic owners; they are flagged for administrative reconciliation. |
| **Strict Server-Side Isolation** | Every controller and service call verifies the caller's tenancy boundary on the server before database retrieval or mutation. |
