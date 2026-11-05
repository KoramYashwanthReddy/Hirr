# Hirr Unified Search Platform (HUSP) — Module 02: Deployment Topology

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_DEPLOYMENT_TOPOLOGY.md`

---

## 2. Component Deployment Classification

Every architectural component involved in HUSP is classified into its authoritative deployment category:

| Component Name | Description | Proposed Deployment Form | Port Allocation | Network Boundary |
|---|---|---|---|---|
| **`hyrrapp-gateway`** | Edge reverse proxy, security filters, rate limiting | **Existing Application Component** | `8080` | Public Ingress / `hyrrapp-ms-net` |
| **`hyrrapp-core-backend`** | Core monolith, transactional recruitment domains | **Existing Application Component** | `8081` (Internal) | `hyrrapp-ms-net` |
| **`hyrrapp-frontend`** | Nginx container hosting static HTML5/CSS/Vanilla JS | **Existing Application Component** | `3000` (Dev) / `80` (Prod) | Public Ingress / Reverse Proxy |
| **`hyrrapp-search-service`** | Autonomous search microservice & query kernel | **Proposed Deployable Service** | `8088` | `hyrrapp-ms-net` (Private) |
| **OpenSearch Cluster** | Distributed search engine for inverted full-text indexes | **Infrastructure Dependency** | `9200` (REST), `9600` (Perf) | `hyrrapp-ms-net` (Private) |
| **Apache Kafka Broker** | Distributed event broker for domain change events | **Infrastructure Dependency** | `9094` (Host), `9092` (Net) | `hyrrapp-ms-net` (Private) |
| **PostgreSQL 16** | Master transactional relational database (OLTP) | **Infrastructure Dependency** | `5432` (Mono) / `5433` (MS) | `hyrrapp-ms-net` (Private) |
| **Redis 7** | In-memory query caching and rate limiting store | **Infrastructure Dependency** | `6379` (Mono) / `6380` (MS) | `hyrrapp-ms-net` (Private) |
| **Search Outbox Publisher** | Background daemon polling and publishing outbox events | **New Logical Component** | Embedded in Core Backend | Monolith Process Space |
| **Debezium Connect** | CDC connector streaming WAL changes to Kafka | **Deferred Capability** | `8083` (Connect) | `hyrrapp-ms-net` (Phase 2) |
| **OpenSearch Dashboards** | Web UI for cluster management and index inspection | **Deferred Capability** | `5601` | Developer Host / Staging |

---

## 3. Deployment Network Topology Diagram

```
[ CLIENT BROWSERS / INTERNET ]
               |
               | (HTTPS / Port 443 -> 8080)
               v
+-----------------------------------------------------------------------------------+
|                           EDGE INGRESS: hyrrapp-gateway                           |
|  - SSL Termination & CORS Enforcement                                             |
|  - W3C Traceparent Header Injection & Correlation Context                         |
|  - Rate Limiting Tier: 100 RPM Global, 20 RPM Talent Search                       |
|  - Route: /api/v1/search/** -> http://hyrrapp-search-service:8088                  |
|  - Route: /api/**           -> http://hyrrapp-core-backend:8081                   |
+-----------------------------------------------------------------------------------+
                               |
            +------------------+------------------+
            | (Internal HTTP)                     | (Internal HTTP)
            v                                     v
+-------------------------+         +-----------------------------------------------+
| hyrrapp-core-backend    |         | hyrrapp-search-service (Port 8088)            |
| (Port 8081)             |         |                                               |
| - Authoritative OLTP    |         |  [GlobalSearchCtrl]     [InternalSearchCtrl]  |
| - Jobs, Profiles, Orgs  |         |          |                       |            |
| - Transactional Outbox  |         |          v                       v            |
| - Outbox Event Relay    |         |  [SearchOrchestrator]   [SearchIndexingWorker]|
+-------------------------+         +-----------------------------------------------+
            |                                      |                     |
            | (SQL Transactions)                   | (Cache Lookups)     | (REST Search)
            v                                      v                     v
+-------------------------+         +--------------------+  +-----------------------+
| PostgreSQL 16 (Port 5433)|         | Redis 7 (Port 6380)|  | OpenSearch (Port 9200)|
| - Master Relational DB  |         | - LRU 256MB Cache  |  | - husp_jobs_v1        |
| - search_outbox_events  |         | - Key: husp:cache: |  | - husp_companies_v1   |
| - user_search_histories |         +--------------------+  | - husp_candidates_v1  |
+-------------------------+                                 +-----------------------+
            |                                                            ^
            | (Asynchronous Outbox Publish)                              | (Index Updates)
            v                                                            |
+------------------------------------------------------------------------+----------+
|                             APACHE KAFKA BROKER (Port 9094)                       |
|  - Topic: search-job-events                                                       |
|  - Topic: search-company-events                                                   |
|  - Topic: search-profile-events                                                   |
|  - Topic: search-dlq-events                                                       |
+-----------------------------------------------------------------------------------+
```

---

## 4. Containerization & Network Isolation Rules

1. **Docker Network Isolation**:
   - All services reside on the internal bridge network `hyrrapp-ms-net`.
   - **Port Exposure Rule**: Only `hyrrapp-gateway` (Port 8080) and `hyrrapp-frontend` (Port 3000) bind to the host public interfaces (`0.0.0.0` or `127.0.0.1`).
   - OpenSearch (Port 9200), PostgreSQL (Port 5433), Redis (Port 6380), and Kafka (Port 9094) must be strictly bound to `127.0.0.1` for local development and **never exposed to public internet ingress**.
2. **Resource Allocation Guidelines (Production Sizing Baseline)**:
   - `hyrrapp-search-service`: 2 vCPU, 2 GB RAM (JVM heap: `-Xms1g -Xmx1g`).
   - OpenSearch Node: 4 vCPU, 8 GB RAM (JVM heap: `-Xms4g -Xmx4g`, 50% system memory reserved for OS file system cache).
   - Kafka KRaft Broker: 2 vCPU, 2 GB RAM.
   - Redis 7: 1 vCPU, 512 MB RAM (`maxmemory 256mb`).
   - PostgreSQL 16: 4 vCPU, 8 GB RAM (`shared_buffers 2GB`, `work_mem 64MB`).

---

## 5. Environment Profiles & Configuration Matrix

| Configuration Property | Local Development Profile | Staging Profile | Production Profile |
|---|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `dev` | `staging` | `prod` |
| `SERVER_PORT` | `8088` | `8088` | `8088` |
| `OPENSEARCH_HOSTS` | `http://127.0.0.1:9200` | `https://opensearch-staging:9200` | `https://opensearch-cluster.internal:9200` |
| `OPENSEARCH_SECURITY_ENABLED` | `false` | `true` (TLS + Basic Auth) | `true` (mTLS + IAM/Vault Secrets) |
| `KAFKA_BOOTSTRAP_SERVERS` | `127.0.0.1:9094` | `kafka-staging:9092` | `kafka-prod-broker:9092` |
| `REDIS_HOST` / `PORT` | `127.0.0.1` / `6380` | `redis-staging` / `6379` | `redis-cluster.internal` / `6379` |
| `FALLBACK_ENGINE_ENABLED` | `true` (Seamless local testing) | `true` (Graceful degradation) | `true` (Failover protection) |

