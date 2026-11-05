# MAVEN DEPENDENCY RULES & GOVERNANCE POLICY

## HirrApp Microservices Migration — Module 05

**Version:** 1.0.0  
**Phase:** Phase B — Build Foundation & Shared Platform  
**Governance Scope:** All root and child Maven POM files  
**Status:** ENFORCED  

---

## 1. Core Architectural Policy

The Maven build system governs the modularity, security, and maintainability of the HirrApp platform. To prevent architectural erosion and circular coupling during the Strangler Fig migration, all Maven modules must comply with the rules detailed in this specification.

---

## 2. Permitted Dependency Direction

### 2.1 Layered Architecture Rules

```
+-------------------------------------------------------------------+
|                        Edge Layer                                 |
|                     (hyrrapp-gateway)                             |
+-------------------------------------------------------------------+
                                  |
                                  v (consumes via REST / gRPC)
+-------------------------------------------------------------------+
|                  Business Microservices Layer                     |
|    (hyrrapp-notification-service, hyrrapp-billing-service, ...)     |
+-------------------------------------------------------------------+
             |                                          |
             v (compile-time)                           v (compile-time)
+------------------------------+     +------------------------------+
|     Shared Platform Core     |     |   Shared Contracts Library   |
|       (hyrrapp-common)       |     |  (hyrrapp-shared-contracts)  |
+------------------------------+     +------------------------------+
```

1. **Top-Down Compile Dependencies:**
   * Executable Services may depend on `hyrrapp-common` and `hyrrapp-shared-contracts`.
   * Edge Gateway may depend on `hyrrapp-common` and `hyrrapp-shared-contracts`.
   * Gateway and Services **MUST NOT** depend directly on each other at compile-time.
2. **Horizontal Inter-Service Isolation:**
   * No business microservice may import the jar or classes of another business microservice.
   * Cross-service communication must strictly occur via:
     - Edge Gateway reverse-proxy routing,
     - Direct authenticated HTTP REST calls (signed with HMAC via `InternalHmacSigner`),
     - Asynchronous Kafka domain events (`EventEnvelope<T>`).
3. **Contracts Independence:**
   * `hyrrapp-shared-contracts` (Module 06) is a pure contract artifact and must NOT depend on any executable service or persistence library.

---

## 3. Dependency Ownership & Scope Matrix

| Dependency Category | Permitted Module Scope | Prohibited Scope | Architectural Invariant |
| :--- | :--- | :--- | :--- |
| **Spring Boot Starters (`web`, `actuator`)** | Executable Services & Gateway (`compile`) | Contracts Library (`hyrrapp-shared-contracts`) | Contracts must remain lightweight, transport-agnostic POJOs |
| **Spring Data JPA & Hibernate** | Services owning relational persistence (`compile`) | Edge Gateway, Common Library, Contracts Library | Prevents cross-service entity leakage and distributed transaction traps |
| **PostgreSQL JDBC Driver** | Modules requiring direct PostgreSQL connection (`runtime`) | Gateway, Common Library, Contracts Library | Database access is strictly private to the owning service |
| **Redis / Cache Clients** | Modules with an explicit caching responsibility | Contracts Library | No hidden caching side-effects in contracts |
| **Kafka Clients / Event Starters** | Modules producing or consuming asynchronous events | Contracts Library (only event POJOs are shared) | Contracts do not require Kafka runtime infrastructure |
| **Spring Security / JWT** | Gateway (token validation) & Services (HMAC filter) | Contracts Library | Contracts declare no authentication logic |
| **Lombok** | Internal compilation across all modules (`provided`) | Exported transitive runtime scopes | Avoid runtime leakage of annotation processors |
| **H2 Database Engine** | Test scope across services (`test` or fallback profile) | Production runtime scopes | Test database isolation; host port 5432 protection |
| **Test Starters (`spring-boot-starter-test`)** | All modules under `<scope>test</scope>` | Production compile/runtime scopes | Never leak test harnesses or mockito into release artifacts |

---

## 4. Strict Prohibitions

### 4.1 Zero-Persistence Contracts Rule
Under no circumstances may `hyrrapp-shared-contracts` or `hyrrapp-common` declare:
* `@Entity`, `@Table`, `@Id`, or any `jakarta.persistence.*` annotations.
* Spring Data `@Repository` interfaces or `JpaRepository` extensions.
* Database connection pools (`HikariCP`), JDBC datasources, or Flyway/Liquibase migration scripts.

### 4.2 Prohibited Cross-Service Entity Sharing
* Microservices must not import JPA entities from other services.
* Even if two services interact with concepts representing the same business entity (e.g., `Job` in Job Service vs. `JobApplication` in Application Service), each service must model its own domain entity or consume a versioned DTO from `hyrrapp-shared-contracts`.

### 4.3 Circular Dependency Prohibition
* Direct or indirect circular dependencies (`A -> B -> A` or `A -> B -> C -> A`) are strictly prohibited in the Maven reactor.
* Maven's DAG validation automatically halts reactor compilation if a cycle is detected.

---

## 5. Dynamic Job Form Engine Boundary Policy

The Dynamic Job Form Engine represents a critical multi-domain capability. The dependency rules strictly enforce:

1. **Job Requisition Module Boundary (`hyrrapp-job-service`):**
   * Owns `JobForm` and `JobFormVersion` schema definitions.
   * Compiles and executes form builder REST endpoints (`/api/v1/jobs/{jobId}/forms`).
   * Never imports candidate application answers or application tracking classes.
2. **Application Submission Module Boundary (`hyrrapp-application-service`):**
   * Owns `JobApplication` and candidate answers.
   * Compiles and executes candidate submission endpoints (`/api/v1/jobs/{jobId}/apply`).
   * Fetches published form definitions via REST or shared DTO contract; never writes to `job_forms` tables.
3. **Shared Contracts Boundary:**
   * Exposes only transport POJOs:
     - `JobFormDefinitionDTO` (schema, fields, validation constraints)
     - `FormFieldDefinitionDTO` (field type, options, required flags)
     - `SubmitFormAnswersRequest` (map of field IDs to answered values)
     - `FormValidationResultDTO` (pass/fail status, field-level errors)

---

## 6. Build Version & Release Management

1. **Spring Boot Version Parity:**
   * All microservices and aggregator POMs inherit from `spring-boot-starter-parent:4.1.1`.
   * Java release is standardized on Java 21 (`<java.version>21</java.version>`).
2. **Dependency Convergence:**
   * Versions are managed centrally in `<dependencyManagement>` or inherited from the parent BOM.
   * Individual child POMs must not specify `<version>` tags for dependencies managed by the parent, eliminating version divergence.
3. **Local Reactor Resolution:**
   * When building locally, `hyrrapp-common` is installed to `~/.m2` using `.\mvnw.cmd -f services/hyrrapp-common/pom.xml install -DskipTests` or built atomically via the reactor (`.\mvnw.cmd -f services/pom.xml package`).

---

## 7. Exception Register & Remediation Plans

| Module / Scope | Current Exception | Justification | Remediation Path | Target Module |
| :--- | :--- | :--- | :--- | :--- |
| **Monolith (`pom.xml`)** | Monolith contains combined domain packages (jobs, user, application, auth) | Pre-existing legacy monolith undergoing strangulation | Incrementally extract domains into independent microservices | Modules 07–26 |
| **H2 In-Memory Fallback** | Microservices default to H2 in-memory when `SPRING_DATASOURCE_URL` is omitted | Guarantees test isolation and protects host PostgreSQL port 5432 | Maintain H2 fallback for unit/integration tests; use port 5433 for Docker Compose | Continuous |
