# MODULE 05 — MAVEN REACTOR & BUILD BOUNDARIES

## HirrApp Microservices Migration — Production-Grade Implementation

**Role:** Principal Java Platform Architect, Senior Maven Build Engineer, Spring Boot Migration Specialist  
**Project:** HirrApp (Java 21, Spring Boot 4.1.1, Apache Maven 3.9.16, PostgreSQL, Redis, Kafka, Resilience4j, OpenTelemetry, Vanilla JS/CSS)  
**Migration Strategy:** Strangler Fig Architecture from Hybrid Monolith to 13 Independently Deployable Microservices  
**Module:** 05 of 50  
**Phase:** Phase B — Build Foundation & Shared Platform  
**Status:** PASS  

---

## 1. Executive Summary

Module 05 establishes a verified, production-grade Maven reactor and build boundary architecture for HirrApp. Before this module, migration planning envisioned 13 independently deployable services, but the actual repository state required rigorous empirical auditing.

Our comprehensive inspection confirmed a **dual-reactor hybrid architecture**:
1. **Root Monolith Reactor (`/pom.xml`)**: A single-module executable Spring Boot application (`com.hyrrapp:hyrrapp:0.0.1-SNAPSHOT`) housing the legacy monolith and web assets (`src/main/resources/static/`).
2. **Microservices Aggregator Reactor (`services/pom.xml`)**: An aggregator and parent POM (`com.hyrrapp.services:hyrrapp-services-aggregator:0.0.1-SNAPSHOT`) governing extracted microservices and shared platform libraries.

Module 05 defines the build boundaries, dependency convergence rules, plugin governance, and packaging models for this dual architecture. Crucially, it prohibits cross-module circular dependencies, prevents shared-library persistence leakage, enforces in-memory test database isolation (protecting host PostgreSQL port `5432`), and prepares the clean build foundation required for **Module 06 (Shared Contracts Library — Zero Persistence)**.

---

## 2. Verified Baseline Architecture

### 2.1 Toolchain Baseline
* **Java Version:** `21.0.12 LTS` (Oracle Corporation 64-Bit Server VM, build `21.0.12+8-LTS-237`)
* **Maven Wrapper:** Apache Maven `3.9.16` (`.\mvnw.cmd`)
* **Spring Boot Parent:** `org.springframework.boot:spring-boot-starter-parent:4.1.1`
* **Java Source/Target Release:** `21` (enforced via `<java.version>21</java.version>`)
* **CycloneDX SBOM Plugin:** `2.9.1` generating aggregate Software Bills of Materials (`META-INF/sbom/application.cdx.json`)

### 2.2 Repository Directory & Build Inventory

```
careertrack-backend/
├── pom.xml                                  <-- Monolith root build (jar, Spring Boot executable)
├── mvnw / mvnw.cmd                          <-- Maven wrapper (Maven 3.9.16)
├── .mvn/wrapper/                            <-- Wrapper configuration and jar
├── src/main/java/com/hyrrapp/               <-- Monolith backend source code
│   ├── HyrrApplication.java                <-- Monolith Spring Boot main entry point
│   ├── config/                             <-- Security, CORS, Redis, Audit configuration
│   └── modules/                            <-- Domain modules (user, jobs, application, auth, etc.)
├── src/main/resources/                      <-- Monolith configs & static web UI
│   ├── application.properties               <-- Monolith properties (Port 8080)
│   ├── application-staging.yaml            <-- Staging environment override
│   └── static/                             <-- Vanilla JS/CSS SPA frontend
├── src/test/                                <-- Monolith test suites
└── services/                                <-- Microservices Aggregator & Sub-projects
    ├── pom.xml                              <-- Microservices Aggregator POM (packaging: pom)
    ├── docker-compose.microservices.yml     <-- Services Compose (Ports 5433, 6380, 9093)
    ├── hyrrapp-common/                      <-- Shared Platform Library (packaging: jar)
    │   ├── pom.xml                          <-- Library POM (NO spring-boot-maven-plugin)
    │   └── src/main/java/com/hyrrapp/common/<-- Contracts, resilience, HMAC, correlation
    ├── hyrrapp-gateway/                     <-- API Gateway Service (packaging: jar)
    │   ├── pom.xml                          <-- Executable application POM (Port 8081)
    │   └── src/main/java/com/hyrrapp/gateway<-- Reverse proxy, routing, route registry
    ├── hyrrapp-notification-service/        <-- Notification Microservice (packaging: jar)
    │   ├── pom.xml                          <-- Executable application POM (Port 8082)
    │   └── src/main/java/com/hyrrapp/notification <-- Webhooks, email dispatch, inbox
    └── hyrrapp-billing-service/             <-- Billing Microservice (packaging: jar)
        ├── pom.xml                          <-- Executable application POM (Port 8083)
        └── src/main/java/com/hyrrapp/billing<-- Subscriptions, invoicing, stripe webhooks
```

