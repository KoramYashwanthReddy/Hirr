# Module 22 — Tenant Privacy and Facet Security

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 22 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Authorization-Safe Facet Counts

- **No Post-Filter Count Leakage:** Facet aggregations are never computed over a global index and filtered afterward. In `OpenSearchMultiFieldQueryBuilder`, `rootBoolQuery.filter` enforces `entityType`, `visibility`, lifecycle eligibility (`status = active`, `searchable = true`, `publicProfile = true`, `isActive = true`), and server-side `companyId` (for `DOCUMENT`) **before** OpenSearch computes any `terms` aggregation buckets.
- **Role-Restricted Facets (`CANDIDATE`, `DOCUMENT`):**
  - Requesting `CANDIDATE` or `DOCUMENT` entities (and their associated facets) without an authenticated `RECRUITER`, `COMPANY_ADMIN`, `COMPANY_OWNER`, or `ADMIN` role is rejected at validation time with `AccessDeniedException` (`HTTP 403 ACCESS_DENIED`).
  - Requesting `DOCUMENT` facets requires a trusted server-side `companyId` tenant context.
- **Prohibited Sensitive Attributes:** `ownerId`, `fileChecksum`, `userId`, `candidateId`, `applicationId`, and `tenantId` are excluded from `SearchFacetRegistry` and rejected with `HTTP 400 VALIDATION_ERROR` if requested as facets.

