# HirrApp Unified Search Platform (HUSP) — Module 61
## Prerequisite Repository Audit Report: Advanced Boolean Search and Query Operators

**Document Version:** 1.0.0  
**Status:** COMPLETE & VERIFIED  
**Date:** 2026-11-02  
**Author:** Principal Enterprise Search Architect, Java 21 Spring Boot Engineer, OpenSearch Specialist  

---

### 1. Executive Summary

As part of the canonical 85-module HUSP roadmap, **Module 61 (Advanced Boolean Search and Query Operators)** establishes an enterprise-grade, deterministic Boolean search and query operator engine. This audit examines the existing repository implementation across Modules 1–60 (specifically Modules 18–24, 32–36, and 53–60) to determine existing query handling capabilities, identify reusable search architecture components, catalog missing capabilities, and map the exact integration points required.

The repository implementation maintains strict tenant isolation, role-based access control (RBAC), multi-field retrieval, and governed query normalization. Boolean search must seamlessly layer into this architecture without duplicating endpoints, replacing the search engine, or permitting raw OpenSearch DSL injection.

---

### 2. Existing Repository Architecture Audit

#### 2.1 Existing Query Normalization & Interpretation (Modules 19 & 21)
- **`SearchQueryNormalizer` & `DefaultSearchQueryNormalizer`**:
  - Handles single-pass code point sanitization, stripping control characters (`Cc`) and invisible format characters (`Cf`).
  - Converts typographic punctuation (curly quotes `“`, `”` $\to$ ASCII `"`; typographic dashes $\to$ ASCII `-`).
  - Applies Unicode NFC canonical composition.
  - Collapses whitespace and bounds repeated punctuation without word concatenation.
  - Enforces `maxQueryLength = 200` and `maxTokenCount = 30`.
  - Generates `canonicalDisplayQuery` (retaining punctuation like `(`, `)`, `"`, `:`), `normalizedMatchingQuery`, and `asciiFoldedQuery`.
- **`SearchQueryInterpreter` & `DefaultSearchQueryInterpreter`**:
  - Applies governed bidirectional and unidirectional synonym expansions (`GovernedSynonymDictionary`).
  - Evaluates controlled typographical recovery candidates (`TypoRecoveryEngine`) bounded by Levenshtein distance.
  - Bounded by `DomainExecutionPlan` (Module 24) to prevent combinatorial explosion.

#### 2.2 Existing Search API Contracts (Modules 18, 22, 53)
- **`POST /api/v1/search`**:
  - Request DTO: `UnifiedSearchRequest` (fields: `query`, `entityTypes`, `filters`, `page`, `size`, `sort`, `facets`, `tenantId`, `apiVersion`).
  - Rejects unknown JSON fields (preventing raw OpenSearch DSL injection).
  - Validated by `UnifiedSearchRequestValidator` into immutable `ValidatedSearchCriteria`.
- **`GET /api/v1/search`**:
  - Accepts URL query parameters (`q`, `type`, `page`, `size`, `sort`, `filters`).
  - Mapped directly to `UnifiedSearchRequest` and validated through `UnifiedSearchRequestValidator`.
- **`UnifiedSearchResponse`**:
  - Contains domain results (`CandidateSearchResult`, `JobSearchResult`, `CompanySearchResult`, `DocumentSearchResult`), pagination metadata, facets, and diagnostics.

#### 2.3 Existing OpenSearch Query Construction (Modules 20, 22, 24)
- **`OpenSearchMultiFieldQueryBuilder`**:
  - Resolves indices via `SearchIndexAliasResolver` (`hirrapp_jobs_v1`, `hirrapp_candidates_v1`, `hirrapp_companies_v1`, `hirrapp_documents_v1`).
  - Resolves authorized searchable fields and `_source` projections via `SearchableFieldCatalog`.
  - Builds `rootBoolQuery`:
    ```java
    Query rootBoolQuery = Query.of(q -> q.bool(b -> {
        b.must(lexicalMatchQuery);
        b.filter(filterClauses);
        b.mustNot(mustNotClauses);
        return b;
    }));
    ```
  - Mandatory security guarantees:
    - Server-side tenant isolation (`tenantId` filter for multi-tenant documents).
    - Lifecycle eligibility (`visibility != DELETED`).
    - Deterministic sorting with `id ASC` tie-breaker.
    - Deep-pagination window limit: `(page + 1) * size <= 10,000`.

#### 2.4 Existing Frontend Search Implementation (Modules 34, 36, 38)
- Located in `frontend/app/user/search/search.html`, `search.css`, and `search.js`.
- Implements hero search input with `⌘K` keyboard shortcut, active category pill filters, left-hand refinement filters, center column result cards, and right-hand quick tips.
- Communicates exclusively via `search.api.js` (`POST /api/v1/search` and `GET /api/v1/search`).
- Built with vanilla ES modules, HTML5, and CSS3 without frontend frameworks.

---

### 3. Reusable Architecture Components

| Component | Class / Location | Reusability in Module 61 |
| :--- | :--- | :--- |
| **Request Validator** | `UnifiedSearchRequestValidator` | Validates query bounds, invokes Boolean parser when operators exist, wraps into `ValidatedSearchCriteria`. |
| **Search Criteria** | `ValidatedSearchCriteria` | Carries the parsed Boolean AST alongside normalized query. |
| **Field Catalog** | `SearchableFieldCatalog` | Provides canonical mappings and analyzer definitions for field-specific predicates (`skill:`, `title:`, etc.). |
| **Sort Registry** | `SearchSortRegistry` | Preserved entirely; deterministic sorting continues to apply over Boolean result sets. |
| **Filter Registry** | `SearchFilterFieldRegistry` | Preserved entirely; left-sidebar UI filters and security filters compose orthogonally in `b.filter(...)`. |
| **Query Builder** | `OpenSearchMultiFieldQueryBuilder` | Injects translated Boolean `Query` into `b.must(...)` when present. |
| **Security Service** | `SearchAuthorizationService` | Enforces domain permissions and field allowlists before query execution. |

