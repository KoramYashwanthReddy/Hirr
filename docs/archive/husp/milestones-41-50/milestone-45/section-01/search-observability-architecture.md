# Module 45 — Search Observability and Operational Monitoring Architecture

## 1. Architectural Overview

The Hirr Unified Search Platform (HUSP) observability architecture establishes an enterprise-grade telemetry, metrics, structured logging, and dependency health tracking framework for high-throughput recruitment search operations.

```mermaid
flowchart TD
    Client["Client / Frontend"] -->|HTTP Request with W3C Trace / X-Correlation-ID| Gateway["API Gateway / Security Filter"]
    Gateway --> Tracing["CorrelationAndTraceFilter (MDC Injection)"]
    Tracing --> Controller["GlobalSearchController"]
    
    subgraph Instrumentation Boundary
        Controller -->|Record Requests & Timers| Metrics["SearchOperationMetrics (Micrometer & Local)"]
        Controller --> Cache["DualTierSearchCacheManager"]
        Cache -->|Record Hits / Misses / Fallbacks| Metrics
        Controller --> Engine["OpenSearchMultiFieldRetrievalEngine"]
        Engine -->|Record Engine Timers & Errors| Metrics
        Controller --> Deletion["DefaultSearchDataDeletionService"]
        Deletion -->|Record Purge & Erasure Timers| Metrics
    end

    subgraph Health & Diagnostics
        PlatformHealth["SearchPlatformHealthIndicator"] --> OSHealth["OpenSearchHealthIndicator"]
        PlatformHealth --> CacheHealth["SearchCacheHealthIndicator"]
        PlatformHealth --> IngestionHealth["SearchIngestionHealthIndicator"]
        PlatformHealth --> Projections["Database Projection Count"]
    end

    subgraph Administration & Telemetry Export
        AdminController["SearchObservabilityAdminController"] --> Metrics
        AdminController --> PlatformHealth
        Metrics --> Prometheus["Prometheus / Actuator Endpoint (/actuator/metrics)"]
        AdminController --> AdminUI["Admin Telemetry Dashboard (/api/v1/search/admin/observability)"]
    end
```

## 2. Core Architectural Pillars

### 2.1 Low-Cardinality Metric Design
Metric series explosions represent one of the most common failure modes in distributed search systems. To guarantee complete metric safety:
- **Zero Query String Tagging**: Raw query inputs, candidate search terms, location strings, and filter values are strictly prohibited from appearing in metric tags.
- **Zero Identity Tagging**: Tenant IDs, user IDs, candidate IDs, company IDs, email addresses, and session tokens are strictly omitted from Micrometer tags.
- **Bounded Domain Dimensions**: The `domain` dimension is strictly restricted to approved canonical categories: `job`, `jobs`, `company`, `companies`, `candidate`, `candidates`, `document`, `documents`, `content`, `recruitment_content`, `facet`, `facets`, `suggestion`, `suggestions`, `autocomplete`, `typeahead`, `recent`, `popular`, `query_suggestions`, `unified`, `admin`, `history`, `all`. Unrecognized values default safely to `all`.
- **Bounded Outcome Statuses**: The `status` tag is bounded to `success`, `empty`, `validation_error`, `auth_error`, `error`.
- **Bounded Authorization Tiers**: The `auth_tier` dimension is restricted to `public`, `candidate`, `user`, `recruiter`, `admin`, `internal`, `unknown`.

### 2.2 Dual Telemetry System (Micrometer + In-Memory Fallback)
`SearchOperationMetrics` maintains both standard Micrometer metric registrations (exportable via Prometheus, Datadog, CloudWatch, or OpenTelemetry) and an internal, thread-safe, lock-free `ConcurrentHashMap` of atomic counters.
- **Micrometer Registry**: Enables external time-series monitoring, alerts, percentile calculations, and histogram buckets.
- **In-Memory Fallback**: Ensures local unit tests, hermetic test environments, and admin telemetry endpoints function reliably even when external metric collectors or registry agents are inactive or unavailable.

### 2.3 Resilient Health Degradation
The health reporting architecture adheres strictly to HUSP's high-availability contract:
- If OpenSearch is disconnected, search gracefully falls back to local database projections.
- If Redis is unreachable, caching gracefully falls back to the local L1 memory tier.
- Health indicators report `status="DEGRADED"` or `status="LOCAL_FALLBACK"` while remaining `Status.UP` for the application, preventing orchestrators (e.g. Kubernetes, Docker Swarm) from terminating healthy instances that are successfully serving traffic via fallback paths.

### 2.4 Correlation and MDC Propagation
Every search execution is correlated end-to-end:
1. `CorrelationAndTraceFilter` reads `traceparent` (W3C standard) or `X-Correlation-ID`.
2. The correlation token is stored in thread-local storage (`CorrelationContext`) and populated in SLF4J MDC (`correlationId`, `traceId`, `requestId`).
3. Outbound logs automatically include correlation tokens without requiring manual string formatting.
4. All search error and slow-query log entries include the correlation identifier for cross-service log aggregation.

