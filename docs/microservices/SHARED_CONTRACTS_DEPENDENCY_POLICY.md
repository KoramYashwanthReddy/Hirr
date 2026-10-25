# SHARED CONTRACTS DEPENDENCY & GOVERNANCE POLICY

## HirrApp Microservices Migration — Module 06

**Artifact:** `com.hyrrapp.services:hyrrapp-common:0.0.1-SNAPSHOT`  
**Phase:** Phase B — Build Foundation & Shared Platform  
**Status:** ENFORCED & AUDITED  

---

## 1. Zero-Persistence Architectural Mandate

The HirrApp Shared Contracts Library (`hyrrapp-common`) provides common API types, event envelopes, error contracts, and form schemas across all HirrApp microservices. To prevent monolith coupling from creeping back into the microservices architecture, the following dependency policy is strictly enforced.

---

## 2. Permitted Dependencies

| Dependency | Scope | Justification & Architectural Boundary |
| :--- | :--- | :--- |
| `org.springframework.boot:spring-boot-starter-webmvc` | `compile` | Standard HTTP types, MediaType constants, and WebMvc integration |
| `org.springframework.boot:spring-boot-starter-security` | `compile` | Security context interfaces, authentication tokens, and filter chain interfaces |
| `org.springframework.data:spring-data-commons` | `compile` | **Paging & sorting types only** (`Page`, `Pageable`, `Sort`). Zero persistence or ORM capabilities |
| `org.springframework.boot:spring-boot-starter-json` | `compile` | Jackson JSON object mapping for contract serialization |
| `com.fasterxml.jackson.datatype:jackson-datatype-jsr310` | `compile` | ISO-8601 UTC date/time serialization (`Instant`, `LocalDateTime`) |
| `org.projectlombok:lombok` | `provided` | Boilerplate reduction for DTO builders, getters, and constructors |
| `org.slf4j:slf4j-api` | `compile` | Logging facade for platform interceptors and filters |
| `jakarta.servlet:jakarta.servlet-api` | `provided` | Servlet filter interfaces implemented by security and correlation filters |
| `io.micrometer:micrometer-core` | `compile` | Metrics recording for inter-service HTTP client calls |
| `org.springframework.boot:spring-boot-health` | `compile (optional)` | Health indicator contracts |
| `org.springframework.boot:spring-boot-starter-test` | `test` | Unit and architectural test execution (JUnit 5, AssertJ) |

---

## 3. Forbidden Dependencies (Zero-Persistence Rule)

The following dependencies are **STRICTLY PROHIBITED** from appearing anywhere in the direct or transitive dependency tree of `hyrrapp-common`:

| Prohibited Dependency Category | Specific Forbidden Artifacts | Consequence of Violation |
| :--- | :--- | :--- |
| **Relational ORM & JPA** | `spring-boot-starter-data-jpa`, `hibernate-core`, `jakarta.persistence-api` | Cross-service entity leakage; distributed transaction coupling |
| **JDBC & Connection Pooling** | `spring-boot-starter-jdbc`, `HikariCP`, `tomcat-jdbc` | Direct database connection attempts from contracts library |
| **Database Drivers** | `org.postgresql:postgresql`, `com.h2database:h2`, `mysql-connector-j` | Accidental persistence binding in non-persistence modules |
| **Database Migration Tools** | `org.flywaydb:flyway-core`, `org.liquibase:liquibase-core` | Schema migration execution from shared library |
| **Distributed Cache Clients** | `spring-boot-starter-data-redis`, `lettuce-core`, `jedis` | Hidden caching side-effects inside contracts |
| **Messaging Brokers Runtime** | `spring-kafka`, `kafka-clients` | Contracts must be pure schema DTOs, not Kafka consumer/producer engines |
| **Downstream Microservices** | `hyrrapp-gateway`, `hyrrapp-notification-service`, `hyrrapp-billing-service` | Inverted dependency / circular build deadlock |

---

## 4. Automated Architecture Test Verification

Compliance with this policy is automatically verified during every Maven build via `ZeroPersistenceArchitectureTest.java`:

```java
@Test
@DisplayName("Invar-1: Zero JPA/Hibernate entity annotations must exist in shared contracts module")
void verifyZeroEntityAnnotationsInCommonModule() { ... }

@Test
@DisplayName("Invar-2: Zero Spring Data repository interfaces must exist in shared contracts module")
void verifyZeroRepositoriesInCommonModule() { ... }

@Test
@DisplayName("Invar-3: Shared contracts module must not declare or require database datasource configuration")
void verifyZeroDatasourceConfiguration() { ... }
```

Execution of `.\mvnw.cmd -f services/hyrrapp-common/pom.xml test` verified that all 4 architectural invariant assertions passed with 0 errors.
