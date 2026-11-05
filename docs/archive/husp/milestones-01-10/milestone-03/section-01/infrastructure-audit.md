# MODULE 03: INFRASTRUCTURE AUDIT REPORT

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Executive Summary

This audit establishes the baseline infrastructure and configuration topology across the HirrApp enterprise repository for the deployment and integration of the Hirr Unified Search Platform (HUSP). 

The infrastructure audit verified all Maven builds, container definitions, runtime environments, network bindings, database configurations, messaging brokers, and caching layers to guarantee that search platform capabilities integrate safely without disrupting existing core recruitment services or leaking secrets.

---

## 2. Infrastructure Inventory & Baseline Status

| Component | Technology & Version | Deployment Boundary | Status in Repository | Configuration Source |
| :--- | :--- | :--- | :--- | :--- |
| **Search Service** | Java 21 LTS / Spring Boot 4.1.1 | `services/hyrrapp-search-service` (Port 8088) | Active & Tested | `application.yaml` |
| **Search Cluster** | OpenSearch 2.13.0 | Container `opensearch-services` (Port 127.0.0.1:9200) | Configured in Compose | `docker-compose.microservices.yml` |
| **Search Client** | `opensearch-java:2.13.0` + `httpclient5:5.3.1` | Embedded client in Search Service | Integrated & Compiled | `services/hyrrapp-search-service/pom.xml` |
| **Primary Database** | PostgreSQL 16 Alpine | Container `postgres-services` (Port 127.0.0.1:5433) | Active | `docker-compose.microservices.yml` |
| **Message Broker** | Apache Kafka 7.6.0 (KRaft) | Container `kafka-services` (Port 127.0.0.1:9094) | Active | `docker-compose.microservices.yml` |
| **Cache Store** | Redis 7 Alpine | Container `redis-services` (Port 127.0.0.1:6380) | Active | `docker-compose.microservices.yml` |
| **API Gateway** | Spring Boot Gateway / Reverse Proxy | Container `hyrrapp-gateway` (Port 127.0.0.1:8080) | Active | `docker-compose.microservices.yml` |
| **Monolith Kernel** | Java 21 / Spring Boot 4.1.1 | Container `hyrrapp-core-backend` (Port 127.0.0.1:8081) | Active | `Dockerfile` |
| **Web Frontend** | HTML5 / CSS3 / Vanilla JavaScript | Container `hyrrapp-frontend` (Port 127.0.0.1:3000) | Active | `frontend/Dockerfile` |

---

## 3. Host Port Protection & Safety Invariant

A critical architectural constraint enforced across the entire repository is the **strict isolation of host port 5432**:
- Local developer PostgreSQL instances running natively on `localhost:5432` must never experience port collisions or schema pollution.
- The microservices PostgreSQL container exposes exclusively `127.0.0.1:5433:5432`.
- All automated integration tests run against isolated in-memory H2 databases (`jdbc:h2:mem:search_test_db;MODE=PostgreSQL`).
- `SearchServiceArchitectureTest.java` actively enforces via AST / file scanning that no source file in `services/hyrrapp-search-service/src` contains references to port 5432.

---

## 4. Container & Network Architecture

The container topology defined in `docker-compose.microservices.yml` operates on the dedicated bridge network `hyrrapp-ms-net`:
1. **Network Segregation**: Containers communicate over private DNS names (`opensearch-services`, `postgres-services`, `kafka-services`, `redis-services`, `hyrrapp-search-service`, `hyrrapp-gateway`).
2. **Loopback Binding**: All published ports are strictly bound to `127.0.0.1` (`127.0.0.1:9200:9200`, `127.0.0.1:8088:8088`, etc.), preventing accidental external network interface exposure.
3. **Volume Persistence**:
   - `hyrrapp_services_osdata` preserves OpenSearch index state across container restarts.
   - `hyrrapp_services_pgdata` preserves relational database state.
   - `hyrrapp_services_redisdata` preserves Redis cache snapshots.

---

## 5. Audit Conclusions

1. **Zero-Conflict Coexistence**: The search platform infrastructure coexists seamlessly with existing core backend services, notification services, and billing services.
2. **Graceful Degradation**: When OpenSearch containers are not present, the Search Service gracefully operates in local projection mode (`LocalProjectionSearchEngine`) using JPA repositories, ensuring developer productivity without container dependencies.

