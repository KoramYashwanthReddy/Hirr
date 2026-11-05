# Module 22 — Structured Filtering Design

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 22 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Filter Combination Semantics

- **Inter-Filter Combination (`AND`):** All validated `SearchFilterCriterion` entries are added to `rootBoolQuery.filter` (`must` / `filter` conjunction). Every filter criterion must be satisfied simultaneously alongside mandatory server-side security and visibility filters.
- **Intra-Filter Inclusion (`IN` -> `OR`):** When a filter uses the `IN` operator with a list of `1..20` scalar values:
  - Keyword/numeric fields emit an OpenSearch `terms` query (`field IN [v1, v2, ...]`).
  - Analyzed text filter fields (`location`, `department`, `company`) emit a nested `bool` query with `should` `match` clauses and `minimum_should_match: "1"`.

---

## 2. Range & Boundary Semantics

- **Inclusive Boundaries (`GTE` / `LTE`):** Numeric range filters (`salaryMin`, `salaryMax`, `experienceYears`) use inclusive bounds (`gte` / `lte`).
- **Cross-Field Salary Validation:** If both `salaryMin` and `salaryMax` are supplied and `salaryMin > salaryMax`, `UnifiedSearchRequestValidator` rejects the request with `HTTP 400 VALIDATION_ERROR` on `filters.salaryMin`.

---

## 3. Immutable Security Filters

User filters are appended **after** mandatory server-side filters (`entityType`, `visibility`, `attributes.status = active`, `attributes.searchable = true`, `attributes.publicProfile = true`, `attributes.isActive = true`, and `companyId = effectiveTenantId`). No user filter can remove or weaken a mandatory security or lifecycle filter.

