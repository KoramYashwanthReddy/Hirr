# MODULE 07: TENANT AND VISIBILITY METADATA

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 07 — People and Candidate Search Index  
**Date**: November 2026  

---

## 1. Candidate Multi-Tenancy Governance

In HirrApp, candidates are global professional users rather than sub-entities owned exclusively by a single company tenant. 

* **`tenantId`**: Nullable identifier representing systemic multi-tenant partition key.
* **`companyId`**: Null for standard global candidates. If a candidate is private to an enterprise tenant's internal ATS pool, `companyId` is populated with the owning organization ID.

---

## 2. Visibility Lifecycle Matrix

The `visibility` field in `SearchDocumentEnvelope` dictates whether a candidate document can be surfaced in query results:

| Visibility Classification | State Definition | Retrieval Eligibility |
| :--- | :--- | :--- |
| **`PUBLIC`** | `publicProfile = true` AND `searchable = true` | Discoverable in all global searches and authorized recruiter talent searches. |
| **`COMPANY_INTERNAL`** | Candidate enrolled in private company pool | Discoverable exclusively by recruiters belonging to that specific `companyId`. |
| **`PRIVATE`** | `publicProfile = false` OR `searchable = false` | Excluded from search queries; accessible only by the candidate themselves via direct profile lookup. |
| **`DELETED`** | Candidate account marked for soft-deletion or GDPR erasure | Completely excluded from search results; queued for physical index removal. |

---

## 3. Mandatory Security Rule

> **Index metadata is not a substitute for server-side authorization.**

A document matching an OpenSearch query is never assumed to be viewable by the requesting client. Query execution engines in subsequent modules (Module 37) enforce server-side post-retrieval authorization filters based on verified JWT role claims (`ROLE_RECRUITER`, `ROLE_COMPANY_ADMIN`, `ROLE_SUPER_ADMIN`). Client-supplied tenant IDs or filter overrides are never trusted.

