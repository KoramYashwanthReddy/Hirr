# MODULE 04: DEVELOPMENT ENVIRONMENT AUDIT REPORT

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 04 — Search Development Environment and Dependency Validation  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Executive Summary

This report documents the exhaustive audit of the actual local development environment, toolchains, runtime versions, process listeners, and execution constraints for the Hirr Unified Search Platform (HUSP). 

Every finding is substantiated by direct system execution evidence collected on the host environment:
- **Java Runtime**: Oracle JDK 21.0.12 LTS verified.
- **Maven Toolchain**: Apache Maven 3.9.16 via Maven Wrapper (`.\mvnw.cmd`) verified.
- **Container Tooling**: Docker CLI is not installed on the host PATH. Zero-dependency in-memory/local projection mode is required for local developer execution without containers.
- **Port Conflict Discovery**: Host port `5432` is actively in use by a host PostgreSQL process (PID 8088), validating the critical architecture decision in Module 03 that HUSP containerized services must never bind to host port 5432 (mapped to 5433). Host port `8080` is in use by a running Java process (PID 66856).

---

## 2. Empirical Toolchain Inventory

| Tool / Runtime | Command Executed | Actual Version Output | Status |
| :--- | :--- | :--- | :--- |
| **Java Runtime (Terminal)** | `java -version` | `java version "21.0.12" 2026-07-21 LTS` (Java HotSpot 64-Bit Server VM build 21.0.12+7-LTS-205) | **VERIFIED** |
| **Maven Toolchain (Wrapper)** | `.\mvnw.cmd -version` | `Apache Maven 3.9.16` / Java 21.0.12 runtime at `C:\Program Files\Java\jdk-21.0.12` | **VERIFIED** |
| **Docker Engine & CLI** | `docker --version` | `The term 'docker' is not recognized as the name of a cmdlet` | **NOT INSTALLED** |
| **Docker Compose** | `docker compose version` | `The term 'docker' is not recognized` | **NOT INSTALLED** |
| **Operating System** | `[System.Environment]::OSVersion` | Windows 11 (10.0.26100, amd64) | **VERIFIED** |
| **Active Branch** | `git status` | `main` branch with clean working directory for HUSP modules | **VERIFIED** |

---

## 3. Host Port Listener Audit (`Get-NetTCPConnection`)

A diagnostic port audit of relevant recruitment and search infrastructure ports revealed the following active listeners on the host:

```text
LocalAddress LocalPort  State   OwningProcess  Process Name
------------ ---------  -----   -------------  ------------
::                8080  Listen  66856          java.exe (C:\Program Files\java\jdk-21.0.12\bin\java.exe)
::                5432  Listen  8088           postgres.exe
0.0.0.0           5432  Listen  8088           postgres.exe
```

### Critical Architectural Finding:
1. **Port 5432 Protection**: The host machine has a native PostgreSQL server running under PID 8088 on port 5432. Had HUSP microservices or development scripts attempted to bind PostgreSQL to host port 5432, it would have either failed with a bind error (`Address already in use`) or compromised existing host data.
2. **Port 8080 Ingress**: A Java process is active on port 8080 (the HirrApp Edge Gateway or core server).
3. **Search Service Port 8088**: Port 8088 is completely free and unallocated, enabling `hyrrapp-search-service` to bind cleanly.
4. **Ports 6379, 6380, 9092, 9094, 9200**: No conflicts detected.

---

## 4. Multi-Module Project Structure

The HirrApp repository consists of two tiers:
1. **Root Monolith**: [pom.xml](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/pom.xml) — packaging `jar` (700+ test classes, 142 dependencies).
2. **Microservices Aggregator**: [services/pom.xml](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/pom.xml) — parent POM managing 15 microservices modules:
   - `hyrrapp-common` (contracts, health, W3C tracing, error handling)
   - `hyrrapp-gateway` (Edge API Gateway, port 8080)
   - `hyrrapp-search-service` (HUSP dedicated microservice, port 8088)
   - `hyrrapp-notification-service` (port 8082)
   - `hyrrapp-billing-service` (port 8083)
   - `hyrrapp-identity-service` (port 8084)
   - `hyrrapp-profile-service` (port 8085)
   - `hyrrapp-company-service` (port 8086)
   - `hyrrapp-recommendation-service` (port 8087)
   - `hyrrapp-interview-service` (port 8089)
   - `hyrrapp-social-service` (port 8090)
   - `hyrrapp-messaging-service` (port 8091)
   - `hyrrapp-governance-service` (port 8092)
   - `hyrrapp-jobs-service` (port 8093)
   - `hyrrapp-applications-service`

