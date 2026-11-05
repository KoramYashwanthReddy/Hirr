# Hirr Unified Search Platform (HUSP) — Module 50: Deployment Architecture

## 1. Actual Deployment Topology

HirrApp employs a hybrid architectural topology consisting of a transitional core kernel (`hyrrapp-core-backend`), edge routing gateway (`hyrrapp-gateway`), and specialized independently deployable Spring Boot 4.x microservices, of which **`hyrrapp-search-service`** is the dedicated search platform service.

```mermaid
flowchart TD
    subgraph ClientLayer["Client & Ingress Layer"]
        Browser["Web Client (Port 3000)"]
        Mobile["Mobile / External Client"]
        Gateway["HirrApp Edge Gateway (Port 8080)"]
    end

    subgraph SearchMicroservice["HUSP Search Microservice (Port 8088)"]
        AppJar["hyrrapp-search-service-0.0.1-SNAPSHOT.jar"]
        HealthEndpoint["/actuator/health (Liveness/Readiness)"]
        ReleaseGate["/api/v1/search/admin/governance/release-gate"]
        SearchApis["/api/v1/search/**"]
    end

    subgraph InfrastructureLayer["Infrastructure & Backing Services"]
        Postgres[(PostgreSQL: 5432 - Authoritative)]
        OpenSearch[(OpenSearch 2.13: 9200 - Derived Index)]
        Redis[(Redis 7: 6379 - Ephemeral Cache)]
        Kafka[[Kafka: 9092 - CDC Event Backbone]]
    end

    Browser --> Gateway
    Mobile --> Gateway
    Gateway -->|/api/v1/search/**| SearchApis

    SearchApis --> Postgres
    SearchApis --> OpenSearch
    SearchApis --> Redis
    Kafka --> SearchMicroservice
```

---

## 2. Deployment Unit Specification

| Property | Value |
|---|---|
| **Service Name** | `hyrrapp-search-service` |
| **Artifact Format** | Executable Uber-JAR (`target/hyrrapp-search-service-0.0.1-SNAPSHOT.jar`) |
| **Packaging Plugin** | `spring-boot-maven-plugin` (main class: `com.hyrrapp.search.SearchServiceApplication`) |
| **Base Docker Image** | `eclipse-temurin:21-jre-alpine` |
| **Container User** | Non-root UID `10001:10001` (`hyrrapp:hyrrapp`) |
| **Exposed Port** | `8088` (configurable via `SERVER_PORT` / `SEARCH_SERVICE_PORT`) |
| **JVM Memory Ergonomics** | `-XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError` |
| **Liveness Probe** | `wget --quiet --spider http://localhost:8088/actuator/health/liveness` |
| **Readiness Probe** | `wget --quiet --spider http://localhost:8088/actuator/health/readiness` |

---

## 3. Backing Service Dependencies

1. **PostgreSQL (Authoritative Master)**:
   - Mandatory startup requirement.
   - Houses projection tables (`search_job_projections`, `search_company_projections`, `search_candidate_projections`, `search_recent_history`, `search_tombstones`).
2. **OpenSearch 2.13 Cluster (Derived Index)**:
   - Auxiliary search engine.
   - Enabled via `OPENSEARCH_ENABLED=true` and `OPENSEARCH_HOSTS=http://opensearch-services:9200`.
   - If disabled (`OPENSEARCH_ENABLED=false`), service gracefully switches to `LocalProjectionSearchEngine` fallback without failing liveness.
3. **Redis Cluster (Ephemeral Cache)**:
   - Backs L2 search result, facet, and autocomplete cache.
   - Transient failure or timeout falls back to direct query retrieval without returning 500 errors to clients.
4. **Kafka Cluster (CDC Event Transport)**:
   - Ingestion consumer processes topics: `hyrrapp.search.cdc.jobs`, `hyrrapp.search.cdc.companies`, `hyrrapp.search.cdc.candidates`, `hyrrapp.search.cdc.documents`.
   - Dead-letter topic: `hyrrapp.search.cdc.dlt`.

