# Module 18 — API Documentation and Compatibility

## 1. Backward Compatibility Guarantees
All existing search endpoints in `GlobalSearchController` remain 100% intact and verified by existing regression suites (`SearchControllerSecurityIntegrationTest`, `SearchServiceImplTest`):
- `GET /api/v1/search` — Global multi-category search via query parameters (`q`, `category`, `location`, `workMode`, `employmentType`, `experienceLevel`, `department`, `skills`, `company`, `companyId`, `salaryMin`, `salaryMax`, `easyApply`, `industry`, `experienceYears`, `sort`, `page`, `size`).
- `GET /api/v1/search/jobs` — Dedicated job search endpoint.
- `GET /api/v1/search/companies` — Dedicated company search endpoint.
- `GET /api/v1/search/candidates` — Dedicated recruiter/admin candidate search endpoint.
- `GET /api/v1/search/autocomplete` — Typeahead suggestions endpoint.
- `GET /api/v1/search/trending` — Trending search queries endpoint.

## 2. OpenAPI / Swagger Annotations
`GlobalSearchController.executeUnifiedSearch(...)` is annotated with SpringDoc OpenAPI metadata (`@Operation(summary = "Execute Unified Search (Module 18)")`) under the `"Global Search"` tag, automatically exposing `UnifiedSearchRequest` and `UnifiedSearchResponse` schemas at `/v3/api-docs` and `/swagger-ui.html`.

## 3. Correlation & Request Tracing
- Accepts either `X-Correlation-ID` or `X-Request-ID` request headers (or reads the active MDC correlation ID populated by `CorrelationIdFilter`).
- Sanitizes the correlation ID via `CorrelationContext.sanitizeOrGenerate(...)` (`^[a-zA-Z0-9._-]{1,64}$`).
- Echoes `X-Correlation-ID` in the HTTP response headers and in `UnifiedSearchResponse.correlationId` (or `ErrorResponse.correlationId` on error responses).

