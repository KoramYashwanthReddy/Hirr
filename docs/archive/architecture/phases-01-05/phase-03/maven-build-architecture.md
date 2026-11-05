# Module 03 — Maven Build Architecture

> **Module:** 03 — Independent Service Build System, Maven Multi-Module Structure & Deployable Artifact Separation  
> **Date:** 2026-10-30  
> **Status:** VERIFIED (Build Architecture & Multi-Module Structure Operational)  
> **Prerequisites:** Module 01 (Architecture Audit), Module 02 (Domain Boundaries & Service Ownership)

---

## 1. Executive Summary

Module 3 establishes, documents, and verifies the independent service build architecture for the HirrApp recruitment platform. Building upon the domain boundaries approved in Module 02, this architecture transitions the platform from a monolithic build toward independently buildable, testable, and packageable microservices while maintaining 100% backward compatibility for the existing application.

### Key Architectural Findings & Outcomes
1. **Dual-Topology Build Architecture Confirmed:** The repository maintains two distinct, decoupled Maven build trees:
   - **Root Monolith (`pom.xml`):** Produces the backward-compatible `target/hyrrapp.jar` (101.9 MB), bundling frontend static assets.
   - **Services Reactor (`services/pom.xml`):** Coordinates 16 Maven modules (1 aggregator, 1 shared library, 14 deployable microservices).
2. **Aggregator-as-Parent Design:** `services/pom.xml` acts as both the reactor aggregator and the parent POM for all 15 child modules, centralizing Java 21, Spring Boot 4.1.1, dependency management, and build plugins.
3. **Shared Library Separation:** `hyrrapp-common` is strictly packaged as a reusable library JAR (0.21 MB) with no Spring Boot executable repackaging and no application entry point.
4. **Deployable Service Independence:** All 14 service modules declare independent `@SpringBootApplication` entry points, explicit Spring Boot Maven packaging plugins, and produce independent executable JARs (44 MB – 66 MB).
5. **Zero Inter-Service Compile Dependencies:** Services depend exclusively on `hyrrapp-common`. No service implementation module depends on another service implementation module.
6. **Isolated Build Capability Verified:** A service module can be packaged independently from its own directory (`mvn -f services/<service>/pom.xml clean package`) once `hyrrapp-common` is present in the local repository.
7. **CI/CD Microservices Pipeline:** Dedicated GitHub Actions workflows (`microservices-ci.yml` and `microservices-release.yml`) provide targeted multi-stage linting, matrix testing, SBOM generation, Trivy container vulnerability scanning, and OCI image publishing to GitHub Container Registry (`ghcr.io`).

---

## 2. Previous Build Architecture (Baseline State)

Prior to the formalization in Module 03, the repository exhibited the characteristics identified during the Module 01 audit:

### 2.1 The Monolithic Root POM
- **Path:** `pom.xml`
- **Coordinates:** `com.hyrrapp:hyrrapp:0.0.1-SNAPSHOT`
- **Role:** Direct child of `org.springframework.boot:spring-boot-starter-parent:4.1.1`.
- **Packaging:** Executable Spring Boot JAR (`target/hyrrapp.jar`).
- **Coupling Issues:**
  - Bundled frontend static assets (`frontend/` copied to `target/classes/static/`).
  - Bundled all domain dependencies (JPA, Redis, WebSocket, Mail, Security, OAuth2/JOSE, Actuator, PostgreSQL, Testcontainers) into a single monolithic classpath.
  - Required 680+ tests to execute for any codebase change.
  - Prevented domain-specific release cycles or isolated artifact deployment.

### 2.2 Pre-existing Services Folder
- A secondary `services/` directory existed with initial module POMs, but lacked unified dependency governance, had duplicate explicit version declarations (e.g., redundant `spring-boot-health:4.1.1` across all POMs), and had incomplete CI/CD documentation.
- The build architecture was uncertified for isolated independent builds.

---

## 3. Architecture Decision: Retain Dual-Topology Build System

### 3.1 Decision
**Retain the dual-topology Maven build system:** Keep the root monolith POM (`pom.xml`) and the services aggregator (`services/pom.xml`) as independent, non-nested build trees during the migration.

