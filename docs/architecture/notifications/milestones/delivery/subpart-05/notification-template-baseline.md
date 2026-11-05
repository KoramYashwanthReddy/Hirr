# Module 42: Microservice Templates, Golden Paths & Standardized Service Provisioning Baseline

## 1. Executive Summary & Inspection Context
- **Inspection Date**: 2026-11-01
- **Architectural Scope**: HirrApp Enterprise Backend & Microservices Ecosystem
- **Focus**: Standardizing microservice scaffolding, build topology, configuration hygiene, security defaults, persistence ownership, observability, and automated validation.

During early phases of the HirrApp microservices migration, services were progressively extracted from the core monolithic backend into independent microservice modules located under `services/`. While services such as `hyrrapp-notification-service`, `hyrrapp-billing-service`, and `hyrrapp-gateway` have reached enterprise-grade production readiness, newly provisioned or extracted services risk divergent build conventions, mismatched Java/Spring versions, insecure default permissions, ungrounded configuration fallbacks, or tightly coupled persistence models.

Module 42 establishes the canonical **Microservice Golden Path**, providing reusable templates, automation scripts, and automated quality gates to guarantee that future services are created correctly, safely, and reproducibly.

---

## 2. Services Inspected & Build Topology

### 2.1 Services Inspected
1. `services/hyrrapp-notification-service`: Canonical stateful, event-driven, multi-channel delivery service (JPA, PostgreSQL, Redis, SSE, WebSocket, Mail).
2. `services/hyrrapp-billing-service`: Canonical stateful subscription and entitlement management service (JPA, PostgreSQL, Redis, external Stripe/Webhook integration).
3. `services/hyrrapp-gateway`: Canonical stateless edge API gateway (Spring WebMVC, Redis rate limiting, routing, database-free).
4. `services/hyrrapp-common`: Shared library providing canonical DTOs (`ApiResponse`, `PageResponse`, `ErrorResponse`), correlation context (W3C TraceContext), inter-service HMAC security, and common exception hierarchies.
5. Extracted service skeletons: `hyrrapp-identity-service`, `hyrrapp-jobs-service`, `hyrrapp-applications-service`, `hyrrapp-company-service`.

### 2.2 Current Build Topology
The repository utilizes a dual-tier hybrid Maven build topology:
- **Root Reactor (`pom.xml`)**: Manages the transitional core backend monolith and legacy application packaging.
- **Microservices Reactor (`services/pom.xml`)**: Parent aggregator for all microservice modules (`com.hyrrapp.services:hyrrapp-services-aggregator:0.0.1-SNAPSHOT`).
  - Inherits from `org.springframework.boot:spring-boot-starter-parent:4.1.1`.
  - Pinned Java version: `21` (`<maven.compiler.release>21</maven.compiler.release>`).
  - Manages dependency versions across child modules via `<dependencyManagement>` (Lombok `1.18.36`, JJWT `0.12.6`, CycloneDX BOM `2.9.1`).
  - Child microservices reference `../pom.xml` as `<relativePath>` and produce independently packaged, runnable executable JARs using `spring-boot-maven-plugin`.
  - Shared libraries (`hyrrapp-common`) do not activate `spring-boot-maven-plugin` to ensure standard library JAR distribution.

---

## 3. Canonical Implementation Patterns Identified

| Architectural Concern | Canonical Implementation Pattern | Reference Artifact |
|:---|:---|:---|
| **Language & Runtime** | Java 21 LTS, Spring Boot 4.1.x, Temurin Alpine JRE container | `services/pom.xml`, `Dockerfile` |
| **Common Contracts** | `ApiResponse<T>`, `ErrorResponse`, `PageResponse<T>` | `hyrrapp-common/src/.../api/` |
| **Correlation & MDC** | W3C `traceparent` header propagation, MDC `traceId`, `tenantId`, `corrId` | `W3CTraceContext.java`, `CorrelationFilter.java` |
| **Authentication** | JWT validation with stateless Spring Security filter chain | `NotificationJwtAuthenticationFilter.java` |
| **Service-to-Service** | HMAC-SHA256 request signing with timestamp replay protection | `InternalHmacSigner.java`, `InternalNotificationAuthFilter.java` |
| **Persistence** | Service-owned PostgreSQL schemas, Flyway/SQL migrations, Hibernate 6 | `application.yaml`, `schema.sql` |
| **Caching & Locking** | Redis distributed locks with Redisson/Jedis, lease renewal, TTL | `NotificationRedisConfiguration.java` |
| **Observability** | Micrometer Prometheus registry, Actuator `/health/liveness`, `/health/readiness` | `application.yaml`, `NotificationHealthIndicator.java` |
| **Contract Evolution** | Versioned `/api/v1` routes with RFC 8594 deprecation headers on legacy routes | `ApiContractDeprecationFilter.java` (Module 41) |

---

## 4. Confirmed Inconsistencies & Deficiencies Across Services

1. **Inconsistent Security Defaults**:
   Some emerging service skeletons omit comprehensive exception handling or default to permissive request matching rules (`permitAll()`) rather than explicit least-privilege security postures.
2. **Missing Container Packaging & Healthcheck Probes**:
   While `hyrrapp-notification-service`, `hyrrapp-billing-service`, and `hyrrapp-gateway` provide tuned multi-stage Dockerfiles with unprivileged user definitions, several extracted services lack standardized containerization manifests.
3. **Database Dependency Assumptions**:
   Developers occasionally assume all services need `spring-boot-starter-data-jpa` and PostgreSQL drivers, leading to bloated footprints in stateless routing or aggregation services.
4. **Environment Configuration Drift**:
   Varying property keys used for database pools, health probes, and Redis cluster failover between microservices.
5. **Absence of Reusable Service Scaffolding Tooling**:
   No automated, validated mechanism currently exists to generate a fresh, fully compliant microservice adhering to all HirrApp architecture standards in under 60 seconds.

---

## 5. Standardization Scope for Module 42

1. **Service Golden Path**: Complete lifecycle definition from domain boundary review to production deployment.
2. **Reusable Application Template (`services/templates/microservice-template`)**:
   - Complete, compilable Spring Boot 4.1 / Java 21 skeleton.
   - Externalized configuration (`application.yaml`, `application-test.yaml`, `application-prod.yaml`).
   - Standardized security configuration (JWT + internal HMAC auth filters).
   - Standardized health probes and observability configuration.
   - Production Dockerfile with Temurin 21 and unprivileged execution.
   - Comprehensive unit and integration test suite.
3. **Reusable Library Template (`services/templates/library-template`)**:
   - Standard reusable Java 21 library structure without fat-jar or web server overhead.
4. **Provisioning & Scaffolding Tooling (`scripts/provision-microservice.ps1`)**:
   - Script that safely clones and customizes the template for new domains with parameter validation.
5. **Automated Convention Verification (`scripts/validate-microservice-template.ps1`)**:
   - Verifies packaging, Maven reactor integration, compilation, test passing, and security baseline.

