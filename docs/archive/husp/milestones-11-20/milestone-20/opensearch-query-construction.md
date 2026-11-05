# Module 20 — OpenSearch Query Construction

## 1. Typed Client Query Builder (`OpenSearchMultiFieldQueryBuilder`)
`OpenSearchMultiFieldQueryBuilder` constructs `org.opensearch.client.opensearch.core.SearchRequest` objects using the typed Java client builders (`Query`, `BoolQuery`, `MultiMatchQuery`, `TermsQuery`, `TermQuery`, `RangeQuery`). String concatenation is never used to construct JSON queries.

## 2. Hybrid Multi-Field Lexical Strategy
To support both analyzed natural-language terms and punctuation-preserving technical identifiers (`C++`, `C#`, `.NET`, `Node.js`) documented in Module 19, `buildMultiFieldLexicalQuery(...)` constructs a `bool` query with `minimum_should_match: "1"` containing:
1. **`multi_match` (`best_fields`, `operator: OR`) on `ANALYZED_TEXT` fields** using `NormalizedSearchQuery.normalizedMatchingQuery`.
2. **`multi_match` (`best_fields`, `operator: OR`) on `ANALYZED_TEXT` fields** using `NormalizedSearchQuery.asciiFoldedQuery` (added whenever Latin diacritics were folded, e.g., `"café"` -> `"cafe"`).
3. **`terms` query on `NORMALIZED_KEYWORD` fields** (`attributes.skills`, `attributes.industry`, `attributes.documentCategory`) using `NormalizedSearchQuery.tokens` (which preserves `"c++"`, `"c#"`, `".net"`).
4. **`term` query on `RAW_SUBFIELD` fields** (`title.raw`, `attributes.originalFilename.raw`) using `NormalizedSearchQuery.asciiFoldedQuery`.

## 3. Root Boolean Query Structure
- **`must`**: Hybrid multi-field lexical `bool` query (`minimum_should_match: "1"`).
- **`filter`**:
  - `term`: `entityType` (`JOB`, `COMPANY`, `CANDIDATE`, or `DOCUMENT`).
  - Domain visibility, active/verified status, and tenant isolation (`companyId`) filters.
  - Approved user filter criteria from `ValidatedSearchCriteria.normalizedFilterMap`.
- **`must_not`**:
  - `term`: `visibility = "DELETED"`.

