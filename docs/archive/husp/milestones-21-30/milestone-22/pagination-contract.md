# Module 22 — Pagination Contract

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 22 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Zero-Based Offset Pagination Model

HUSP `POST /api/v1/search` uses a zero-based offset pagination contract (`page` and `size` in `UnifiedSearchRequest`):
- **`page`**: 0-indexed page number (`default = 0`, `min = 0`, `max = 500`).
- **`size`**: Page size per requested entity category (`default = 20`, `min = 1`, `max = 50`).
- **`from` (OpenSearch offset)**: Calculated as `page * size` using 64-bit `long` arithmetic to prevent 32-bit integer overflow.

---

## 2. Deep-Pagination Window Protection

OpenSearch indexes enforce a default `index.max_result_window` of `10,000`.
In `UnifiedSearchRequestValidator.validatePaginationWindow(...)` and `OpenSearchMultiFieldQueryBuilder.buildSearchRequest(...)`:
- The effective window end is calculated as `((long) page + 1L) * (long) size`.
- If `((page + 1L) * size) > 10,000`, the request is **explicitly rejected** with `SearchRequestValidationException` (`HTTP 400 VALIDATION_ERROR` on field `page`) rather than silently clamping the offset or failing inside OpenSearch.

---

## 3. Response Pagination Metadata

Both `UnifiedSearchResponse` and each per-domain `CategoryResultDto` return accurate pagination metadata:
- `page`: 0-based page number applied.
- `size`: Effective page size applied.
- `total` / `totalCount`: Total matching documents (`track_total_hits = 10,000` in OpenSearch).
- `totalPages`: `ceil((double) total / size)` in `CategoryResultDto`.
- `hasMore`: `((long) (page + 1) * size) < total`.
- `countExact`: `true` when `TotalHitsRelation == Eq` (or local projection execution), `false` if OpenSearch reports `TotalHitsRelation.Gte` (`>= 10,000`).

