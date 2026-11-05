# Hirr Unified Search Platform (HUSP) — Module 49: Integration Dependency Map

## 1. System Integration Architecture

Module 49 integrates all core HUSP subsystems across data ingestion, index synchronization, query execution, caching, authorization, resilience, and frontend interaction.

```mermaid
flowchart TD
    subgraph Clients
        WebBrowser["Browser Client (frontend/app/user/search)"]
        MobileApp["Mobile / API Client"]
    end

    subgraph SecurityBoundary["Security & Ingress Layer"]
        JwtFilter["JwtAuthenticationFilter"]
        SearchAuth["SearchAuthorizationService"]
        ReqValidator["UnifiedSearchRequestValidator"]
    end

    subgraph ControllerLayer["REST Controllers"]
        GSC["GlobalSearchController (/api/v1/search)"]
        SAC["SearchAutocompleteController (/api/v1/search/autocomplete)"]
        PAC["SearchPlatformAdminController (/api/v1/search/admin)"]
    end

    subgraph ResilientExecution["Execution & Resilience Subsystem"]
        CB["SearchCircuitBreaker"]
        Retry["SearchRetryExecutor"]
        Bulkhead["SearchBulkhead"]
        Metrics["SearchOperationMetrics"]
    end

    subgraph CachingLayer["Dual-Tier Caching Subsystem"]
        KeyBuilder["SearchCacheKeyBuilder"]
        DualTierMgr["DualTierSearchCacheManager"]
        L1Caffeine["L1 Caffeine In-Memory Cache"]
        L2Redis["L2 Redis Cluster Cache"]
    end

    subgraph CoreSearchEngine["Core Retrieval & Ranking"]
        Retriever["OpenSearchMultiFieldRetrievalEngine"]
        Ranker["CrossDomainResultProcessor"]
        JobRanker["JobRelevanceRankingStrategy"]
        CompRanker["CompanyRelevanceRankingStrategy"]
        CandRanker["CandidateRelevanceRankingStrategy"]
        DocRanker["DocumentRelevanceRankingStrategy"]
    end

    subgraph StorageAndEventing["Storage, Storage Outbox & CDC"]
        Postgres[(PostgreSQL Master DB)]
        OutboxTable[(search_outbox_events)]
        KafkaEngine[[Kafka Event Backbone]]
        Worker["SearchIngestionWorker"]
        TombstoneRepo["SearchTombstoneRepository"]
        OpenSearchNode[(OpenSearch 2.x Cluster)]
    end

    WebBrowser --> JwtFilter
    MobileApp --> JwtFilter
    JwtFilter --> SearchAuth
    SearchAuth --> ReqValidator
    ReqValidator --> GSC
    ReqValidator --> SAC
    ReqValidator --> PAC

    GSC --> CachingLayer
    CachingLayer --> DualTierMgr
    DualTierMgr --> L1Caffeine
    DualTierMgr --> L2Redis

    GSC --> ResilientExecution
    ResilientExecution --> CB
    CB --> Retry
    Retry --> Bulkhead
    Bulkhead --> CoreSearchEngine

    CoreSearchEngine --> Retriever
    Retriever --> OpenSearchNode
    CoreSearchEngine --> Ranker
    Ranker --> JobRanker
    Ranker --> CompRanker
    Ranker --> CandRanker
    Ranker --> DocRanker

    Postgres --> OutboxTable
    OutboxTable --> KafkaEngine
    KafkaEngine --> Worker
    Worker --> TombstoneRepo
    Worker --> OpenSearchNode
```

---

## 2. Component Dependency Specification

| Component | Upstream Dependencies | Downstream Dependencies | Failure & Fallback Behavior |
|---|---|---|---|
| `GlobalSearchController` | Security Context, `JwtAuthenticationFilter` | `UnifiedSearchRequestValidator`, `SearchExecutionPort`, `SearchCacheService` | Returns HTTP 400 on malformed input, HTTP 401/403 on authorization failure. |
| `UnifiedSearchRequestValidator` | `SearchPrincipal`, `SearchAuthorizationService` | Canonical Field Allowlists | Throws `ValidationException` / `AccessDeniedException` if unauthorized fields or domains requested. |
| `DualTierSearchCacheManager` | `SearchCacheKeyBuilder`, `RedisConnectionFactory` | L1 Caffeine, L2 Redis | Cache miss or Redis timeout fails gracefully to direct retrieval without blocking the caller. |
| `SearchCircuitBreaker` | `SearchResilienceProperties` | OpenSearch MultiField Query Engine | Trips OPEN on 50% error rate; fast-fails with `CircuitBreakerOpenException` or falls back to partial results. |
| `SearchIngestionWorker` | Kafka Consumer, `SearchOutboxEvent` | `SearchTombstoneRepository`, `OpenSearchClient` | Drops stale/tombstoned events (`SUCCESS_SKIPPED_DUPLICATE`); retries transient network errors with exponential backoff. |
| `CrossDomainResultProcessor` | Domain Ranking Strategies (`JOB`, `COMPANY`, `CANDIDATE`, `DOCUMENT`) | Unified Search Response Formatter | Normalizes scores across heterogeneous index schemas; deduplicates identical entities. |