---

## 3. Maven Reactor & Module Boundaries

### 3.1 Aggregator vs. Parent Roles
In `services/pom.xml`, the aggregator functions as both:
1. **Aggregator (`<modules>` block)**:
   ```xml
   <modules>
       <module>hyrrapp-common</module>
       <module>hyrrapp-gateway</module>
       <module>hyrrapp-notification-service</module>
       <module>hyrrapp-billing-service</module>
   </modules>
   ```
2. **Parent POM (`<parent>` inheritance)**:
   Inherits from `spring-boot-starter-parent:4.1.1`, providing centralized dependency management, standard compiler plugin arguments (`-parameters`), resource filtering conventions, and surefire test execution defaults.

### 3.2 Executable Applications vs. Library Artifacts

| Module Coordinates | Packaging | Artifact Nature | `spring-boot-maven-plugin` Repackage | Runtime Main Class |
| :--- | :--- | :--- | :--- | :--- |
| `com.hyrrapp:hyrrapp:0.0.1-SNAPSHOT` | `jar` | Executable Monolith | **ENABLED** (`repackage`) | `com.hyrrapp.HyrrApplication` |
| `com.hyrrapp.services:hyrrapp-services-aggregator` | `pom` | Reactor Aggregator | **DISABLED** (POM packaging) | N/A |
| `com.hyrrapp.services:hyrrapp-common` | `jar` | Shared Library | **DISABLED** (Plain library jar) | None (library only) |
| `com.hyrrapp.services:hyrrapp-gateway` | `jar` | Executable Service | **ENABLED** (`repackage`) | `com.hyrrapp.gateway.GatewayServiceApplication` |
| `com.hyrrapp.services:hyrrapp-notification-service` | `jar` | Executable Service | **ENABLED** (`repackage`) | `com.hyrrapp.notification.NotificationServiceApplication` |
| `com.hyrrapp.services:hyrrapp-billing-service` | `jar` | Executable Service | **ENABLED** (`repackage`) | `com.hyrrapp.billing.BillingServiceApplication` |

**Architectural Enforcement:**
* `hyrrapp-common` **MUST NOT** be repackaged by the `spring-boot-maven-plugin`. Repackaging creates a nested `BOOT-INF/` structure that makes classes inaccessible when imported as a compile-time dependency by other services.
* All executable microservices declare the `spring-boot-maven-plugin` execution so that standalone deployable runnable fat-jars are produced in their respective `target/` directories.

---

## 4. Module Dependency Direction & Cycle Policy

### 4.1 Permitted Dependency Graph

```mermaid
graph TD
    Aggregator[services/pom.xml Aggregator] --> Common[hyrrapp-common Library]
    Aggregator --> Gateway[hyrrapp-gateway :8081]
    Aggregator --> Notification[hyrrapp-notification-service :8082]
    Aggregator --> Billing[hyrrapp-billing-service :8083]

    Gateway -.->|depends on| Common
    Notification -.->|depends on| Common
    Billing -.->|depends on| Common

    FutureContracts[hyrrapp-shared-contracts Module 06] -.->|planned| Common
    Gateway -.->|future dependency| FutureContracts
    Notification -.->|future dependency| FutureContracts
    Billing -.->|future dependency| FutureContracts
```

### 4.2 Prohibited Coupling Rules
1. **Zero Transitive Inter-Service Dependencies:**
   * `hyrrapp-gateway` MUST NOT depend on `hyrrapp-billing-service` or `hyrrapp-notification-service`.
   * `hyrrapp-billing-service` MUST NOT depend on `hyrrapp-notification-service`.
   * Inter-service coordination occurs exclusively over HTTP REST or asynchronous Kafka events through API Gateway or event envelopes.
