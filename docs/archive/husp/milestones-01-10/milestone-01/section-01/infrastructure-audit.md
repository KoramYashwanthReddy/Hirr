# Hirr Unified Search Platform (HUSP) — Module 01: Infrastructure Audit

## 1. Audit Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 01: Search Platform Repository Audit and Architecture Discovery
* **Status**: Complete & Verified
* **Target Path**: `docs/husp/module-01/MODULE_01_INFRASTRUCTURE_AUDIT.md`

---

## 2. Infrastructure Inventory & Topology Overview

The technical audit evaluated all operational, deployment, and external service infrastructure defined across the repository:

```
+----------------------------------------------------------------------------------------------------+
|                                      APPLICATION RUNTIMES                                          |
|  - Core Monolith (Port 8080 or 8081)           - Search Microservice (Port 8088)                  |
|  - Edge Gateway (Port 8080)                    - Frontend Nginx Proxy (Port 3000)                  |
+----------------------------------------------------------------------------------------------------+
             |                                 |                                 |
             v                                 v                                 v
+------------------------+       +------------------------+       +------------------------+
|      POSTGRESQL 16     |       |        REDIS 7         |       |      APACHE KAFKA      |
|  - Port 5432 (Mono)    |       |  - Port 6379 (Mono)    |       |  - KRaft Broker        |
|  - Port 5433 (Services)|       |  - Port 6380 (Services)|       |  - Port 9094           |
|  - Master OLTP Data    |       |  - LRU 256MB Caching   |       |  - cp-kafka:7.6.0      |
+------------------------+       +------------------------+       +------------------------+
             |                                                                   |
             +------------------------------+------------------------------------+
                                            |
                                            v (PROPOSED FOR HUSP)
                                 +------------------------+
                                 |     OPENSEARCH 2.x     |
                                 |  - Port 9200 (REST)    |
                                 |  - Port 9600 (Perf)    |
                                 |  - Full-Text & Facets  |
                                 +------------------------+
```

---

## 3. PostgreSQL Database Infrastructure

* **Container Image**: `postgres:16-alpine`.
* **Port Bindings**:
  - `docker-compose.yml`: `127.0.0.1:5432:5432` (database: `hyrrapp`).
  - `docker-compose.microservices.yml`: `127.0.0.1:5433:5432` (database: `hyrrapp_services`, preventing host port 5432 collisions).
* **Storage**: Named Docker volumes (`hyrrapp_postgres_data`, `hyrrapp_services_pgdata`).
* **Connection Pooling**:
  - HikariCP pool size: `maximum-pool-size: 20`, `minimum-idle: 5`.
  - Connection timeout: 30,000ms.
  - Idle timeout: 300,000ms.
  - Max lifetime: 1,800,000ms.
* **Health Checks**: `pg_isready -U postgres -d <dbname>` with 10s interval, 5s timeout, 5 retries.
* **Assessment for Search**: PostgreSQL is robust for transactional operations, but saturated by complex wildcard queries (`ILIKE '%term%'`) and heavy facet aggregations. It must be relieved of search traffic by offloading full-text queries to OpenSearch.

---

## 4. Redis Caching & In-Memory Infrastructure

* **Container Image**: `redis:7-alpine`.
* **Port Bindings**:
  - `docker-compose.yml`: `127.0.0.1:6379:6379`.
  - `docker-compose.microservices.yml`: `127.0.0.1:6380:6379`.
* **Resource Configuration**:
  - Maximum Memory: `256mb`.
  - Eviction Policy: `volatile-lru` (removes least-recently used keys with an explicit TTL).
  - Persistence: Append-Only File (`--appendonly yes`) backed by Docker volume (`hyrrapp_redis_data`).
* **Client Pooling (Lettuce)**:
  - Max active: 16, Max idle: 8, Min idle: 2, Max wait: 2,000ms.
  - Connect timeout: 2,000ms.
* **Current Application Usage**:
  - Key prefix: `hirr:cache:`.
  - Default cache status: `${CACHE_TYPE:none}` with graceful fallback to in-memory maps (`fallback-to-memory: true`).
  - Verified TTLs:
    - `dashboard`: 120 seconds
    - `job`: 300 seconds
    - `candidate`: 180 seconds
    - `availability`: 120 seconds
    - `otp`: 300 seconds
    - `rate-limit`: 60 seconds
* **Assessment for Search**: Redis is ideally suited for caching frequent search queries, autocomplete suggestion dictionaries, and aggregated facet counts (e.g. 60-120s TTL) in Phase 7.

---

## 5. Apache Kafka & Event Infrastructure

