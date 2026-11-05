# Module 19 — Prerequisite and Repository Audit

## 1. Executive Summary
This audit inspects the existing HirrApp repository and verified deliverables from Modules 01–18 prior to implementing **Module 19 — Search Query Normalization and Text Analysis**.

## 2. Relevant Files and Components Discovered

### 2.1 Search API and Request Validation Boundary (Module 18)
- `services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/controller/GlobalSearchController.java`: Exposes `POST /api/v1/search` and legacy `GET /api/v1/search*` endpoints.
- `services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/api/UnifiedSearchRequest.java`: Typed JSON request payload (`query`, `entityTypes`, `filters`, `page`, `size`, `sort`, `tenantId`).
- `services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/api/UnifiedSearchRequestValidator.java`: Validates request limits (`MAX_QUERY_LENGTH = 200`), strips ISO control characters, rejects raw OpenSearch DSL tokens (`{`, `}`, `_index`, `_script`, `match_all`, `query_string`, `function_score`), validates entity types against `SearchEntityRegistry`, enforces RBAC and tenant anti-spoofing, and outputs `ValidatedSearchCriteria`.
- `services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/api/ValidatedSearchCriteria.java`: Immutable value object carrying `correlationId`, `sanitizedQuery`, `entityTypes`, `filters`, `normalizedFilterMap`, `page`, `size`, `sort`, `effectiveTenantId`, and `principal`.
- `services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/api/UnifiedSearchExecutionPort.java` & `DefaultUnifiedSearchExecutionAdapter.java`: Execution boundary that delegates validated criteria to `SearchService`.

### 2.2 Canonical Entity Registry & Document Mappers (Modules 06–10)
- `SearchEntityRegistry.java`: Registers `JOB`, `CANDIDATE`, `COMPANY`, `DOCUMENT`, and `RECRUITMENT_CONTENT` metadata (`searchableFields`, `filterableFields`, `sortableFields`).
- `JobSearchDocumentMapper.java`, `CandidateSearchDocumentMapper.java`, `CompanySearchDocumentMapper.java`, `RecruitmentDocumentSearchDocumentMapper.java`: Transform projections into `SearchDocumentEnvelope`.

### 2.3 OpenSearch Index Mappings and Analyzers (Modules 07–10)
- `services/hyrrapp-search-service/src/main/resources/opensearch/mappings/jobs-index-v1.json`
- `services/hyrrapp-search-service/src/main/resources/opensearch/mappings/candidates-index-v1.json`
- `services/hyrrapp-search-service/src/main/resources/opensearch/mappings/companies-index-v1.json`
- `services/hyrrapp-search-service/src/main/resources/opensearch/mappings/documents-index-v1.json`

All four index mappings use consistent analysis pipelines:
1. **Keyword Normalizers** (`*_keyword_normalizer`): `custom` normalizer with `["lowercase", "asciifolding"]` filters. Applied to `.raw` subfields and `keyword` fields (including `skills`, `workMode`, `employmentType`, `experienceLevel`, `industry`).
2. **Name / Title Analyzers** (`job_title_analyzer`, `candidate_name_analyzer`, `company_name_analyzer`, `document_name_analyzer`): `standard` tokenizer + `["lowercase", "asciifolding"]` filters.
3. **Full-Text Content Analyzers** (`*_text_analyzer`): `standard` tokenizer + `["lowercase", "asciifolding", "stop"]` filters.

### 2.4 Downstream Search Engine (`LocalProjectionSearchEngine`)
- `LocalProjectionSearchEngine.java`: Splits queries on `\\s+` and matches lowercased phrases and tokens against projection fields (`title`, `skills`, `companyName`, `department`, `description`, `headline`).

## 3. Existing Query-Normalization Capabilities and Gaps
Currently, `UnifiedSearchRequestValidator.validateAndSanitizeQuery(...)` performs basic request-boundary sanitization:
- Strips `\p{Cntrl}`, trims, and collapses `\s+` to a single space.
- Checks `MAX_QUERY_LENGTH = 200` and blocks DSL markers.

**Identified Gaps Addressed by Module 19**:
1. **No Unicode Canonicalization**: Decomposed Unicode sequences (NFD, e.g., `e` + `\u0301`) are not normalized to NFC (`\u00E9`), causing identical visual queries to produce different string representations and inconsistent length calculations.
2. **Incomplete Invisible Character Handling**: Zero-width spaces (`\u200B`, `\u200C`, `\u200D`, `\uFEFF` BOM) are Unicode category `Cf` (Format), not `Cc` (`\p{Cntrl}`), and can pass through unstripped or allow empty/invisible queries.
3. **Punctuation-Only Queries**: A query containing only punctuation such as `"..."` or `"???"` or `"---"` passes `isBlank()` in Module 18 and could reach retrieval without any searchable token.
4. **Typographic Quote & Dash Variance**: Smart quotes (`\u2018`, `\u2019`, `\u201C`, `\u201D`) and typographic dashes (`\u2013`, `\u2014`) are not unified with standard ASCII `'` / `"` / `-`.
5. **Lack of Structured Normalized Query Contract**: Downstream services receive only a raw `String sanitizedQuery` rather than a rich, deterministic `NormalizedSearchQuery` carrying `canonicalDisplayQuery`, `normalizedMatchingQuery`, `asciiFoldedQuery`, and bounded lexical `tokens` that preserve technical terms (`C++`, `C#`, `.NET`, `Node.js`, `CI/CD`, `full-stack`).

## 4. Existing Dependencies Suitable for Text Processing
- **Java 21 Standard Library**: `java.text.Normalizer` (Unicode Standard Annex #15 NFC/NFD/NFKC/NFKD), `java.lang.Character` Unicode script/category inspection, `java.util.Locale.ROOT`.
- **No external NLP or ML libraries required**: Standard JDK 21 Unicode support provides fast, zero-dependency, deterministic normalization.

## 5. Proposed Implementation Boundaries
1. Create `com.hyrrapp.search.normalization` package containing:
   - `SearchQueryNormalizationProperties` (`@ConfigurationProperties(prefix = "hyrrapp.search.normalization")`) with validated bounds (`enabled = true`, `maxQueryLength = 200`, `maxTokenCount = 32`, `maxRepeatedPunctuation = 2`).
   - `QueryNormalizationOutcome` enum (`NORMALIZED`, `UNCHANGED`, `EMPTY_AFTER_NORMALIZATION`, `REJECTED_LIMIT_EXCEEDED`).
   - `NormalizedSearchQuery` immutable value contract (`canonicalDisplayQuery`, `normalizedMatchingQuery`, `asciiFoldedQuery`, `tokens`, `characterLength`, `tokenCount`, `outcome`).
   - `SearchQueryNormalizer` interface and `DefaultSearchQueryNormalizer` implementation.
2. Integrate `SearchQueryNormalizer` into `ValidatedSearchCriteria` and `DefaultUnifiedSearchExecutionAdapter` (as well as `UnifiedSearchRequestValidator` / `SearchServiceImpl`) so that:
   - Validated requests produce a `NormalizedSearchQuery` attached to `ValidatedSearchCriteria`.
   - Queries that normalize to empty / zero searchable tokens (e.g., `"..."`, `"!@#$"`, `"\u200B"`) are rejected with HTTP `400 Bad Request` (`VALIDATION_ERROR`) before reaching retrieval.
   - `UnifiedSearchResponse` continues to return the existing Module 18 contract (`query` set to `canonicalDisplayQuery`) without breaking any existing API clients.