---

### 4. Missing Capabilities Identified

1. **Boolean Lexer & Tokenizer**:
   - Current tokenizer splits purely on whitespace and cleans boundaries for plain keyword tokens.
   - Missing tokenization for operators (`AND`, `OR`, `NOT`), grouping parentheses (`(`, `)`), exact phrase delimiters (`"..."`), and field prefixes (`skill:`, `title:`, etc.).
2. **Boolean AST Model**:
   - No object representation for logical expressions (`TermNode`, `PhraseNode`, `AndNode`, `OrNode`, `NotNode`, `GroupNode`, `FieldTermNode`).
3. **Deterministic Recursive Descent Parser**:
   - No parser to enforce standard operator precedence (Parentheses $>$ NOT $>$ AND $>$ OR) and detect syntax errors (unbalanced parentheses, missing operands, empty groups, consecutive operators).
4. **Boolean Query Validation & Complexity Guardrails**:
   - No validation for Boolean nesting depth, maximum OR branches, maximum negative clauses, or maximum field predicates.
5. **OpenSearch AST Translator**:
   - `OpenSearchMultiFieldQueryBuilder` currently generates a single `multiMatch` + keyword/synonym `should` query for the entire string.
   - Missing translation of Boolean AST into nested OpenSearch `bool` queries (`must`, `should`, `must_not`, `match_phrase`).
6. **Field-Specific Search Governance**:
   - No allowlist governing which indexed fields users are permitted to query via syntax (`field:value`).
7. **Frontend Operator Guidance**:
   - Frontend lacks contextual hints, operator documentation pills, and real-time syntax feedback for Boolean expressions.

---

### 5. Required Implementation Scope

1. **Create `com.hyrrapp.search.booleanquery` Package**:
   - `BooleanTokenType` & `BooleanQueryToken`: Token definitions.
   - `BooleanQueryTokenizer`: Lexical analyzer supporting case-insensitive operators, exact phrases, parentheses, and field prefixes.
   - `BooleanExpressionNode`, `TermNode`, `PhraseNode`, `AndNode`, `OrNode`, `NotNode`, `GroupNode`: AST nodes.
   - `BooleanQueryParser`: Deterministic recursive-descent parser.
   - `BooleanQueryProperties`: Configurable complexity limits.
   - `BooleanQueryValidator`: Guardrail enforcement and syntax validation.
   - `BooleanSearchFieldRegistry`: Whitelist of role-accessible fields per domain.
   - `OpenSearchBooleanQueryTranslator`: Converts AST to OpenSearch `Query`.
2. **Extend `ValidatedSearchCriteria`**:
   - Add optional `BooleanExpressionNode booleanExpression` property.
3. **Extend `UnifiedSearchRequestValidator`**:
   - Detect Boolean syntax in raw query.
   - If Boolean operators are detected, invoke `BooleanQueryParser` and `BooleanQueryValidator`.
   - If no Boolean operators are present, preserve 100% backward-compatible keyword normalization.
4. **Extend `OpenSearchMultiFieldQueryBuilder`**:
   - If `criteria.getBooleanExpression()` is present, translate AST via `OpenSearchBooleanQueryTranslator` and assign to `b.must(booleanQuery)`.
   - Security filters (`b.filter(...)`) and system deletions (`b.mustNot(...)`) remain strictly enforced outside the user's expression.
5. **Extend Frontend**:
   - Add Boolean operator guidance and quick tips in `search.html`.
   - Add syntax feedback in `search.js` for unbalanced quotes or parentheses.
6. **Automated Testing Suite**:
   - Unit tests for tokenizer, parser, AST, validation, field governance, and query translation.
   - Security tests proving `NOT` clauses cannot remove tenant or visibility filters.
   - Backward-compatibility regression tests.

---

### 6. Dependencies & Compatibility Matrix

- **Java**: 21 (Records, Sealed Interfaces / Pattern Matching where applicable).
- **Spring Boot**: 3.4.x.
- **OpenSearch Client**: 2.19.1 (Official Java Client `org.opensearch.client.opensearch._types.query_dsl.*`).
- **Lombok**: Builder and Value patterns.
- **JUnit 5 / AssertJ**: Test automation.

---

### 7. Known Limitations & Non-Goals

- **No Arbitrary Lucene Syntax**: Raw regex, fuzzy wildcards like `*` or `?`, and raw Lucene range syntax `[0 TO 100]` are explicitly excluded to prevent denial-of-service and unindexed table scans.
- **No Client DSL Injection**: The client cannot supply OpenSearch DSL objects or circumvent field allowlists.
- **No External AI/LLM**: Pure deterministic algorithmic parsing and translation.
- **No Breaking Changes**: Plain keyword searches like `Java Spring Boot Developer` must continue to execute without degradation or behavior shifts.

---

### 8. Audit Conclusion

The repository architecture is well-structured and prepared for Boolean query integration. The proposed implementation will plug cleanly into `UnifiedSearchRequestValidator` and `OpenSearchMultiFieldQueryBuilder` without modifying any database schemas, introducing microservices, or breaking existing API contracts.

