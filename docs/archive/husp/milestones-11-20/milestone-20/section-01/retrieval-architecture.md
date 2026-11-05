# Module 20 — Retrieval Architecture

## 1. Architectural Overview
Module 20 implements the full-text, multi-field OpenSearch retrieval engine (`com.hyrrapp.search.retrieval`) behind the established Module 18 (`UnifiedSearchExecutionPort`) and Module 19 (`NormalizedSearchQuery`) boundaries.

```mermaid
flowchart LR
    API["GlobalSearchController\nPOST /api/v1/search"] --> VAL["UnifiedSearchRequestValidator\n(Module 18 + 19)"]
    VAL --> EXEC["DefaultUnifiedSearchExecutionAdapter"]
    EXEC --> ENG["OpenSearchMultiFieldRetrievalEngine"]
    ENG --> QB["OpenSearchMultiFieldQueryBuilder"]
    QB --> ALIAS["SearchIndexAliasResolver\n(CanonicalIndexRegistry)"]
    QB --> CAT["SearchableFieldCatalog"]
    ENG --> OS["OpenSearchClient\n(opensearch-java 2.13.0)"]
    ENG --> MAP["OpenSearchHitResultMapper\n-> Approved Public DTOs"]
```

## 2. Core Components
1. **`SearchableFieldCatalog` & `SearchFieldDefinition`**: Server-controlled catalog mapping each supported `SearchEntityType` (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`) to its verified OpenSearch field paths, field mapping kinds (`ANALYZED_TEXT`, `NORMALIZED_KEYWORD`, `RAW_SUBFIELD`), boost weights, and `_source` include allowlists.
2. **`SearchIndexAliasResolver`**: Maps `SearchEntityType` -> `IndexFamily` -> verified `readAlias` (`hirrapp_jobs_read`, `hirrapp_candidates_read`, `hirrapp_companies_read`, `hirrapp_documents_read`) via `CanonicalIndexRegistry`, enforcing index lifecycle readability (`IndexLifecycleState`).
3. **`OpenSearchMultiFieldQueryBuilder`**: Builds typed `org.opensearch.client.opensearch.core.SearchRequest` payloads combining `multi_match` (`best_fields`), ASCII-folded `multi_match`, and `terms`/`term` queries on normalized keyword and `.raw` fields, together with mandatory visibility, eligibility, and server-side tenant isolation filters.
4. **`OpenSearchHitResultMapper`**: Maps `Hit<SearchDocumentEnvelope>` hits into `JobSearchResultDto`, `CompanySearchResultDto`, `CandidateSearchResultDto`, and `DocumentSearchResultDto` while enforcing secondary privacy and tenant checks.
5. **`OpenSearchMultiFieldRetrievalEngine`**: Executes queries against `OpenSearchClient`, records sanitized operational metrics, and translates timeouts or cluster errors into `SearchExecutionUnavailableException` (HTTP `503 Service Unavailable`) without fabricating results.

