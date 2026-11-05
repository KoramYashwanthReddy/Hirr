# Final HUSP Architecture and Component Map

## 1. System Topology & Architectural Map
The Hirr Unified Search Platform (HUSP) operates on a loosely coupled, event-driven, multi-tier architecture:

```mermaid
flowchart TD
    subgraph Clients["Presentation & API Consumers"]
        UI[HirrApp Web Frontend]
        Mobile[Mobile & External API Clients]
    end

    subgraph Gateway["Ingress & Security Boundary"]
        Ingress[API Gateway / Ingress Controller]
        SecFilter[SearchJwtAuthenticationFilter]
        Authz[DefaultSearchAuthorizationService]
    end

    subgraph AppLayer["Spring Boot 3.x Search Service"]
        SearchCtrl[Unified Search APIs / Controllers]
        QueryPlanner[DefaultSearchQueryPlanner]
        Ranker[SearchRankingEngine]
        CacheMgr[DualTierSearchCacheManager]
        IngestWorker[SearchIngestionWorker]
        ReconService[SearchReconciliationService]
        AdminCtrl[Admin Governance & Handover Controllers]
    end

    subgraph DataTier["Data & Cache Tier"]
        PG[(PostgreSQL - Authoritative SoR)]
        OS[(OpenSearch - Derived Indices)]
        Redis[(Redis - L2 Query Cache)]
        Kafka[(Kafka - CDC Event Backbone)]
    end

    UI -->|HTTPS + JWT| Ingress
    Mobile -->|HTTPS + JWT| Ingress
    Ingress --> SecFilter
    SecFilter --> SearchCtrl
    SearchCtrl --> Authz
    Authz --> QueryPlanner
    QueryPlanner --> CacheMgr
    CacheMgr -->|L1 Miss| Redis
    CacheMgr -->|L2 Miss| OS
    PG -->|Debezium CDC| Kafka
    Kafka --> IngestWorker
    IngestWorker -->|Idempotent Bulk Upsert| OS
    ReconService -->|Scheduled Drift Detection| PG
    ReconService -->|Reconciliation Replay| OS
```

## 2. Component Responsibility Matrix
| Component | Primary Responsibility | Data Classification | Failure Behavior |
| :--- | :--- | :--- | :--- |
| **PostgreSQL** | Authoritative system of record for recruitment entities. | Confidential / SoR | Hard stop on DB failure; read-only fallback mode. |
| **OpenSearch** | Full-text query execution, scoring, faceting. | Derived / Disposable | Circuit breaker trips; L1 cache fallback. |
| **Redis** | High-speed L2 cached search results. | Disposable Cache | Graceful cache bypass to OpenSearch. |
| **Kafka** | CDC event transport from database to search engine. | Transient Event Stream | Poison-pill records routed to DLT queue. |
| **Spring Boot** | REST API endpoints, security, query coordination. | Application Orchestration | Stateless pods scale horizontally behind ingress. |
| **Frontend** | Responsive UI, accessible facets, candidate discovery. | Presentation | Honest empty states; zero client-side auth. |

## 3. Architectural Invariants
1. **Unambiguous Source of Truth**: PostgreSQL is the sole authoritative database. OpenSearch is strictly a derived index.
2. **Reconstructibility**: All OpenSearch indices can be deleted and fully reconstructed from PostgreSQL via `HistoricalBackfillService`.
3. **Fail-Closed Multi-Tenancy**: Tenant identity is resolved strictly from `SearchPrincipal.companyId`. Client overrides are denied.
4. **Data Privacy**: Candidate personal contact details are redacted in public search contexts.

