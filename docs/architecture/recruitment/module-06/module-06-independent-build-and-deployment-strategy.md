# HirrApp — Module 06 Deliverable 4: Independent Build & Deployment Strategy

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 06 — Recruitment Microservices Architecture & Migration Strategy
- **Deliverable:** Deliverable 4 — Independent Build & Deployment Strategy
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Execution Date:** October 2026
- **Auditor Role:** DevOps Lead, Senior Java Build & CI/CD Architect
- **Status:** APPROVED / CANONICAL BUILD & DEPLOYMENT STRATEGY

### Executive Overview
This document specifies the build engineering and container deployment architecture required to support both the ongoing modular monolith and the phased extraction of independent microservices. 

It evaluates repository structures (Single Project vs Multi-Module vs Monorepo vs Polyrepo), establishes strict dependency hygiene rules to prevent shared library bloat, and provides verified containerization blueprints for independent service lifecycles.

---

## 2. Evaluation of Repository & Maven Build Strategies

| Build Architecture Option | Description | Pros | Cons | Recommendation for HirrApp |
| :--- | :--- | :--- | :--- | :--- |
| **Option 1: Single Maven Project** *(Current)* | Single `pom.xml`, monolithic package tree | Simple local developer setup, fast compilation | Cannot build or deploy services independently | **Maintain for Phase 1–3 Baseline** |
| **Option 2: Maven Multi-Module Monorepo** | Root POM orchestrating `<modules>`: `hyrrapp-core`, `service-notifications`, `service-analytics`, `hyrrapp-contracts` | Single Git repo, atomic PRs, independent JAR artifacts and Docker builds | Requires disciplined boundary enforcement in POMs | **TARGET MIGRATION ARCHITECTURE (Phase 4)** |
| **Option 3: Polyrepo (Separate Repositories)** | Each service in an independent Git repository | Complete CI/CD and deployment isolation | Severe friction for cross-cutting refactors, version hell in client libraries | **REJECTED (Premature Overhead)** |

### Strategic Recommendation: Phased Maven Multi-Module Monorepo
HirrApp will transition from the current Single Maven Project to a **Maven Multi-Module Monorepo** in Stage B (Phase 4). This preserves single-repository visibility and unified Git commit history while generating strictly isolated, independently deployable Spring Boot JAR artifacts.

---

## 3. Target Multi-Module Maven Structure (Stage B)

```
careertrack-backend/
├── pom.xml                                     # Parent POM (Dependency management, plugins)
├── hyrrapp-common-contracts/                   # Shared DTOs, Event Envelopes, Error Codes ONLY
│   └── pom.xml
├── hyrrapp-core-monolith/                      # Core ATS, Applications, Jobs, Identity, Interviews
│   ├── pom.xml
│   └── src/main/java/com/hyrrapp/CoreApplication.java
├── service-notification-worker/                # Extracted Notification Worker
│   ├── pom.xml
│   ├── Dockerfile
│   └── src/main/java/com/hyrrapp/notification/NotificationApplication.java
└── service-analytics-readmodel/                # Extracted Analytics Read-Model Service
    ├── pom.xml
    ├── Dockerfile
    └── src/main/java/com/hyrrapp/analytics/AnalyticsApplication.java
```

---

## 4. Build-Independence Quality Rules

1. **Zero Persistence Leaks in Shared Contracts:** `hyrrapp-common-contracts` must ONLY contain POJO DTOs, event schema classes, and static error constants. It must **NEVER** import `spring-boot-starter-data-jpa`, Hibernate, or database entity classes.
2. **Independent Executable Artifacts:** Each extracted service packages its own executable fat JAR containing its private Spring Boot runtime:
   - `service-notification-worker.jar`
   - `service-analytics-readmodel.jar`
   - `hyrrapp-core-monolith.jar`
3. **Isolated Test Execution:** Unit and integration tests for a service execute from that service's directory root (`mvn test -pl service-notification-worker`) without triggering test runs across the rest of the monorepo.

---

## 5. Docker Containerization & Independent Deployment

### 5.1 Multi-Stage Container Blueprint (`Dockerfile.service`)
Every extracted service utilizes a standardized Eclipse Temurin 21 multi-stage build:
```dockerfile
# Stage 1: Build & Package
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /workspace
COPY . .
RUN ./mvnw clean package -pl service-notification-worker -am -DskipTests

# Stage 2: Hardened Runtime Container
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S spring && adduser -S spring -G spring
USER spring:spring
WORKDIR /app
COPY --from=builder /workspace/service-notification-worker/target/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-XX:+UseZGC", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
```

### 5.2 Independent Port & Resource Allocation
| Service Unit | Container Image | Port Binding | Memory Limit | Health Endpoint |
| :--- | :--- | :--- | :--- | :--- |
| **Core Monolith** | `hyrrapp-core:latest` | `8080:8080` | `2048 MB` | `/actuator/health` |
| **Notification Worker** | `hyrrapp-notifications:latest`| `8081:8080` | `512 MB` | `/actuator/health` |
| **Analytics Read-Model** | `hyrrapp-analytics:latest` | `8082:8080` | `1024 MB` | `/actuator/health` |
| **Offer Service (Phase 5)** | `hyrrapp-offers:latest` | `8083:8080` | `1024 MB` | `/actuator/health` |

---

## 6. Build & Deployment Verification Protocol
- **Verification Command:** Run `.\mvnw.cmd test-compile` to assert clean compiler separation.
- **Independence Check:** Assert that deleting `service-notification-worker/src` does NOT break compilation of `hyrrapp-core-monolith`.
- **Zero Runtime Interference:** Each container deploys with isolated environment variables and private database connection pools.

