# Module 20 — Prerequisite and Repository Audit

## 1. Executive Summary
This audit inspects the existing HirrApp repository and verified deliverables from Modules 01–19 prior to implementing **Module 20 — Full-Text Retrieval and Multi-Field Query Engine**.

## 2. Relevant Repository Components Discovered

### 2.1 OpenSearch Client and Configuration
- **Client Library**: `org.opensearch.client:opensearch-java:2.13.0` with `org.apache.httpcomponents.client5:httpclient5:5.3.1` and `jakarta.json:jakarta.json-api:2.1.3`.
- **Configuration Classes**:
  - `OpenSearchConfig.java`: Registers the `OpenSearchClient` bean when `hyrrapp.search.opensearch.enabled=true` using `ApacheHttpClient5TransportBuilder` and `JacksonJsonpMapper`.
  - `OpenSearchProperties.java`: Configures `enabled`, `hosts`, `connectionTimeoutMs` (`3000`), `socketTimeoutMs` (`5000`), `maxConnections` (`50`), `maxConnectionsPerRoute` (`25`), `username`, `password`, and `tlsEnabled`.

### 2.2 Verified Index Families, Mappings, and Aliases (Modules 07–11)
`IndexFamily` and `CanonicalIndexRegistry` manage four canonical OpenSearch index families:

| IndexFamily | Entity Type | Physical Index | Read Alias | Write Alias | Tenant Scoped | Mapping Resource |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `JOB` | `JOB` (`job`) | `hirrapp_jobs_v1` | `hirrapp_jobs_read` | `hirrapp_jobs_write` | `true` | `opensearch/mappings/jobs-index-v1.json` |
| `CANDIDATE` | `CANDIDATE` (`candidate`) | `hirrapp_candidates_v1` | `hirrapp_candidates_read` | `hirrapp_candidates_write` | `false` | `opensearch/mappings/candidates-index-v1.json` |
| `COMPANY` | `COMPANY` (`company`) | `hirrapp_companies_v1` | `hirrapp_companies_read` | `hirrapp_companies_write` | `false` | `opensearch/mappings/companies-index-v1.json` |
| `DOCUMENT` | `DOCUMENT` (`document`) | `hirrapp_documents_v1` | `hirrapp_documents_read` | `hirrapp_documents_write` | `true` | `opensearch/mappings/documents-index-v1.json` |

- **Missing Index Family (`RECRUITMENT_CONTENT` / `content`)**: Although `SearchEntityType.RECRUITMENT_CONTENT` is registered in `SearchEntityRegistry` (Module 06), no `IndexFamily` enum entry, OpenSearch mapping file, or projection table exists for `RECRUITMENT_CONTENT`. Therefore, requests targeting `content` must continue to return `SearchExecutionUnavailableException` (HTTP `503 Service Unavailable`).

### 2.3 Module 18 & Module 19 Contracts
- `UnifiedSearchRequest`, `UnifiedSearchRequestValidator`, `ValidatedSearchCriteria`, `UnifiedSearchExecutionPort`, `DefaultUnifiedSearchExecutionAdapter`, `UnifiedSearchResponse`.
- `SearchQueryNormalizer`, `DefaultSearchQueryNormalizer`, `NormalizedSearchQuery` (`canonicalDisplayQuery`, `normalizedMatchingQuery`, `asciiFoldedQuery`, `tokens`, `outcome`).

### 2.4 Existing Search Engine vs OpenSearch Retrieval
- Previously, `DefaultUnifiedSearchExecutionAdapter` delegated `JOB`, `COMPANY`, and `CANDIDATE` searches exclusively to `SearchService` -> `LocalProjectionSearchEngine` (H2/PostgreSQL projection scan) and had no OpenSearch multi-field `SearchRequest` query builder, index alias resolver, hit-to-DTO mapper, or `DOCUMENT` retrieval support.

## 3. Proposed Retrieval Architecture for Module 20
Create `com.hyrrapp.search.retrieval` containing:
1. **`SearchableFieldCatalog`** & **`SearchFieldDefinition`**: Server-controlled catalog mapping each supported `SearchEntityType` (`JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`) to its verified OpenSearch field paths, field weights/boosts, field types (`TEXT`, `KEYWORD`, `RAW_SUBFIELD`), and allowed source-fetch (`_source` include) allowlists.
2. **`SearchIndexAliasResolver`**: Resolves `SearchEntityType` -> `IndexFamily` -> verified `readAlias` (`hirrapp_jobs_read`, `hirrapp_candidates_read`, `hirrapp_companies_read`, `hirrapp_documents_read`) via `CanonicalIndexRegistry`, enforcing `IndexLifecycleState.isReadPermitted()` (`ACTIVE`, `DEGRADED`, `MIGRATING`, `READ_ONLY`, `RETIRING`) and rejecting `RETIRED` or `FAILED` index families.
3. **`OpenSearchMultiFieldQueryBuilder`**: Builds typed `org.opensearch.client.opensearch.core.SearchRequest` instances using the official OpenSearch Java client API:
   - Combines `multi_match` (`best_fields` / `cross_fields` with `Operator.Or` and server-controlled field weights on analyzed `text` fields like `title^3.0`, `content^1.0`, `attributes.skillsText^2.0`, `attributes.location^1.5`) with exact `terms` matching on normalized `keyword` / `.raw` fields (`attributes.skills^3.5`, `title.raw^4.0`) to resolve the Module 19 `standard`-tokenizer technical-symbol (`C++`, `C#`, `.NET`) trade-off!
   - Enforces mandatory server-side visibility (`visibility: PUBLIC` or tenant-authorized `COMPANY_INTERNAL`), status/eligibility (`attributes.status: ACTIVE`, `attributes.searchable: true`, `attributes.publicProfile: true`, `attributes.isActive: true`), and trusted tenant isolation (`companyId` filter when required).
   - Restricts `_source` fields via `SourceConfig` (`includes` allowlist only; never fetches `fileChecksum` or unapproved fields), sets explicit request timeout (`timeout: "3000ms"`), and bounds `from` and `size` (`trackTotalHits` capped at `10000`).
4. **`OpenSearchHitResultMapper`** & **`DocumentSearchResultDto`**: Safely maps OpenSearch `Hit<SearchDocumentEnvelope>` objects into approved public DTOs (`JobSearchResultDto`, `CandidateSearchResultDto`, `CompanySearchResultDto`, `DocumentSearchResultDto`), stripping all internal OpenSearch metadata and never exposing private fields.
5. **`OpenSearchMultiFieldRetrievalEngine`**: Orchestrates OpenSearch query execution when `OpenSearchClient` is enabled and active, translating timeouts, connection errors, or rejected queries into `SearchExecutionUnavailableException` (HTTP `503 Service Unavailable`) without leaking stack traces, index names, or query DSL, and never fabricating empty results on OpenSearch failure!

