# HirrApp — Module 06 Deliverable 1: Current Microservices Readiness Audit

## 1. Document Control & Executive Summary
- **Module Canonical Name:** Module 06 — Recruitment Microservices Architecture & Migration Strategy
- **Deliverable:** Deliverable 1 — Current-State Microservices Readiness Audit
- **Target Platform:** HirrApp Enterprise Recruitment Platform
- **Audit Date:** October 2026
- **Auditor Role:** Principal Software Architect, Senior Java/Spring Boot Microservices Engineer, Distributed Systems Specialist
- **Status:** APPROVED / CANONICAL AUDIT EVIDENCE

### Executive Overview
This audit establishes an evidence-based assessment of HirrApp's current build, runtime, persistence, and deployment architecture to determine its true microservices readiness.

**Canonical Finding:** **HirrApp is currently a Maven-managed Monolith.**
Although the repository contains 31 logically separated domain packages under `com.hyrrapp.modules.*`, the codebase builds as a single monolithic artifact (`hyrrapp-0.0.1-SNAPSHOT.jar`), executes via a single Spring Boot entry point (`CareerTrackBackendApplication.java`), and persists into a single shared PostgreSQL database schema with extensive cross-domain foreign keys and synchronous in-memory `@Transactional` boundaries.

Premature physical decomposition into independent network microservices today would yield a distributed monolith with severe operational overhead, distributed transaction failures, and latency spikes.

---

## 2. Application & Build Pipeline Audit

### 2.1 Maven Repository & Build Structure
- **Repository Structure:** Single root Maven project (`careertrack-backend`).
- **Root Build Descriptor:** `pom.xml` (`<groupId>com.hyrrapp</groupId>`, `<artifactId>hyrrapp</artifactId>`, `<version>0.0.1-SNAPSHOT</version>`).
- **Packaging:** Executable Spring Boot JAR (`spring-boot-maven-plugin`).
- **Absence of Multi-Module Maven:** No child `<modules>` exist in `pom.xml`. There are no independent sub-project POM files (`pom.xml` files for individual services do NOT exist).
- **Compilation Independence:** Zero. Changing any Java class requires recompiling the entire monolith artifact. Modules cannot compile, package, or release independently.

### 2.2 Runtime & Entry Point Architecture
- **Application Entry Point:** Exactly one verified Spring Boot main class:
  `src/main/java/com/hyrrapp/CareerTrackBackendApplication.java` annotated with `@SpringBootApplication`, `@EnableScheduling`, and `@EnableAsync`.
- **Runtime Port:** Single HTTP server port `8080` (configured in `application.properties`).
- **Process Model:** Single OS process. All 31 domain modules execute inside the same JVM instance, sharing CPU, thread pools, and memory heap.

---

## 3. Coupling & Data Ownership Limitations

### 3.1 Persistence & Entity Coupling
- **Database Model:** Single shared PostgreSQL database (`POSTGRES_DB: hyrrapp`) under the `public` schema.
- **Direct Entity Associations:**
  - `JobApplication.java` maintains direct JPA `@ManyToOne` associations to `User` (`identity` domain), `JobPosting` (`jobs` domain), and `Company` (`company` domain).
  - Deleting or updating a record in one domain directly cascades locks to rows across other domains.
- **Cross-Domain Repository Access:** Repositories are injected freely across domain boundaries (e.g. `HiringManagerController` in `hiringmanager` directly injects and mutates `JobApplicationRepository` from `application`).

### 3.2 Transactional Coupling
- **Shared ACID Boundaries:** Operations like candidate application submission, stage progression, and hiring decisions execute within single local `@Transactional` methods spanning multiple domain tables.
- **Event Bus:** Domain events currently use Spring's in-memory synchronous `ApplicationEventPublisher`. Recruitment modules bypass the newly developed `TransactionalOutboxService`, creating dual-write risks.

---

## 4. Current-State Runtime Diagram

```mermaid
graph TD
    Client[Browser / Vanilla JS Client] -->|HTTP /port 8080| MonolithApp[Spring Boot 3.3.3 Monolith JVM Process]
    
    subgraph MonolithApp [CareerTrackBackendApplication.jar]
        SecFilter[SecurityConfig & JwtAuthenticationFilter]
        RateLimit[RateLimitingFilter]
        
        subgraph Domain Packages in Same JVM
            PkgAuth[com.hyrrapp.modules.auth]
            PkgApp[com.hyrrapp.modules.application]
            PkgJob[com.hyrrapp.modules.jobs]
            PkgInt[com.hyrrapp.modules.interview]
            PkgHM[com.hyrrapp.modules.hiringmanager]
            PkgRec[com.hyrrapp.modules.recruitment]
            PkgComms[com.hyrrapp.modules.communications]
        end
        
        SharedHikari[Shared HikariCP Pool - max: 20]
        SharedRedisTemplate[Shared RedisTemplate]
    end

    SharedHikari -->|Port 5432| SharedPG[(PostgreSQL 16 Single Schema)]
    SharedRedisTemplate -->|Port 6379| SharedRedis[(Redis 7 Cluster)]
```

---

## 5. Microservices Readiness Scorecard

| Architectural Dimension | Current Implementation State | Microservices Readiness | Blocker / Remediation Required |
| :--- | :--- | :--- | :--- |
| **Build Independence** | Single root `pom.xml`, monolithic JAR | **0 / 5 (NOT READY)** | Convert to Maven multi-module structure in Stage B. |
| **Runtime Independence** | Single `main()` class, shared JVM | **0 / 5 (NOT READY)** | Author independent Spring Boot main entry points. |
| **Database Ownership** | Shared PostgreSQL schema, cross-domain FKs | **1 / 5 (HIGH RISK)** | Replace JPA entity joins with scalar IDs (`Long jobId`). |
| **Service Communication**| In-memory direct Java method calls | **1 / 5 (HIGH RISK)** | Wire lifecycle transitions to `TransactionalOutboxService`. |
| **Security & Identity** | Stateless JWT tokens, role authorities | **4 / 5 (READY)** | JWT tokens can be validated statelessly by any service. |
| **Observability** | Correlation IDs, logging filters present | **3 / 5 (PARTIAL)** | Add distributed tracing headers (OpenTelemetry/Micrometer).|
| **Deployment Topology** | Single Docker container, ports 5432/5433 | **3 / 5 (PARTIAL)** | Define multi-container Compose / Kubernetes manifests. |

---

## 6. Confirmed Findings vs Unverified Assumptions
- **CONFIRMED:** HirrApp is a monolithic build and deployment unit.
- **CONFIRMED:** PostgreSQL port 5432 is host-bound; containerized test port 5433 isolates tests.
- **CONFIRMED:** Zero message brokers (Kafka or RabbitMQ) are running in production today; asynchronous messaging relies entirely on database outbox tables and Spring in-process events.
- **UNVERIFIED / HYPOTHETICAL:** Any claim that HirrApp is currently a microservices architecture is factually false based on repository evidence.

