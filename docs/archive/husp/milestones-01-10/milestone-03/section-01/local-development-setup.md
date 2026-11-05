# MODULE 03: LOCAL DEVELOPMENT SETUP GUIDE

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Prerequisites

To develop, run, and test HUSP locally, ensure the following tools are installed:
- **Java Development Kit**: OpenJDK 21 LTS (`java -version` returns Java 21).
- **Maven**: Version 3.8+ or use the bundled Maven Wrapper (`.\mvnw.cmd` on Windows / `./mvnw` on Linux/macOS).
- **Docker & Docker Compose**: Docker Desktop 4.x+ supporting Compose v2.

---

## 2. Fast-Path: Zero-Dependency Developer Mode

The fastest way to run and develop HUSP is using the **built-in zero-dependency mode**:
```powershell
# Run all search service tests using in-memory H2 database and local projection engine
.\mvnw.cmd test -f services\hyrrapp-search-service\pom.xml

# Run the search service application locally on port 8088
.\mvnw.cmd spring-boot:run -f services\hyrrapp-search-service\pom.xml
```

In this mode:
- No Docker containers are required.
- No OpenSearch cluster is required (`hyrrapp.search.opensearch.enabled=false`).
- Relational projection storage runs against embedded H2 in PostgreSQL mode.
- Search queries execute via `LocalProjectionSearchEngine`.
- Startup time is < 5 seconds.

---

## 3. Full-Stack Microservices Docker Compose Environment

To run the complete HirrApp microservices ecosystem with OpenSearch, Kafka, Redis, and PostgreSQL:

```powershell
# 1. Start core infrastructure containers
docker compose -f docker-compose.microservices.yml up -d postgres-services redis-services kafka-services opensearch-services

# 2. Verify all infrastructure services are healthy
docker compose -f docker-compose.microservices.yml ps

# 3. Check OpenSearch cluster health
curl -s http://localhost:9200/_cluster/health

# 4. Start search service with full OpenSearch integration enabled
docker compose -f docker-compose.microservices.yml up -d hyrrapp-search-service

# 5. Tail search service logs
docker compose -f docker-compose.microservices.yml logs -f hyrrapp-search-service
```

---

## 4. Local Port Assignment Cheat-Sheet

| Service | Internal Port | Local Published Port | Notes |
| :--- | :--- | :--- | :--- |
| **API Gateway** | 8080 | `127.0.0.1:8080` | Public entrance |
| **Core Monolith** | 8081 | `127.0.0.1:8081` | Core recruitment APIs |
| **Notification Service** | 8082 | `127.0.0.1:8082` | Webhooks & email |
| **Billing Service** | 8083 | `127.0.0.1:8083` | Subscriptions |
| **Search Service** | 8088 | `127.0.0.1:8088` | HUSP microservice |
| **Frontend UI** | 80 | `127.0.0.1:3000` | Vanilla JS / Static assets |
| **PostgreSQL** | 5432 | `127.0.0.1:5433` | Host 5432 strictly protected |
| **Redis** | 6379 | `127.0.0.1:6380` | Host 6379 strictly protected |
| **OpenSearch** | 9200 | `127.0.0.1:9200` | Cluster REST API |
| **Kafka (Broker)** | 9092 / 9094 | `127.0.0.1:9094` | Host 9092 protected |