### 3.2 Rationale
1. **Preservation of the Strangler Fig Pattern:** As defined in Module 02, migration from monolith to microservices must be non-destructive. Converting the root `pom.xml` into a pure Maven aggregator would immediately break the existing monolith executable JAR packaging, destroy the Docker build contract for `Dockerfile`, and disrupt ongoing operations.
2. **Independent Lifecycle:** Microservices can be built, tested, and containerized from `services/` without triggering monolithic compilation.
3. **Clean Separation of Concerns:**
   - Root `pom.xml` owns the legacy monolith runtime.
   - `services/pom.xml` owns the future microservices runtime.
4. **Zero Cross-Pollination:** Root does not list `services/` in `<modules>`, and `services/pom.xml` does not inherit from root.

---

## 4. Maven Reactor & Module Structure

The services build tree is structured as follows:

```text
services/
├── pom.xml                               # Aggregator + Parent POM (com.hyrrapp.services:hyrrapp-services-aggregator)
├── hyrrapp-common/                       # Shared contracts & runtime utilities library (plain JAR)
│   └── pom.xml
├── hyrrapp-gateway/                      # Edge API Gateway (port 8080)
│   ├── pom.xml
│   └── Dockerfile
├── hyrrapp-notification-service/         # Notifications, Webhooks & Emails (port 8082)
│   ├── pom.xml
│   └── Dockerfile
├── hyrrapp-billing-service/              # Billing, Subscriptions & Plans (port 8083)
│   ├── pom.xml
│   └── Dockerfile
├── hyrrapp-identity-service/             # IAM, Auth & Credential Authority (port 8084)
│   └── pom.xml
├── hyrrapp-profile-service/              # Candidate Profiles & Resumes (port 8085)
│   └── pom.xml
├── hyrrapp-company-service/              # Company & Multi-Tenant Workspaces (port 8086)
│   └── pom.xml
├── hyrrapp-interview-service/            # Interview Lifecycle & Feedback (port 8089)
│   └── pom.xml
├── hyrrapp-social-service/               # Social Network & Connections (port 8090)
│   └── pom.xml
├── hyrrapp-messaging-service/            # Messaging, InMail & STOMP Chat (port 8091)
│   └── pom.xml
├── hyrrapp-recommendation-service/       # AI Candidate-Job Matching (port 8092)
│   └── pom.xml
├── hyrrapp-search-service/               # Elasticsearch & Faceted Search (port 8093)
│   └── pom.xml
├── hyrrapp-governance-service/           # Super Admin, Audit Logs & Flags (port 8094)
│   └── pom.xml
├── hyrrapp-jobs-service/                 # Job Postings & Lifecycle (port 8087)
│   └── pom.xml
└── hyrrapp-applications-service/         # Job Applications & Workflows (port 8088)
    └── pom.xml
```

### 4.1 Root Aggregator & Parent (`services/pom.xml`)

`services/pom.xml` combines the roles of **Maven Aggregator** and **Parent POM**:

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.1.1</version>
    <relativePath/>
</parent>

