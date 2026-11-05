# Module 24 — Execution Strategy Selection

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 24 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-02  

---

## 1. Strategy Selection Matrix (`QueryExecutionStrategy`)

| Strategy | Trigger Condition | Key Optimizations Applied |
|---|---|---|
| `SINGLE_DOMAIN_FOCUSED` | `eligibleDomains == 1`, `boundedExpansions == 0`, `plannedFacets == 0` | Direct single-alias retrieval; zero aggregation overhead; zero expansion clauses |
| `SINGLE_DOMAIN_EXPANDED` | `eligibleDomains == 1`, `boundedExpansions > 0` OR `plannedFacets > 0` | Single-alias retrieval with bounded expansion (`<= maxExpansionClauses`) and domain-validated facet aggregations |
| `MULTI_DOMAIN_SELECTIVE` | `eligibleDomains > 1`, `boundedExpansions == 0` | Canonical priority domain execution (`JOB -> COMPANY -> CANDIDATE -> DOCUMENT`); domain-scoped filter and facet pruning |
| `MULTI_DOMAIN_BOUNDED_EXPANSION` | `eligibleDomains > 1`, `boundedExpansions > 0` | Canonical priority domain execution; domain-scoped filter/facet pruning; expansion clauses bounded to `maxExpansionClauses` |

---

## 2. Semantic Preservation Guarantees

- Query terms are never silently dropped.
- User-requested filters are applied to every participating domain that supports the filter field.
- Security and tenant isolation filters (`visibility`, `attributes.status`, `attributes.searchable`, `companyId`) are never skipped or weakened by any execution strategy.

