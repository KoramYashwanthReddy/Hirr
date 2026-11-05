# Module 65 — Performance and Reliability Review

## 1. Algorithmic Complexity & Guardrails
- **Compile-time Depth Limit**: Nesting depth is capped at 5 levels. Depth computation is $O(N)$ with respect to group nodes.
- **Rule Count Limit**: Total rules are capped at 32 across the entire expression tree.
- **Memory Footprint**: Compilation produces immutable string tokens with zero heap allocations for large AST caches.

## 2. OpenSearch Execution Performance
- Compiled boolean clauses leverage OpenSearch `filter` context rather than `query` scoring context where applicable, enabling native Bitset caching in OpenSearch.
- Facet calculations reuse existing terms aggregations without computing redundant post-filters.

## 3. Resilience & Failure Isolation
- Malformed inputs, missing values, or unparseable tokens produce clean `400 Bad Request` responses before touching the search cluster.
- OpenSearch network timeouts or failures degrade gracefully through the established search resilience layer.

