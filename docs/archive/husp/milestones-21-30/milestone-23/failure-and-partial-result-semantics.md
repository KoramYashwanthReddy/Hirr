# Module 23 — Failure and Partial Result Semantics

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 23 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Per-Domain Execution State Model (`DomainExecutionState`)

Each participating domain records a `DomainExecutionSummary` in `UnifiedSearchResponse.domainOutcomes`:
- `SUCCESS`: Domain query succeeded and returned `totalMatched > 0`.
- `SUCCESS_EMPTY`: Domain query succeeded with `totalMatched == 0`.
- `FAILED`: Domain query failed due to an index lifecycle failure or backend execution error.
- `TIMED_OUT`: Domain query exceeded its execution timeout budget.
- `SKIPPED_UNSUPPORTED`: Domain is not supported in the active execution mode.
- `SKIPPED_UNAUTHORIZED`: Domain was skipped due to authorization policy.

---

## 2. Overall Response Classification

| Scenario | HTTP Status | `executionStatus` | `partialResults` | `countExact` |
|---|---|---|---|---|
| All requested domains succeed (`SUCCESS` / `SUCCESS_EMPTY`) | `200 OK` | `SUCCESS` | `false` | `true` (unless OpenSearch `gte`) |
| At least 1 domain succeeds AND >= 1 domain fails/times out/unsupported | `200 OK` | `PARTIAL_SUCCESS` | `true` | `false` |
| **All** requested domains fail, time out, or are unsupported | `503 Service Unavailable` | Error (`SEARCH_EXECUTION_UNAVAILABLE`) | N/A | N/A |
| Authorization violation (`AccessDeniedException`) | `403 Forbidden` | Error (`ACCESS_DENIED`) | N/A | N/A |
| Invalid request parameter (`SearchRequestValidationException`) | `400 Bad Request` | Error (`VALIDATION_ERROR`) | N/A | N/A |

