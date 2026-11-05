# Module 22 — Response Metadata and Error Handling

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 22 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Extended Response Contract (`UnifiedSearchResponse` & `CategoryResultDto`)

`UnifiedSearchResponse` includes:
- `correlationId`: Request trace ID.
- `query`: Canonical normalized display query.
- `requestedEntityTypes`: Approved entity type codes evaluated.
- `executionStatus`: `SUCCESS` on valid retrieval.
- `totalCount`: Sum of matching documents across requested categories.
- `countExact`: `true` if all category counts are exact (`TotalHitsRelation.Eq`), `false` if capped at `10,000` (`TotalHitsRelation.Gte`).
- `hasMore`: `true` if `((page + 1) * size) < total` in any evaluated category.
- `page`, `size`: Applied 0-based page and page size.
- `sort`, `sortDirection`: Canonical sort key (e.g. `salary_desc`) and primary direction (`ASC` / `DESC`).
- `appliedFilters`: Validated filter map.
- `facets`: Optional `Map<String, FacetGroupDto>` (omitted when no facets were requested).
- `categories`: Per-domain `CategoryResultDto` containing `items`, `total`, `page`, `size`, `totalPages`, `hasMore`, `countExact`, and per-domain `facets`.

---

## 2. Error Classification (`UnifiedSearchExceptionHandler`)

| Failure Condition | Exception | HTTP Status | Error Code |
| :--- | :--- | :--- | :--- |
| Negative `page`, invalid `size` (`< 1` or `> 50`), deep pagination (`(page + 1) * size > 10,000`) | `SearchRequestValidationException` | `400 Bad Request` | `VALIDATION_ERROR` |
| Unknown/multi-field `sort` or sort incompatible with requested `entityTypes` | `SearchRequestValidationException` | `400 Bad Request` | `VALIDATION_ERROR` |
| Unknown filter field, unsupported operator, malformed value, or reversed range (`salaryMin > salaryMax`) | `SearchRequestValidationException` | `400 Bad Request` | `VALIDATION_ERROR` |
| Unknown/sensitive facet key or `> 10` requested facets | `SearchRequestValidationException` | `400 Bad Request` | `VALIDATION_ERROR` |
| Unauthorized role for `CANDIDATE`/`DOCUMENT` or client `tenantId` override attempt | `AccessDeniedException` | `403 Forbidden` | `ACCESS_DENIED` |
| OpenSearch timeout, unavailable index alias, or failed facet aggregation | `SearchExecutionUnavailableException` | `503 Service Unavailable` | `SEARCH_EXECUTION_UNAVAILABLE` |

