# MODULE 09: TENANT AND MEMBERSHIP PRIVACY

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 09 — Company and Organization Search Index  
**Date**: November 2026  

---

## 1. Executive Summary

This architecture guide establishes the multi-tenant partitioning, company ownership semantics, and membership boundary controls for company search documents in HUSP.

---

## 2. Organization as the Root Tenant Identity

In HirrApp, companies function as the top-level tenant boundaries for recruitment operations, job postings, hiring team memberships, and candidate pipelines.

### Document Ownership Formulation:
For documents representing jobs and candidates, `companyId` designates the owning employer. For company search documents themselves:
$$\text{companyId} = \text{sourceId}$$

* In the canonical document envelope:
  * `sourceId`: `3001` (numeric primary key).
  * `companyId`: `3001` (assigned to match `sourceId`).
  * `tenantId`: `"default"` (platform multi-tenant partition key).

---

## 3. Membership & Recruiter Scoping

Company documents contain public branding and hiring statistics (`activeJobsCount`, `industry`, `location`, `website`). However, organizational membership rosters, employee lists, and recruiter user IDs are **strictly segregated**:

1. **Zero Membership Leakage**: Company search documents do **not** embed recruiter IDs, hiring manager emails, or employee arrays.
2. **Affiliation Resolution**: Recruiter-to-company relationships are resolved dynamically via Spring Security JWT claims (`company_id` claim in access token) at query execution time.
3. **Internal Workspace Isolation**: When an employer logs into the HirrApp Recruiter Portal, queries with `visibility = COMPANY_INTERNAL` must match the authenticated token's `company_id`. Cross-tenant discovery of unverified or suspended companies is completely prevented.

---

## 4. Architectural Invariants Enforced

* **Self-Referential Tenant Root**: `companyId == sourceId` guarantees that tenancy filtering consistently isolates company data alongside downstream jobs.
* **Separation of Tenant Identity from User Data**: Staff lists, recruiter credentials, and internal contact information remain in PostgreSQL `users` / `company_members` tables and never enter the search index.

