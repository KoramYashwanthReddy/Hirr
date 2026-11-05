# MODULE 08: TENANT AND COMPANY REFERENCE DESIGN

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 08 — Jobs and Job Requisition Search Index  
**Date**: November 2026  

---

## 1. Company Ownership & Multi-Tenancy

Every job requisition in HirrApp belongs to an authoring company/organization. Multi-tenancy isolation and tenant routing are enforced via the `companyId` attribute:

* **Top-Level `companyId`**: Embedded directly in `SearchDocumentEnvelope.companyId` as a required tenant identifier for `SearchEntityType.JOB`.
* **Index Routing**: When indexing into OpenSearch, `routing = companyId` is used to co-locate an organization's jobs within deterministic index shards.
* **Display Reference**: `attributes.companyName` contains the normalized display string of the employer, eliminating cross-service network joins during search result rendering.

---

## 2. Server-Side Access Control Invariant

> **Index search metadata is not a substitute for server-side authorization.**

For internal recruiter search queries (`visibility = COMPANY_INTERNAL`), query execution handlers in Module 37 enforce strict tenant isolation by injecting the authenticated user's `companyId` from their validated JWT token:
```json
{
  "bool": {
    "filter": [
      { "term": { "companyId": "<authenticated-user-companyId>" } }
    ]
  }
}
```
Client-supplied company IDs or tenant overrides are strictly rejected.

