# Module 18 — Test and Verification Report

## 1. Automated Test Execution Summary

| Module | Test Command | Tests Run | Passed | Failed | Errors | Skipped |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp-search-service` | `.\mvnw.cmd test -f services\hyrrapp-search-service\pom.xml` | 236 | 236 | 0 | 0 | 0 |
| `hyrrapp-common` | `.\mvnw.cmd test -f services\hyrrapp-common\pom.xml` | 91 | 91 | 0 | 0 | 0 |
| `hyrrapp-jobs-service` | `.\mvnw.cmd test -f services\hyrrapp-jobs-service\pom.xml` | 43 | 43 | 0 | 0 | 0 |
| **Total Verified** | | **370** | **370** | **0** | **0** | **0** |

## 2. Module 18 Test Suites Added

### 2.1 `UnifiedSearchRequestValidatorTest` (9 Unit Tests)
- Valid request normalization (`query` whitespace collapsing, default `page=0`, `size=10`, `sort=relevance`, filter criteria mapping).
- Blank query and over-length query (> 200 chars) rejection with `SearchRequestValidationException`.
- Raw OpenSearch DSL / script token rejection (`{"_index": ...}`, `_script`, `match_all`).
- Unrecognized top-level JSON field rejection (`@JsonAnySetter`).
- Unsupported `entityTypes` and physical index name (`hirrapp_jobs_v1`) rejection.
- Disallowed filter field, nested Map filter value, and invalid `IN` operator value rejection.
- Out-of-range pagination (`page < 0`, `page > 500`, `size < 1`, `size > 50`) and invalid `sort` field rejection.
- Role-based authorization check: anonymous and `ROLE_CANDIDATE` callers rejected with `AccessDeniedException` when requesting `candidate` or `document` entity types; `ROLE_RECRUITER` permitted.
- Tenant boundary anti-spoofing check: client-supplied `tenantId` differing from `SearchPrincipal.companyId` rejected with `AccessDeniedException`.

### 2.2 `UnifiedSearchApiIntegrationTest` (7 `@SpringBootTest` MockMvc Integration Tests)
- `POST /api/v1/search` with valid `JOB` and `COMPANY` request returns HTTP `200 OK`, `UnifiedSearchResponse`, and echoes `X-Correlation-ID`.
- `POST /api/v1/search` with invalid parameters (`query=""`, `size=999`) returns HTTP `400 Bad Request` (`VALIDATION_ERROR`) with field-level `details`.
- `POST /api/v1/search` with unrecognized JSON property returns HTTP `400 Bad Request` (`VALIDATION_ERROR`).
- `POST /api/v1/search` with malformed JSON syntax returns HTTP `400 Bad Request` (`MALFORMED_REQUEST_BODY`).
- `POST /api/v1/search` requesting restricted `candidate` entity type as anonymous caller returns HTTP `403 Forbidden` (`ACCESS_DENIED`).
- `POST /api/v1/search` with spoofed `tenantId` conflicting with authenticated JWT `companyId` returns HTTP `403 Forbidden` (`ACCESS_DENIED`).
- `POST /api/v1/search` requesting `document` entity type (authorized recruiter, pending Module 20 retrieval) returns HTTP `503 Service Unavailable` (`SEARCH_EXECUTION_UNAVAILABLE`) without fabricating results.

