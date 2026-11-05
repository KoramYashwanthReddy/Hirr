# MODULE 09: ORGANIZATION STATUS AND VISIBILITY

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This standard formalizes the lifecycle state transitions and security visibility resolution matrix for company documents in HUSP. Public search discoverability is strictly gated by trust verification and operational status, preventing unverified, suspended, or archived organizations from appearing in candidate search streams.

---

## 2. Organization Visibility Resolution Matrix

The `CompanySearchDocumentMapper` evaluates two primary state dimensions:
1. `verified` (`Boolean`): Indicates verified corporate legitimacy.
2. `status` (`String`): Current operational state in PostgreSQL (`ACTIVE`, `PENDING`, `SUSPENDED`, `ARCHIVED`, `DELETED`).

| `status` Value | `verified` Flag | Resolved `SearchVisibility` | Search Exposure Policy |
| :--- | :--- | :--- | :--- |
| `ACTIVE` | `true` | `SearchVisibility.PUBLIC` | Fully discoverable by all candidates, public searchers, and anonymous queries. |
| `ACTIVE` | `false` | `SearchVisibility.COMPANY_INTERNAL` | Visible only to organization members and internal administrators. Hidden from public. |
| `PENDING` | `true` / `false` | `SearchVisibility.COMPANY_INTERNAL` | Under review; accessible exclusively to onboarding recruiters and admins. |
| `SUSPENDED` | `true` / `false` | `SearchVisibility.COMPANY_INTERNAL` | Temporarily restricted; removed from public search streams immediately. |
| `ARCHIVED` | `true` / `false` | `SearchVisibility.DELETED` | Soft-deleted / legacy record; filtered out of all operational search queries. |
| `DELETED` | `true` / `false` | `SearchVisibility.DELETED` | Tombstoned record; excluded from all user searches. |

---

## 3. Transition State Machine

```mermaid
stateDiagram-v2
    [*] --> PENDING: Organization Registered
    PENDING --> ACTIVE: Admin Verification Passed
    PENDING --> SUSPENDED: Verification Failed / Flagged
    ACTIVE --> SUSPENDED: Compliance Flag / Billing Pause
    SUSPENDED --> ACTIVE: Reinstated
    ACTIVE --> ARCHIVED: Inactive 12+ Months
    ACTIVE --> DELETED: Account Deletion Request
    SUSPENDED --> DELETED: Account Deletion Request
    ARCHIVED --> [*]
    DELETED --> [*]
```

---

## 4. Downstream Query Enforcement

Every public search query executed through HUSP automatically appends an mandatory filter:
```json
{
  "bool": {
    "filter": [
      { "term": { "visibility": "PUBLIC" } },
      { "term": { "attributes.verified": true } },
      { "term": { "attributes.status": "active" } }
    ]
  }
}
```
Internal organization portals bypass the `PUBLIC` filter by providing an authenticated `companyId` context, allowing members to search their own internal organization state.

