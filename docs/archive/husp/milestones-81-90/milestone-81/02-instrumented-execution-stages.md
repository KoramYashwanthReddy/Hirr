# HUSP Module 81: Instrumented Search Execution Stages

## 1. Complete Execution Stage Lifecycle

Module 81 instruments every discrete phase of a recruitment search execution via the `SearchExecutionStage` enumeration:

| Execution Stage | Description | Target Latency (p95) | Dependency Mapping |
| :--- | :--- | :--- | :--- |
| `REQUEST_VALIDATION` | Validates query parameters, pagination boundaries, and tenant scope | < 1 ms | `applicationMs` |
| `QUERY_PARSING` | Tokenizes query text, evaluates Boolean AST depth, counts terms and wildcards | < 2 ms | `applicationMs` |
| `CACHE_LOOKUP` | Probes Redis distributed cache for pre-computed result sets or facets | < 3 ms | `redisMs` |
| `OPENSEARCH_QUERY` | Executes distributed OpenSearch search phase and score collection | < 35 ms | `openSearchMs` |
| `DATABASE_QUERY` | Fallback or primary PostgreSQL SQL query execution | < 25 ms | `databaseMs` |
| `RESULT_ENRICHMENT` | Batch loads candidate profiles, privacy records, skills, and active jobs | < 15 ms | `enrichmentMs` |
| `RANKING_AND_SCORING` | Evaluates multi-factor ranking, job-match scores, and personalization weights | < 10 ms | `rankingMs` |
| `EXPLANATION_GENERATION` | Formulates ranking score factor breakdowns and decision provenance | < 5 ms | `rankingMs` |
| `SERIALIZATION` | Formats response DTOs and serializes JSON payload | < 3 ms | `applicationMs` |

## 2. Profiling Context and Stage Recording

The `SearchPerformanceProfiler.ProfileContext` provides a lightweight, thread-safe execution tracker passed across search service components:

```java
SearchPerformanceProfiler.ProfileContext ctx = profiler.startProfile("PEOPLE", queryFingerprint, correlationId);
long t0 = System.nanoTime();
// ... execute database query ...
profiler.recordStage(ctx, SearchExecutionStage.DATABASE_QUERY, System.nanoTime() - t0, "Batch candidate fetch");
```

Upon completion, `profiler.completeProfile(ctx, totalResults, findings)` aggregates stage timings, categorizes dependency latencies, verifies slow query thresholds, and computes the W3C `Server-Timing` header.

