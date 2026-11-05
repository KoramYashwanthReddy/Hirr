# MODULE 04: DEPENDENCY COMPATIBILITY ANALYSIS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 04 — Search Development Environment and Dependency Validation  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Third-Party Dependency Analysis

The external dependencies integrated into `services/hyrrapp-search-service` were audited for compatibility with Java 21 LTS and Spring Boot 4.1.1:

### A. OpenSearch Java Client (`opensearch-java:2.13.0`)
- **Transport Layer**: Powered by Apache `httpclient5:5.3.1` (`org.apache.hc.client5.http.impl.async.HttpAsyncClientBuilder`).
- **JSON Provider**: `jakarta.json:jakarta.json-api:2.1.3`.
- **Jackson Mapper**: Reuses Spring Boot's centrally managed `ObjectMapper` via `JacksonJsonpMapper`.
- **Verification Evidence**: Compiled cleanly and validated via unit mock tests in `OpenSearchHealthIndicatorTest.java`.

### B. JWT & Security Libraries (`jjwt:0.12.6`)
- `io.jsonwebtoken:jjwt-api:0.12.6`
- `io.jsonwebtoken:jjwt-impl:0.12.6` (runtime scope)
- `io.jsonwebtoken:jjwt-jackson:0.12.6` (runtime scope)
- **Compatibility**: JJWT 0.12.6 is fully compatible with Java 21; eliminates legacy `DatatypeConverter` JDK reflection warnings.

### C. Database Drivers
- `org.postgresql:postgresql:42.7.5` (runtime scope): Production PostgreSQL driver.
- `com.h2database:h2:2.4.240` (runtime scope): In-memory database with PostgreSQL mode (`MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE`) for zero-dependency test execution.

---

## 2. Dependency Convergence & Banned Dependencies Check

During the build of `hyrrapp-search-service`, the Maven Enforcer executed:
- **`RequireJavaVersion`**: [21, 22) -> Passed.
- **`RequireMavenVersion`**: [3.8.0,) -> Passed.
- **`BanDuplicatePomDependencyVersions`**: Passed.
- **`BannedDependencies`**:
  - No `log4j-core` 1.x or vulnerable Log4j 2.x versions.
  - No `commons-logging` (routed via SLF4J `jcl-over-slf4j`).
  - No conflicting `javax.servlet` or `javax.json` APIs.

---

## 3. Classpath Isolation Invariants

```
hyrrapp-search-service (Compile Classpath)
├── com.hyrrapp.services:hyrrapp-common (Internal Contracts, Correlation, Observability)
├── org.springframework.boot:spring-boot-starter-webmvc (Tomcat Embedded, Spring MVC)
├── org.springframework.boot:spring-boot-starter-data-jpa (Hibernate 7.4.5, HikariCP)
├── org.springframework.boot:spring-boot-starter-actuator (Spring Boot Health, Micrometer)
├── org.opensearch.client:opensearch-java:2.13.0 (OpenSearch Java 2.x Client)
│   ├── org.apache.httpcomponents.client5:httpclient5:5.3.1 (Async HTTP/2 Transport)
│   └── jakarta.json:jakarta.json-api:2.1.3 (Jakarta JSON-P 2.1)
└── io.jsonwebtoken:jjwt-api:0.12.6 (RFC 7519 HMAC-SHA256 Token Verification)
```

No circular dependencies, version shadowing, or binary incompatibilities were detected.