2. **Zero Inward Library Coupling:**
   * `hyrrapp-common` MUST NOT depend on any executable service module or monolith classes.
3. **Zero Shared Persistence / Entities:**
   * Shared libraries (`hyrrapp-common` and future `hyrrapp-shared-contracts`) MUST NOT declare JPA entities (`@Entity`), Spring Data repositories (`@Repository`), or Liquibase/Flyway migrations.
   * Persistence ownership is strictly bounded within the owning service module.

---

## 5. Dynamic Job Form Engine Build Boundaries

HirrApp features an enterprise-grade Dynamic Job Form Engine. The build boundary architecture strictly separates:

1. **Job Requisition Schema Ownership (`hyrrapp-job-service` - Planned Module 09/10):**
   * Owns `JobForm` and `JobFormVersion` schema definitions.
   * Controls immutable published form versions, field validation rules, and schema compatibility metadata.
   * Governs its own database tables (`job_forms`, `job_form_versions`).
2. **Application Submission Ownership (`hyrrapp-application-service` - Planned Module 11/12):**
   * Owns candidate submission answers and response snapshots.
   * Stores candidate answers referencing an immutable `form_version_id`.
   * Never directly modifies or alters published form schemas.
3. **Shared Contract Boundary (`hyrrapp-shared-contracts` - Module 06):**
   * Houses only transport POJOs: `JobFormDefinitionDTO`, `FormFieldDefinitionDTO`, `SubmitFormAnswersRequest`, `FormValidationResultDTO`.
   * Contains ZERO JPA entities, ZERO database repository interfaces, and ZERO SQL migrations.

---

## 6. Verification and Evidence Summary

| Step | Scope | Command | Exit Code | Result | Evidence / Notes |
| :--- | :--- | :--- | :--- | :--- | :--- |
| 1 | Toolchain | `java -version` | 0 | SUCCESS | Java 21.0.12 LTS verified |
| 2 | Toolchain | `.\mvnw.cmd -version` | 0 | SUCCESS | Apache Maven 3.9.16 verified |
| 3 | Monolith POM | `.\mvnw.cmd validate` | 0 | SUCCESS | Monolith root POM valid |
| 4 | Reactor POM | `.\mvnw.cmd -f services/pom.xml validate` | 0 | SUCCESS | Microservices reactor POM valid |
| 5 | Monolith Compile | `.\mvnw.cmd compile -DskipTests` | 0 | SUCCESS | All monolith classes compiled up-to-date |
| 6 | Reactor Compile | `.\mvnw.cmd -f services/pom.xml compile -DskipTests` | 0 | SUCCESS | 5/5 modules compiled successfully |
| 7 | Reactor Package | `.\mvnw.cmd -f services/pom.xml package -DskipTests` | 0 | SUCCESS | 4 jar artifacts + 1 pom generated |
| 8 | Common Tests | `.\mvnw.cmd -f services/hyrrapp-common/pom.xml test` | 0 | SUCCESS | 34 tests passed, 0 failures |
| 9 | Gateway Tests | `.\mvnw.cmd -f services/hyrrapp-gateway/pom.xml test` | 0 | SUCCESS | 6 tests passed, 0 failures |
| 10 | Notification Tests | `.\mvnw.cmd -f services/hyrrapp-notification-service/pom.xml test` | 0 | SUCCESS | 4 tests passed, 0 failures (H2 mem db) |
| 11 | Billing Tests | `.\mvnw.cmd -f services/hyrrapp-billing-service/pom.xml test` | 0 | SUCCESS | 7 tests passed, 0 failures (H2 mem db) |
| 12 | Database Safety | Inspection of test execution logs | 0 | PROTECTED | Host PostgreSQL `5432` untouched; in-memory H2 used |

---

## 7. Deferred Work & Module 06 Readiness

* **Deferred:** Implementation of `hyrrapp-shared-contracts` module (reserved for Module 06).
* **Deferred:** Extraction of Identity, Jobs, Application, Search, Analytics microservices (governed in Phase C and D modules).
* **Module 06 Readiness:** **READY**. The Maven reactor build boundaries, library packaging policies, dependency isolation rules, and clean local artifact installation workflows have been completely established and validated.
