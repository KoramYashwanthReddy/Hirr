# Module 23 — Tenant Isolation and Authorization

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 23 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Multi-Domain Authorization & Tenant Isolation Enforcement

1. **Role-Gated Domains (`candidate`, `document`, `content`):**
   - Anonymous and candidate principals are restricted to public domains (`job`, `company`).
   - Explicit requests for restricted domains without `ROLE_RECRUITER`, `ROLE_EMPLOYER`, or `ROLE_ADMIN` fail immediately with `HTTP 403 ACCESS_DENIED`.
2. **Mandatory Tenant Isolation (`effectiveTenantId`):**
   - Tenant-scoped domains (`document`, `content`) require a resolved `effectiveTenantId` from the authenticated principal.
   - Cross-tenant overrides by non-admin principals are rejected with `HTTP 403 ACCESS_DENIED`.
   - `OpenSearchMultiFieldRetrievalEngine` attaches a mandatory `term(companyId, effectiveTenantId)` filter clause on tenant-scoped domains so cross-tenant documents are never retrieved or blended.
3. **Security Exceptions Never Masked as Partial Results:**
   - `DefaultUnifiedSearchExecutionAdapter` explicitly rethrows `AccessDeniedException` (`HTTP 403`) and `SearchRequestValidationException` (`HTTP 400`) before any partial-result handling.

