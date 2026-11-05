# MODULE 04: SPRING BOOT AND FRAMEWORK COMPATIBILITY

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 04 — Search Development Environment and Dependency Validation  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Spring Boot Version Baseline

- **Parent POM**: `org.springframework.boot:spring-boot-starter-parent:4.1.1`
- **Aggregator**: `com.hyrrapp.services:hyrrapp-services-aggregator:0.0.1-SNAPSHOT`
- **Subsystem Under Test**: `hyrrapp-search-service:0.0.1-SNAPSHOT`

---

## 2. Spring Subsystem Compatibility Matrix

| Spring Subsystem | Managed Artifact | Resolved Version | Verification Evidence | Compatibility Assessment |
| :--- | :--- | :--- | :--- | :--- |
| **Spring Core / Context** | `spring-context` | `7.0.x` (Boot 4.1.1) | App startup & bean injection | 100% Compatible |
| **Spring Web MVC** | `spring-boot-starter-webmvc` | `4.1.1` | MockMvc integration tests (8/8 pass) | 100% Compatible |
| **Spring Data JPA** | `spring-boot-starter-data-jpa` | `4.1.1` | Repository queries & entity mappings | 100% Compatible |
| **Hibernate Core** | `org.hibernate.orm:hibernate-core` | `7.4.5.Final` | H2Dialect & PostgreSQL initialization | 100% Compatible |
| **Spring Security** | `spring-boot-starter-security` | `4.1.1` | `SearchJwtAuthenticationFilter`, `InternalSearchAuthFilter` | 100% Compatible |
| **Spring Boot Actuator** | `spring-boot-starter-actuator` | `4.1.1` | `/actuator/health`, `/actuator/info` | 100% Compatible |
| **Spring Boot Health SPI** | `spring-boot-health` | `4.1.1` | `OpenSearchHealthIndicator` SPI | 100% Compatible |
| **Spring Boot Validation** | `spring-boot-starter-validation` | `4.1.1` | JSR-380 `@NotNull`, `@Size` validation | 100% Compatible |
| **Connection Pooling** | `com.zaxxer:HikariCP` | `6.x` | HikariPool-1 lifecycle in tests | 100% Compatible |

---

## 3. Notable Architectural Observations

1. **Spring Boot Health Package Restructuring**:
   - In Spring Boot 4.x / `spring-boot-health`, the health indicator SPI resides in `org.springframework.boot.health.contributor.HealthIndicator` and `org.springframework.boot.health.contributor.Health`, rather than the legacy `org.springframework.boot.actuate.health` package.
   - `OpenSearchHealthIndicator.java` was explicitly built with `org.springframework.boot.health.contributor.*` imports, adhering to the enterprise standard used across `hyrrapp-common`.
2. **Graceful Shutdown**:
   - `server.shutdown: graceful` and `spring.lifecycle.timeout-per-shutdown-phase: 30s` allow inflight search queries to complete cleanly before terminating container sockets.
3. **No WebFlux Collision**:
   - `hyrrapp-search-service` exclusively uses `spring-boot-starter-webmvc`. No conflicting reactive Netty dependencies are present on the classpath.

