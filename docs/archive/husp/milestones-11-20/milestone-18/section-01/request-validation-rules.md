# Module 18 — Request Validation Rules

## 1. Validation Component
All incoming `UnifiedSearchRequest` payloads are validated deterministically by `UnifiedSearchRequestValidator` before `UnifiedSearchExecutionPort.execute(...)` is invoked. Every validation error is collected into a `Map<String, String>` of field-level diagnostics and thrown as `SearchRequestValidationException` (HTTP `400 Bad Request`).

## 2. Validation Rule Matrix

| Rule ID | Target Field | Enforcement Rule | Error Key & Diagnostic |
| :--- | :--- | :--- | :--- |
| `VAL-01` | Top-level JSON | Reject any unrecognized property captured by `@JsonAnySetter` | `unknownFields`: `Unrecognized request fields are not allowed: [...]` |
| `VAL-02` | `query` | Must be non-null and non-blank after stripping ISO control chars (`\u0000-\u001F`, `\u007F`) and collapsing whitespace | `query`: `Search query must not be blank` |
| `VAL-03` | `query` | Normalized length must not exceed `200` characters | `query`: `Search query must not exceed 200 characters` |
| `VAL-04` | `query` | Must not contain raw OpenSearch DSL or script injection markers (`{`, `}`, `_index`, `_script`, `match_all`, `query_string`) | `query`: `Search query contains disallowed query syntax or control tokens` |
| `VAL-05` | `entityTypes` | Max `5` entity types per request; no blank entries | `entityTypes`: `Cannot request more than 5 entity types in a single search` |
| `VAL-06` | `entityTypes` | Each entry must resolve via `SearchEntityType.fromCode(...)` and be registered in `SearchEntityRegistry` (physical index names like `hirrapp_jobs_v1` are rejected) | `entityTypes`: `Unsupported search entity type: '...'` |
| `VAL-07` | `page` | `0 <= page <= 500` (defaults to `0` if omitted) | `page`: `Page must be >= 0` / `Page must not exceed 500` |
| `VAL-08` | `size` | `1 <= size <= 50` (defaults to `10` if omitted) | `size`: `Page size must be >= 1` / `Page size must not exceed 50` |
| `VAL-09` | `sort` | Must belong to the union of `SearchEntityMetadata.sortableFields()` for the requested entity types or canonical aliases (`relevance`, `publishedAt`, `createdAt`, `updatedAt`, `salaryMax`, `salaryMin`, `title`, `name`, `totalExperienceYears`) | `sort`: `Unsupported sort field '...' for requested entity types` |
| `VAL-10` | `filters` | Max `15` filter criteria per request | `filters`: `Cannot specify more than 15 filter criteria` |
| `VAL-11` | `filters[i]` | Reject unrecognized properties inside any `SearchFilterCriterion` | `filters[i].unknownFields`: `Unrecognized filter fields are not allowed` |
| `VAL-12` | `filters[i].field` | Must be non-blank and belong to the server-side `filterableFields` allowlist for the requested entity types | `filters[i].field`: `Field '...' is not filterable for the requested entity types` |
| `VAL-13` | `filters[i].value` | Must be non-null; nested JSON objects (`Map`) are forbidden; `IN` requires a non-empty `Collection` (max 25 items); `GTE`/`LTE` require `Number` or non-blank `String` | `filters[i].value`: `Nested object filter values are not permitted` |

