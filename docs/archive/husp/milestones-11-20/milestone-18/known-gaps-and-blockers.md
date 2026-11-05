# Module 18 — Known Gaps and Blockers

## 1. Known Architectural Gaps (Deferred to Future Roadmap Modules by Design)
1. **Multi-Domain OpenSearch Retrieval for `DOCUMENT` and `RECRUITMENT_CONTENT` (Deferred to Module 20)**:
   - While `DOCUMENT` and `RECRUITMENT_CONTENT` are registered in `SearchEntityRegistry` and validated by `UnifiedSearchRequestValidator`, their live multi-index query execution is scheduled for **Module 20 (Multi-Entity Search Orchestration)**.
   - In accordance with Module 18's honest-execution requirement, `DefaultUnifiedSearchExecutionAdapter` throws `SearchExecutionUnavailableException` (HTTP `503 Service Unavailable`, `SEARCH_EXECUTION_UNAVAILABLE`) when `document` or `content` is requested, rather than fabricating empty or synthetic results.
2. **Advanced Query Normalization and Text Analysis Pipeline (Deferred to Module 19)**:
   - Module 18 performs request-boundary sanitization (control-character stripping, whitespace normalization, length bounds, and DSL token rejection). Linguistic query normalization, synonym expansion, and token analysis are scheduled for **Module 19 (Search Query Normalization and Text Analysis)**.

## 2. Active Blockers
- **None**. All Module 18 requirements, contracts, security checks, and automated tests are complete and passing.

