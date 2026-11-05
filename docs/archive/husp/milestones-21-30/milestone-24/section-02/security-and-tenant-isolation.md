# Module 24 — Security and Tenant Isolation

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 24 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-02  

---

## 1. Mandatory Security & Tenant Isolation Invariants in Query Planning

1. **Defense-in-Depth Role & Tenant Verification (`DefaultSearchQueryPlanner.verifyMandatorySecurityInvariants`):**
   - Even if `DefaultSearchQueryPlanner.plan(...)` is invoked directly outside `UnifiedSearchController`, it independently verifies that:
     - Restricted domains (`CANDIDATE`, `DOCUMENT`, `RECRUITMENT_CONTENT`) require an authenticated principal with a privileged role (`RECRUITER`, `EMPLOYER`, or `ADMIN`), throwing `AccessDeniedException` otherwise.
     - Tenant-isolated domains (`DOCUMENT`, `RECRUITMENT_CONTENT`) require a non-null server-resolved `effectiveTenantId`, throwing `AccessDeniedException` otherwise.
2. **Mandatory Per-Domain Security Filters Preserved:**
   - Every `DomainExecutionPlan` preserves `effectiveTenantId` and `mandatoryTenantFilterRequired`.
   - `OpenSearchMultiFieldQueryBuilder` enforces `visibility = PUBLIC` / `COMPANY_INTERNAL`, `attributes.status = active`, `attributes.searchable = true`, `attributes.publicProfile = true`, and `companyId = effectiveTenantId` inside `bool.filter` across all query strategies.
3. **No Unrestricted Fallback on Failure:**
   - Planning or complexity rejections throw `SearchRequestValidationException` (`HTTP 400`) or `AccessDeniedException` (`HTTP 403`) and never fall back to unrestricted or `match_all` retrieval.
4. **Sanitized Plan Diagnostics:**
   - `SearchQueryPlanDiagnosticsDto` exposes only safe operational counters and canonical domain codes (`job`, `company`, `candidate`, `document`), never physical index names, raw DSL, JWTs, or PII.