* **Container Image**: `confluentinc/cp-kafka:7.6.0`.
* **Mode**: KRaft (Kafka Raft Metadata mode — no ZooKeeper dependency).
* **Port Bindings**:
  - Internal: `kafka-services:9092`.
  - External Host: `127.0.0.1:9094`.
* **Configuration**:
  - Single-node broker/controller (`KAFKA_PROCESS_ROLES: 'broker,controller'`).
  - Cluster ID: `MkU3OEVBNTcwNTJENDM2Qk`.
  - Offsets replication factor: 1.
* **Existing Event Catalog (`docs/architecture/module-09-event-catalog.md`)**:
  - Defines schemas for `job-posting-events`, `company-profile-events`, `candidate-profile-events`, `application-lifecycle-events`.
* **Verified Gap in Search**:
  - `hyrrapp-search-service` does NOT declare Kafka dependencies in its `pom.xml`.
  - No `@KafkaListener` annotations exist in the search codebase.
  - Event ingestion is currently performed via synchronous HTTP calls to `/internal/v1/search/events`.
  - Wiring Kafka consumer groups for search indexing is a hard prerequisite for Phase 2.

---

## 6. OpenSearch & Search Engine Infrastructure Status

* **Current Status**: **ABSENT**
  - No OpenSearch container exists in `docker-compose.yml` or `docker-compose.microservices.yml`.
  - No OpenSearch dependencies exist in root `pom.xml` or `services/pom.xml`.
* **Existing Search Service Prototype**:
  - Contains an `ElasticsearchSearchEngine.java` stub configured via properties:
    ```yaml
    hyrrapp:
      search:
        elasticsearch:
          enabled: false
          hosts: http://localhost:9200
          connection-timeout-ms: 3000
          socket-timeout-ms: 5000
    ```
  - Disables itself by default, routing all queries to `LocalProjectionSearchEngine`.
* **HUSP Target Specification (Phase 1, Module 02)**:
  - Engine: **OpenSearch 2.13+**.
  - Local Dev Container: Single-node OpenSearch container on port 9200 with security plugin disabled for local testing (`DISABLE_SECURITY_PLUGIN=true`).
  - Dashboards: OpenSearch Dashboards on port 5601 for index inspection and query debugging.
  - Production Cluster: 3-node master/data cluster with TLS enabled and index lifecycle management (ILM).

---

## 7. Containerization & Deployment Workflows

1. **Monolith Dockerfile**:
   - Multi-stage build (`eclipse-temurin:21-jdk-alpine` -> `eclipse-temurin:21-jre-alpine`).
   - Copies frontend into `/app/static`.
   - Runs as non-root user `appuser`.
   - Healthcheck: Probes `http://localhost:8080/actuator/health/readiness`.
2. **Frontend Container (`frontend/Dockerfile`)**:
   - Alpine Nginx base image.
   - Proxies `/api/` traffic to `hyrrapp-gateway:8080`.
   - Exposes `/healthz` on port 80.
3. **CI/CD Pipelines (`.github/workflows/`)**:
   - `build-and-test.yml`: Runs Maven test compilation, unit test suites, and integration tests on push/PR.
   - `microservices-ci.yml`: Builds and verifies the microservices reactor submodules.
   - `security-analysis.yml`: Runs Trivy container scans and dependency-check analysis.
4. **Backup & Recovery Scripts (`scripts/`)**:
   - `scripts/backup/`: PostgreSQL pg_dump and Redis snapshot scripts.
   - `scripts/recovery/`: Point-in-time recovery and database restore procedures.

---

## 8. Observability & Monitoring Infrastructure

* **Spring Boot Actuator**: Exposed endpoints include `/actuator/health`, `/actuator/info`, `/actuator/metrics`, `/actuator/prometheus`.
* **Health & Readiness Probes**:
  - Liveness: `livenessState`.
  - Readiness: `readinessState`, `db` (PostgreSQL), `redis`.
* **Distributed Tracing & Correlation**:
  - `CorrelationFilter` binds W3C standard `traceparent` and `X-Correlation-ID` to Logback MDC.
  - Outbound calls propagate tracing headers across service boundaries.
* **Logging Redaction**:
  - `SafeHttpLoggingFilter` intercepts HTTP exchanges and redacts passwords, tokens, Authorization headers, and credit card / CVV data before logging.
* **Alert Rules**:
  - Production Prometheus alert definitions present in `src/main/resources/prometheus-alerts-slo.yml`, `prometheus-alerts-billing.yml`.
  - HUSP will introduce search-specific SLO alerts (search query p99 latency > 200ms, indexing lag > 5s) in Phase 9.

