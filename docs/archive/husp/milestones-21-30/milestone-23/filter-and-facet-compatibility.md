# Module 23 — Filter and Facet Compatibility

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 23 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Multi-Domain Filter & Facet Compatibility Rules

1. **Shared Cross-Domain Filters & Facets:**
   - `location` (Jobs, Companies, Candidates) and `skills` (Jobs, Candidates) are applied to all participating domains that support them.
   - Facet bucket counts across participating domains are aggregated deterministically (`count DESC`, `value ASC` tie-breaker) in `UnifiedSearchResponse.facets`.
2. **Domain-Scoped Filters & Facets:**
   - Domain-specific filters (e.g., `workMode` on `JOB`, `industry` on `COMPANY`, `documentCategory` on `DOCUMENT`) are validated by `UnifiedSearchRequestValidator` against the requested `entityTypes`.
   - When a filter or facet is unsupported by **all** requested domains, the request fails fast with `HTTP 400 VALIDATION_ERROR`.
   - When a filter or facet is supported by at least one participating domain in a multi-domain search, it is applied to the supporting domain(s) without corrupting or falsely zeroing out other participating domains.