<groupId>com.hyrrapp.services</groupId>
<artifactId>hyrrapp-services-aggregator</artifactId>
<version>0.0.1-SNAPSHOT</version>
<packaging>pom</packaging>
```

#### Responsibilities:
- **Module Aggregation:** Defines the reactor build order for all 15 child modules via `<modules>`.
- **Platform Version Enforcement:** Pins Java 21 LTS (`<java.version>21</java.version>`, `<maven.compiler.release>21</maven.compiler.release>`).
- **Internal Coordinates:** Pins `${hyrrapp.version}` at `0.0.1-SNAPSHOT`.
- **Third-Party Alignment:** Pins `${jjwt.version}` at `0.12.6` and `${lombok.version}` at `1.18.36`.
- **Dependency Management:** Centralizes `hyrrapp-common`, `jjwt-api`, `jjwt-impl`, and `jjwt-jackson` in `<dependencyManagement>`.
- **Plugin Management:** Configures `maven-compiler-plugin` (3.15.0), `maven-surefire-plugin` (3.5.6 with `<forkCount>0</forkCount>`), and `cyclonedx-maven-plugin` (2.9.1) across all modules.

### 4.2 Shared Library (`hyrrapp-common`)

- **Role:** Pure Java library containing canonical DTO contracts, event envelopes, correlation filters, circuit breaker primitives, and security interfaces.
- **Packaging:** Standard `jar`.
- **Exclusions:**
  - **NO** `@SpringBootApplication` entry point.
  - **NO** `spring-boot-maven-plugin` repackaging.
  - **NO** database drivers (PostgreSQL / H2).
  - **NO** Spring Data JPA starter (prevents entity scanning leakage).
  - **NO** Redis or messaging broker implementations.
- **Output:** `services/hyrrapp-common/target/hyrrapp-common-0.0.1-SNAPSHOT.jar` (0.21 MB).

### 4.3 Deployable Microservices (14 Modules)

Each of the 14 service modules adheres to standard design constraints:
- **Parent Declaration:** References `<parent><artifactId>hyrrapp-services-aggregator</artifactId><relativePath>../pom.xml</relativePath></parent>`.
- **Packaging:** `jar` with `spring-boot-maven-plugin` execution configured.
- **Main Class:** Explicitly configured via `<mainClass>` in `<configuration>` (or standard Spring Boot convention).
- **Artifact Output:** Independent executable Fat JARs with embedded Tomcat and isolated dependency sets in `BOOT-INF/lib/`.
- **Zero Inter-Service Coupling:** No service depends on another service POM.

---

## 5. Dependency Governance & Version Strategy

### 5.1 Version Alignment Matrix

| Coordinate / Tool | Root Monolith | Services Reactor | Alignment Status |
|---|---|---|---|
| Java Version | 21 (LTS) | 21 (LTS) | ✅ Identical |
| Spring Boot Parent | 4.1.1 | 4.1.1 | ✅ Identical |
| Spring Framework | Managed (4.1.1 BOM) | Managed (4.1.1 BOM) | ✅ Identical |
| JJWT | 0.12.6 | 0.12.6 | ✅ Identical |
| Lombok | 1.18.36 | 1.18.36 | ✅ Identical |
| CycloneDX Plugin | 2.9.1 | 2.9.1 | ✅ Identical |
| Maven Wrapper | 3.9.16 | 3.9.16 | ✅ Identical |

### 5.2 Elimination of Redundant Explicit Versions
During the Module 03 audit, explicit `<version>4.1.1</version>` declarations for `spring-boot-health` were detected across `pom.xml` and all 15 child service POMs. Because `spring-boot-starter-parent:4.1.1` already manages `spring-boot-health` at version `4.1.1`, these redundant declarations represented a version drift hazard. They were removed, establishing the Spring Boot BOM as the single source of truth without altering the resolved runtime dependencies.

### 5.3 Prohibited Dependency Rules
1. **Rule DG-01 (No Inter-Service Dependencies):** `hyrrapp-<service-A>` must never declare a dependency on `hyrrapp-<service-B>`. Communication must occur over REST, gRPC, or asynchronous messaging contracts.
2. **Rule DG-02 (Zero Entities in Common):** `hyrrapp-common` must not contain `@Entity` classes or Spring Data Repositories. Each service owns its database schema and entities.
3. **Rule DG-03 (Scoped Database Drivers):** Database drivers (`postgresql`, `h2`) must always be scoped as `<scope>runtime</scope>`.
4. **Rule DG-04 (No Infrastructure in Common):** Infrastructure clients (Redis, Kafka, RabbitMQ) must be declared only by the specific services that require them.

---

## 6. Frontend Separation Architecture

HirrApp's user interface is built with HTML, CSS, and Vanilla JavaScript. The build architecture cleanly decouples frontend delivery:

1. **Monolith Serving (Transitional):**
   - The root `pom.xml` defines a `<resource>` mapping that copies `frontend/` to `target/classes/static/`, allowing `hyrrapp.jar` to serve the UI for legacy cutover.
2. **Microservices Gateway (Target State):**
   - The microservices reactor (`services/pom.xml`) does **not** bundle frontend assets.
   - Frontend assets are independently containerized using `frontend/Dockerfile` and served via NGINX (`frontend/nginx.conf`), forwarding API traffic to `hyrrapp-gateway` (port 8080).
   - This ensures backend microservice JARs remain lightweight API engines free of static HTML/JS baggage.

---

## 7. CI/CD Pipeline & Build Automation

Build automation is partitioned across three specialized GitHub Actions workflows:

### 7.1 `microservices-ci.yml` (Independent Service Pipeline)
- **Triggers:** Push / PR affecting `services/**`, `.github/workflows/microservices-ci.yml`, or `pom.xml`.
- **Stage 1: Validation & Linting:**
  - Validates Maven reactor configuration (`mvn -f services/pom.xml validate -B`).
  - Lints all service Dockerfiles using `hadolint/hadolint-action@v3.1.0`.
- **Stage 2: Independent Matrix Build & Test:**
  - Parallel matrix execution across services (`hyrrapp-common`, `hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service`).
  - Executes isolated unit/contract tests (`mvn -f services/pom.xml -pl <service> -am clean test -B`).
  - Packages executable artifacts (`mvn -f services/pom.xml -pl <service> -am package -DskipTests -B`).
  - Generates CycloneDX 1.6 SBOM (`cyclonedx:makeBom`).
  - Executes file-system vulnerability scan with Aqua Security Trivy.
- **Stage 3: Container Hardening Verification:**
  - Builds Docker images in dry-run mode.
  - Inspects image configuration to enforce non-root execution (`USER 10001:10001`).
  - Scans final container images with Trivy for CRITICAL/HIGH vulnerabilities.

### 7.2 `microservices-release.yml` (Image Publishing Pipeline)
- **Triggers:** Release published or manual `workflow_dispatch`.
- Builds and publishes immutable OCI images to GitHub Container Registry (`ghcr.io/owner/<service>`).
- Attaches SHA-256 image digests and uploads CycloneDX SBOM artifacts retained for 90 days.

### 7.3 `ci-cd.yml` (Monolith Pipeline)
- Retained unchanged for building, testing, and verifying the root monolith `hyrrapp.jar` and its Playwright browser E2E tests.

---

## 8. Reproducible Build Commands

### 8.1 Monolith Commands
```powershell
# Compile and run monolith tests
.\mvnw test

# Package monolith executable JAR (skipping tests)
.\mvnw package -DskipTests
# Output: target/hyrrapp.jar (101.9 MB)
```

### 8.2 Services Reactor Commands
```powershell
# Build and package all 16 reactor modules
.\mvnw -f services/pom.xml package -DskipTests
# Execution time: ~1 min 39 sec. Produces 15 JARs in respective target/ dirs.

# Run all microservice test suites across the reactor
.\mvnw -f services/pom.xml test
# Execution time: ~3 min 30 sec. 435+ tests run, 0 failures, 0 errors.

# Build a single service with reactor dependencies
.\mvnw -f services/pom.xml -pl hyrrapp-jobs-service -am package -DskipTests
```

### 8.3 True Independent Service Build
To verify true build independence outside the multi-module reactor:
```powershell
# Step 1: Install the shared library to the local repository
.\mvnw -f services/pom.xml -pl hyrrapp-common install -DskipTests

# Step 2: Build the target service directly from its own directory
.\mvnw -f services/hyrrapp-jobs-service/pom.xml clean package -DskipTests
# Result: BUILD SUCCESS (Exit Code 0). Produces hyrrapp-jobs-service-0.0.1-SNAPSHOT.jar (64.01 MB).
```

---

## 9. Migration Limitations & Next Steps

While Module 03 successfully delivers independent build and packaging separation, full independent production deployment requires capabilities delivered in subsequent modules:

1. **Shared Database Schema Coupling (Addressed in Module 04):** The services currently share a PostgreSQL instance and database schema definitions. Module 04 will establish per-service schema ownership, dedicated credentials, and Flyway migration boundaries.
2. **Externalized Configuration (Addressed in Module 06 & 07):** Service connection strings, JWT secrets, and port allocations must be centralized using Spring Cloud Config or environment-specific profiles.
3. **Gateway Routing & Service Discovery (Addressed in Module 09 & 10):** Dynamic routing and circuit breaking between services will be established.
4. **Containerization for Remaining 11 Services (Addressed in Phase 2):** Dockerfiles currently exist for `hyrrapp-gateway`, `hyrrapp-notification-service`, and `hyrrapp-billing-service`. Dockerfiles for the remaining 11 services will be added alongside their domain completion.
5. **CI Matrix Expansion:** As each remaining service completes its domain verification in Phase 2, it will be added to the `microservices-ci.yml` matrix.
