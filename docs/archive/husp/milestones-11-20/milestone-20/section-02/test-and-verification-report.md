# Module 20 — Test and Verification Report

## 1. Automated Test Execution Summary

| Module | Test Command | Tests Run | Passed | Failed | Errors | Skipped |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `hyrrapp-search-service` | `.\mvnw.cmd test -f services\hyrrapp-search-service\pom.xml` | 272 | 272 | 0 | 0 | 0 |
| `hyrrapp-common` | `.\mvnw.cmd test -f services\hyrrapp-common\pom.xml` | 91 | 91 | 0 | 0 | 0 |
| `hyrrapp-jobs-service` | `.\mvnw.cmd test -f services\hyrrapp-jobs-service\pom.xml` | 43 | 43 | 0 | 0 | 0 |
| **Total Verified** | | **406** | **406** | **0** | **0** | **0** |

## 2. Module 20 Test Suites Added

### 2.1 `OpenSearchMultiFieldQueryBuilderTest` (5 Unit Tests)
- Verifies `SearchableFieldCatalog` field definitions, mapping kinds, boosts, and `_source` include lists for `JOB`, `CANDIDATE`, `COMPANY`, and `DOCUMENT` (confirming `attributes.fileChecksum` and `attributes.ownerId` are excluded).
- Verifies `SearchIndexAliasResolver` resolves `hirrapp_jobs_read`, `hirrapp_candidates_read`, `hirrapp_companies_read`, and `hirrapp_documents_read`, rejects `RECRUITMENT_CONTENT` (`content`), and rejects `FAILED`/`RETIRED` index lifecycle states.
- Verifies `OpenSearchMultiFieldQueryBuilder` constructs a typed `SearchRequest` with hybrid `multi_match` + ASCII-folded `multi_match` + normalized keyword `terms` + `.raw` `term` clauses, mandatory visibility/status filters, `must_not: visibility=DELETED`, bounded `from`/`size`, `timeout`, and `_source` includes.
- Verifies empty/punctuation-only normalized queries are rejected with `SearchRequestValidationException` and never build `match_all`.
- Verifies role and server-side tenant isolation on `CANDIDATE` and `DOCUMENT` queries (`companyId` filter enforced; missing tenant context rejected with `AccessDeniedException`).

### 2.2 `OpenSearchHitResultMapperAndEngineTest` (2 Unit Tests)
- Verifies `OpenSearchHitResultMapper` maps `Hit<SearchDocumentEnvelope>` into `JobSearchResultDto`, `CandidateSearchResultDto`, and `DocumentSearchResultDto` while filtering out non-searchable candidates and cross-tenant documents.
- Verifies `OpenSearchMultiFieldRetrievalEngine` accurately returns empty `CategoryResultDto` (`total=0`) on 0-hit responses and throws `SearchExecutionUnavailableException` on `timedOut=true` or `SocketTimeoutException`.

### 2.3 `OpenSearchRetrievalApiIntegrationTest` (2 `@SpringBootTest` MockMvc Integration Tests)
- Verifies end-to-end `POST /api/v1/search` execution across `job` and tenant-scoped `document` domains through `OpenSearchMultiFieldRetrievalEngine` (returning HTTP `200 OK` with mapped DTOs and no leaked `fileChecksum`).
- Verifies end-to-end `POST /api/v1/search` returns HTTP `503 Service Unavailable` (`SEARCH_EXECUTION_UNAVAILABLE`) when OpenSearch times out.

## 3. Live OpenSearch Cluster Verification Note
- No live external OpenSearch daemon is running in the local test environment (`hyrrapp.search.opensearch.enabled=false` by default in `application.yaml`). All query construction, transport serialization, hit mapping, security, and failure-handling paths were verified via unit and `@SpringBootTest` MockMvc integration tests; live external cluster execution is honestly recorded as environment-dependent (`AC-18`).

