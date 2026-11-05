# Module 20 — Resource Limits and Error Handling

## 1. Retrieval Limits and Resource Controls
- **Maximum Page Size**: `MAX_PAGE_SIZE = 50` hits per domain request.
- **Maximum Result Window**: `MAX_RESULT_WINDOW = 10,000` (`from` is capped at `MAX_RESULT_WINDOW - size`).
- **Explicit Request Timeout**: `SearchRequest.timeout(...)` is set to `Math.max(500, openSearchProperties.getSocketTimeoutMs()) + "ms"` (default `5000ms`), and Apache HttpClient 5 transport timeouts (`connectionTimeoutMs = 3000`, `socketTimeoutMs = 5000`) are enforced by `OpenSearchConfig`.
- **Source Projection Filtering**: `SearchRequest.source(...)` includes only the approved fields in `SearchableFieldCatalog.getSourceIncludes(entityType)`, minimizing network payload size and preventing exposure of confidential document attributes.

## 2. Failure Classification and Safe Error Handling
`OpenSearchMultiFieldRetrievalEngine` handles all execution failures deterministically without retries, unrestricted fallback queries, or fabricated empty results:
- **Response `timedOut == true`**: Logs `OPENSEARCH_QUERY_TIMED_OUT` with `correlationId` and `durationMs` and throws `SearchExecutionUnavailableException` (HTTP `503 Service Unavailable`).
- **`SocketTimeoutException`**: Logs `SOCKET_TIMEOUT` and throws `SearchExecutionUnavailableException` (HTTP `503`).
- **`OpenSearchException`**: Logs `OPENSEARCH_ENGINE_ERROR` and throws `SearchExecutionUnavailableException` (HTTP `503`).
- **`IOException`**: Logs `TRANSPORT_IO_ERROR` and throws `SearchExecutionUnavailableException` (HTTP `503`).
- **Retired/Failed Index Family**: `SearchIndexAliasResolver` throws `SearchExecutionUnavailableException` (HTTP `503`).
- **Missing Role or Tenant Context**: Throws `AccessDeniedException` (HTTP `403 Forbidden`).

