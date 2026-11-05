# HUSP Module 81: Search Performance Profiling Architecture

## 1. Architectural Role and Overview

HUSP Module 81 introduces an enterprise-grade search performance profiling and query optimization subsystem designed to measure, diagnose, and optimize search latency across the Hirr Unified Search Platform (HUSP).

The system addresses the complete search execution lifecycle, identifying latency origin across:
* Spring Boot Web Application layer (request validation, AST parsing, serialization)
* PostgreSQL Relational Database (SQL execution, query plans, index scanning, batch fetching)
* OpenSearch Inverted Index / Cluster (distributed query phase, fetch phase, term frequencies)
* Redis Distributed Cache (query caching, facet caching, cache hit/miss overhead)
* Relevance Ranking & Scoring (multi-factor computation, personalization, tie-breaking)
* Entity Enrichment (candidate profile, skills, privacy preferences, company active jobs)

```
[ HTTP Client / UI ]
        |
        v
[ CandidateSearchController / UnifiedSearchController ]
        |
        v
[ SearchPerformanceProfiler (NanoTime Monotonic Measurement) ]
        |
        +---> Request Validation & Complexity Check
        |
        +---> Redis Cache Evaluation
        |
        +---> OpenSearch / PostgreSQL Primary Query
        |
        +---> Batch Entity Enrichment (N+1 Eliminated)
        |
        +---> Ranking & Explainability Scoring
        |
        +---> Profile Ring Buffer (Bounded 500) & Slow Query Ring Buffer (Bounded 100)
        |
        v
[ Response Envelope + W3C Server-Timing Header ]
```

## 2. Core Architectural Invariants

1. **Zero External Dependency Overhead**: The profiling engine uses native Java 21 `System.nanoTime()` monotonic measurement, bounded in-memory concurrent ring buffers (`ConcurrentLinkedDeque`), and atomic counters without introducing additional agent daemon overhead or external APM dependencies.
2. **Cardinality and PII Protection**: Search queries stored in the profiler ring buffers are sanitized via strict regex guards to redact email addresses, phone numbers, auth tokens, and session identifiers. Query fingerprints are hashed or normalized to preserve bounded cardinality.
3. **W3C Server-Timing Standard**: Every profiled search response delivers standard `Server-Timing` headers (e.g. `Server-Timing: db;dur=18.4, rank;dur=4.2, enrich;dur=6.1, total;dur=31.2`), granting transparent latency visibility directly to developer consoles and synthetic monitors.
4. **Configurable Sampling & Safeguards**: Profiling is controllable at runtime with dynamic sampling rates, configurable slow-query thresholds, and maximum AST depth safeguards.

