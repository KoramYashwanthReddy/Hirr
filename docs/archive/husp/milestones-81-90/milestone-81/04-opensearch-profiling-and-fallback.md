# HUSP Module 81: OpenSearch Profiling and Fallback Strategy

## 1. OpenSearch Profiling Integration

Module 81 measures OpenSearch cluster query performance using discrete stage timings:
1. **Query Phase**: Shard-level Lucene search, Boolean scoring, term frequency analysis.
2. **Fetch Phase**: Document retrieval, source field parsing, snippet highlighting extraction.
3. **Network Round-Trip**: HTTP REST client serialization and deserialization overhead.

## 2. Dynamic Fallback Mechanism

When OpenSearch connectivity degrades or cluster circuit breakers trigger:
* The system records an `OPENSEARCH_QUERY` fallback event.
* Profiler immediately flags the search profile as operating in fallback mode.
* Search queries cleanly route to PostgreSQL full-text search (`to_tsvector` / `websearch_to_tsquery`) or indexed relational scans.
* Latency impact is tracked: PostgreSQL fallback queries typically require higher database query time (`databaseMs`) compared to OpenSearch inverted index operations.

## 3. Shard & Replica Performance Guidelines

* **Target Shard Sizing**: 10GB - 30GB per shard for recruitment index families (`hyrr_jobs`, `hyrr_candidates`).
* **Routing Keys**: Tenant-aware routing keys avoid cluster-wide fan-out for enterprise recruiters searching within specific customer domains.
* **Warmers and Prefetching**: Frequently queried filter sets (e.g. `status:ACTIVE`, `remoteType:HYBRID`) utilize filter caching within OpenSearch to maintain p95 query times under 25ms.

