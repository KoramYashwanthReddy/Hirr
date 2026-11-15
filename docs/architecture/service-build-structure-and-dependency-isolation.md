# HirrApp Enterprise Support System — Project Structure, Build Governance & Dependency Isolation

## 1. Executive Summary
- **Module:** Module 6 of 120
- **Phase:** Phase 2 — Microservices Foundation & Infrastructure
- **Exact Module Name:** Independent Service Project Structure, Build Configuration & Dependency Isolation
- **Baseline Architecture:** Modular Monolith (`MODULAR_MONOLITH`) transitioning to selective independent microservices.
- **Technology Stack:** Java 21, Spring Boot 4.1.1, Apache Maven 3.9+, Spring Security JWT RBAC, PostgreSQL, Redis, Vanilla JS / HTML5 / CSS3.

This architecture specification formalizes the repository structure, Maven build governance, dependency boundaries, forbidden cross-module package relationships, and automated circular dependency detection for the HirrApp Enterprise Support System. Grounded in ADR-0001 (Modular Monolith Deployment Baseline), it prevents premature microservice fragmentation while enforcing strict package-level and module-level decoupling.

---

## 2. Project Structure & Architectural Model

### 2.1 Evaluated Architecture Options
In accordance with Module 6 requirements, four structural options were evaluated:
- **Option A (Modular Monolith with strict boundaries) [APPROVED / BASELINE]:** Retains a single Maven application packaging (`hyrrapp.jar`) while establishing explicit module/package boundaries (`com.hyrrapp.modules.support.*`). Maximizes operational simplicity, enables zero-network in-process communication, and eliminates distributed transaction overhead during early phases.
- **Option B (Maven Multi-Module Reactor Project) [EVALUATED FOR PHASE 3+]:** Decomposes the codebase into parent POM and child modules (`hyrrapp-core`, `support-common-contracts`, `support-tickets`). Deferred until inter-service contract interfaces stabilize.
- **Option C (Multiple Independent Maven Repositories) [REJECTED FOR CORE SUPPORT]:** Introduces high operational overhead, complex CI/CD synchronization, and independent release management without immediate architectural justification.
- **Option D (Hybrid Structure) [APPROVED TARGET FOR T&S AND AI]:** Retains core support within the modular monolith while isolating candidate services with distinct security or runtime profiles (`SVC-TRUST-SAFETY` with dedicated encryption keys per ADR-0005, and `SVC-SUPPORT-AI` with specialized ML/Python runtimes per ADR-0006).

### 2.2 Canonical Repository Structure
```
careertrack-backend/
├── pom.xml                                      # Master build configuration (Java 21, Spring Boot 4.1.1)
├── src/
│   ├── main/
│   │   ├── java/com/hyrrapp/
│   │   │   ├── HyrrAppApplication.java          # Monolithic application entry point
│   │   │   ├── config/                          # Security, Redis, Web, and Environment configuration
│   │   │   ├── common/                          # Shared cross-cutting utilities (contracts, errors, events)
│   │   │   └── modules/
│   │   │       ├── auth/                        # Platform Auth & Identity (authoritative user/token provider)
│   │   │       ├── company/                     # Platform Employer & Tenant Organization Service
│   │   │       ├── billing/                     # Authoritative Financial & Subscription Ledger
│   │   │       └── support/                     # Enterprise Support System Domain
│   │   │           ├── audit/                   # Module 1: Audit baseline & repository inspection
│   │   │           ├── requirements/            # Module 2: Requirements, workflows & permission matrix
│   │   │           ├── architecture/            # Module 3: Domain decomposition & bounded contexts
│   │   │           ├── matrix/                  # Module 4: Service responsibility & dependency matrix
│   │   │           ├── governance/              # Module 5: ADR register & NFR acceptance framework
│   │   │           └── build/                   # Module 6: Project structure & dependency isolation
│   │   └── resources/
│   │       ├── application.yaml                 # Base configuration
│   │       ├── db/schema.sql                    # Authoritative relational schema
│   │       └── architecture/                    # Machine-readable architecture & build registries
│   │           ├── service-build-inventory.json # Authoritative build & dependency registry (Module 6)
│   │           ├── architecture-governance-registry.json
│   │           └── service-responsibility-matrix.json
│   └── test/java/com/hyrrapp/modules/support/   # Unit and integration test suites
└── frontend/                                    # Vanilla JS / CSS admin console
    └── app/admin/
        └── service-build-explorer/              # Service Build & Dependency Explorer UI
```

---

## 3. Maven Build Governance

