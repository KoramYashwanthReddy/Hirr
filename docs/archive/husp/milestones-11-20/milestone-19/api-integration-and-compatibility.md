# Module 19 — API Integration and Compatibility

## 1. Integration with Module 18 Execution Boundary
Module 19 integrates cleanly into the existing Module 18 validation and execution pipeline without adding new endpoints or breaking existing API contracts:
1. `GlobalSearchController.executeUnifiedSearch(...)` delegates incoming `POST /api/v1/search` requests to `UnifiedSearchRequestValidator.validate(...)`.
2. `UnifiedSearchRequestValidator` performs raw DSL token checks, invokes `SearchQueryNormalizer.normalize(...)`, verifies `normalizedQuery.isValidSearchable()`, re-checks the normalized output for DSL tokens (blocking zero-width obfuscated attacks like `_scr\u200Bipt`), and attaches `NormalizedSearchQuery` to `ValidatedSearchCriteria`.
3. `DefaultUnifiedSearchExecutionAdapter.execute(...)` verifies `normalizedQuery.isValidSearchable()`, passes `normalizedMatchingQuery` to downstream `SearchService` methods, and populates `UnifiedSearchResponse.query` with `canonicalDisplayQuery`.

## 2. Empty & Punctuation-Only Query Safeguard (`AC-13`)
- Queries consisting solely of whitespace, invisible format characters (`\u200B`, `\uFEFF`), or standalone punctuation (`"... !!! ???"`) yield `QueryNormalizationOutcome.EMPTY_AFTER_NORMALIZATION` (`isValidSearchable() == false`).
- Both `UnifiedSearchRequestValidator` and `DefaultUnifiedSearchExecutionAdapter` reject such queries with `SearchRequestValidationException` (HTTP `400 Bad Request`, `VALIDATION_ERROR`), preventing unintended full-scan retrieval.

## 3. Backward Compatibility
- All Module 18 `POST /api/v1/search` request/response schemas and legacy `GET /api/v1/search*` endpoints remain 100% compatible.
- Honest execution behavior (`HTTP 503 Service Unavailable` `SEARCH_EXECUTION_UNAVAILABLE` for unimplemented retrieval domains `document` and `content`) is preserved.

