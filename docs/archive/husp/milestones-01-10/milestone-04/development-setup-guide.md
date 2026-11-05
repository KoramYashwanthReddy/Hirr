# MODULE 04: REPRODUCIBLE DEVELOPMENT SETUP GUIDE

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 04 — Search Development Environment and Dependency Validation  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Fast-Path: Zero-Dependency Developer Setup

Developers can immediately build, run, and test HUSP without installing Docker or external database clusters:

```powershell
# 1. Clone the repository and navigate to root
cd D:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend

# 2. Verify Java 21 LTS is available
java -version

# 3. Run all search service unit and integration tests (in-memory H2 + LocalProjectionSearchEngine)
.\mvnw.cmd test -f services\hyrrapp-search-service\pom.xml

# 4. Run the Search Microservice on port 8088
.\mvnw.cmd spring-boot:run -f services\hyrrapp-search-service\pom.xml

# 5. Verify service health via Actuator
curl -s http://localhost:8088/actuator/health
```

---

## 2. Full Containerized Setup (When Docker is Available)

When Docker Desktop is installed:

```powershell
# 1. Launch infrastructure containers
docker compose -f docker-compose.microservices.yml up -d postgres-services redis-services kafka-services opensearch-services

# 2. Verify OpenSearch cluster health
curl -s http://localhost:9200/_cluster/health

# 3. Launch the HUSP Search Service container
docker compose -f docker-compose.microservices.yml up -d hyrrapp-search-service

# 4. Tail search logs
docker compose -f docker-compose.microservices.yml logs -f hyrrapp-search-service
```

---

## 3. Safe Shutdown & Local Cleanup

```powershell
# Stop running spring-boot process
Ctrl + C

# When using containers, stop without deleting volumes
docker compose -f docker-compose.microservices.yml down

# When complete clean slate is required (destroys local test indices)
docker compose -f docker-compose.microservices.yml down -v
```

