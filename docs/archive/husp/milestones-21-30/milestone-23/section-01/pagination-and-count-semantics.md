# Module 23 — Pagination and Count Semantics

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 23 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Per-Domain and Blended Pagination Model

1. **Per-Domain Pagination (`categories.<domain>`):**
   - Each participating domain executes with the caller's validated `page` and `size` (bounded `size <= 100`, `page * size <= 10,000`).
   - Each `CategoryResultDto` reports its own truthful `total`, `page`, `size`, `totalPages`, `hasMore`, and `countExact`.
2. **Blended Result Stream (`blendedResults` & `blendedResultCount`):**
   - Normalized hits from the current page across all successful domains are deduplicated on `canonicalId` and blended deterministically up to `Math.min(200, successfulDomainCount * size)`.
   - `blendedResultCount` reports the exact number of items in `blendedResults`.
3. **Truthful Count Exactness (`countExact` & `totalCount`):**
   - `totalCount` sums the `total` matched across all successful participating domains.
   - `countExact` is `true` **only** when every participating domain succeeded (`partialResults == false`) and reported an exact count (`countExact == true`). If any domain experienced a failure, timeout, or approximate count (`gte`), top-level `countExact` is set to `false`.