### 3.1 Standards & Conventions
1. **Java 21 Target:** Explicitly pinned in `pom.xml` (`<java.version>21</java.version>`). Both source and target compiler arguments enforce `--release 21` and `-parameters`.
2. **Spring Boot Baseline:** Spring Boot 4.1.1 managed via `spring-boot-starter-parent`. Dependency versions are inherited from the parent POM without manual overriding.
3. **Reproducible Dependency Management:** Pinned major dependencies:
   - Lombok: `1.18.36`
   - JJWT (JSON Web Token): `0.12.6` (api, impl, jackson)
   - Testcontainers: `1.20.4` (postgresql, junit-jupiter)
   - CycloneDX SBOM: `2.9.1` (schema version 1.6)
4. **Surefire Test Execution:** Configured with `<forkCount>0</forkCount>` to prevent test isolation overhead in lightweight development environments, while supporting isolated JUnit 5 runner suites.
5. **Executable Packaging:** Generates fat jar `hyrrapp.jar` via `spring-boot-maven-plugin`. Frontend static assets in `frontend/` are automatically packaged into `target/classes/static/` during build.

---

## 4. Dependency Isolation & Boundary Rules

To prevent architectural drift and maintain modular separation, five mandatory dependency rules are enforced:

| Rule ID | Rule Name | Severity | Description | Enforcement Mechanism |
| :--- | :--- | :--- | :--- | :--- |
| **RULE-NO-DIRECT-BILLING-MUTATION** | Financial Ledger Protection | **CRITICAL** | Support modules must never directly import `com.hyrrapp.modules.billing.repository.*`. Financial adjustments require dual-control approval contracts per ADR-0004. | Static package import checks & ArchUnit rules |
| **RULE-NO-DIRECT-AUTH-TABLE-WRITE** | Auth Boundary Protection | **CRITICAL** | Support modules must not alter user passwords, roles, or security tokens directly. Must query identity via Spring Security principal. | Static package import checks & SecurityContext |
| **RULE-NO-CIRCULAR-MODULE-DEPENDENCIES** | Acyclic Architecture | **BLOCKER** | Circular dependencies across modules (e.g. $A \to B \to A$) are prohibited. Cycle detection executes via topological DFS traversal. | Automated cycle detector in `ServiceBuildServiceImpl` |
| **RULE-NO-TEST-LEAK-TO-RUNTIME** | Test Scope Isolation | **MAJOR** | Test libraries (`testcontainers`, `h2`, `spring-boot-starter-test`) must be strictly scoped to `<scope>test</scope>`. | Maven POM dependency scope verification |
| **RULE-RESTRICTED-SHARED-CONTRACTS** | Shared Contract Scope | **HIGH** | Shared libraries (`com.hyrrapp.common.*`) are limited to immutable DTOs, event envelopes, and error models. Shared JPA entities are forbidden. | Package contents validator |

---

## 5. Configuration & Persistence Boundaries

### 5.1 Configuration Boundaries
- **Source of Truth:** Base settings in `src/main/resources/application.yaml`, profile overrides in `application-dev.yaml`, `application-prod.yaml`, and `application-staging.yaml`.
- **Environment Post-Processing:** `DotenvEnvironmentPostProcessor` safely injects local `.env` values without committing secrets to source control.
- **Secret Protection:** Database credentials, JWT secrets, and API keys are injected via environment variables (`DB_PASSWORD`, `JWT_SECRET`). Zero credentials are hardcoded.
- **Future Alignment:** Prepares configuration namespaces for centralized configuration management in Module 7.

### 5.2 Persistence Boundaries
- **Logical Schema Segregation:** Support tables (`support_audit_entries`, `support_requirements`, `support_workflows`) are isolated within the shared PostgreSQL database.
- **Anti-Corruption Rule:** Support modules cannot execute cross-boundary `JOIN` operations against `billing_*` or `user_*` tables; integration occurs via domain event payloads or REST/service contracts.
- **Physical Isolation Target:** Full schema segregation and service-owned databases belong to Module 13.

---

## 6. Build & Dependency Explorer UI

The **HirrApp Service Build & Dependency Explorer** dashboard is accessible under the HirrApp Admin Console (`/app/admin/service-build-explorer`):
- **Overview KPIs:** Real-time metrics tracking Total Projects (13), Verified Units (6), Proposed Services (4), Platform Services (3), Dependencies (8), and Active Boundary Rules (5).
- **Project Inventory:** Filterable, searchable table displaying project classification, base packages, packaging, status, and build/test commands.
- **Dependency Explorer:** Directed graph table mapping source, target, communication type, scope, purpose, and validation state.
- **Build & POM Governance:** Live summary of Java 21 compiler flags, Spring Boot 4.1.1 version, Surefire fork configuration, and SBOM artifact generation.
- **Validation Panel:** Automated boundary and cycle report verifying 0 circular dependencies, 0 forbidden imports, and 0 metadata errors.
- **Slide-in Inspector Drawer:** Displays deep architectural specifications for selected projects and modules.

