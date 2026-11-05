# MODULE 03: DEPENDENCY COMPATIBILITY MATRIX

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Verified Dependency Matrix

The table below documents the verified dependencies integrated into `services/hyrrapp-search-service/pom.xml` and validated under Java 21 LTS and Spring Boot 4.1.1:

| Group ID | Artifact ID | Version | Scope | Verification Status | Purpose |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `org.opensearch.client` | `opensearch-java` | `2.13.0` | compile | Verified | Official OpenSearch Java 2.x high-level client |
| `org.apache.httpcomponents.client5` | `httpclient5` | `5.3.1` | compile | Verified | Asynchronous HTTP/2 and HTTP/1.1 transport provider |
| `jakarta.json` | `jakarta.json-api` | `2.1.3` | compile | Verified | Standard JSON-P API required by OpenSearch Java client |
| `org.springframework.boot` | `spring-boot-starter-webmvc` | `4.1.1` (parent) | compile | Verified | REST API controller runtime |
| `org.springframework.boot` | `spring-boot-starter-data-jpa` | `4.1.1` (parent) | compile | Verified | Relational projection repository management |
| `org.springframework.boot` | `spring-boot-starter-actuator` | `4.1.1` (parent) | compile | Verified | Production metrics and health monitoring |
| `org.springframework.boot` | `spring-boot-health` | `4.1.1` (parent) | compile | Verified | Health contributor interfaces (`HealthIndicator`) |
| `org.springframework.boot` | `spring-boot-starter-security` | `4.1.1` (parent) | compile | Verified | Filter-chain security and principal injection |
| `io.jsonwebtoken` | `jjwt-api` | `0.12.6` (aggregator) | compile | Verified | RFC 7519 JSON Web Token API |
| `io.jsonwebtoken` | `jjwt-impl` | `0.12.6` (aggregator) | runtime | Verified | JJWT cryptographic implementation |
| `io.jsonwebtoken` | `jjwt-jackson` | `0.12.6` (aggregator) | runtime | Verified | Jackson parser serialization for JJWT |
| `com.h2database` | `h2` | *(BOM managed)* | runtime | Verified | Fast in-memory database for unit/integration tests |
| `org.postgresql` | `postgresql` | *(BOM managed)* | runtime | Verified | Production PostgreSQL 16 JDBC driver |
| `org.projectlombok` | `lombok` | `1.18.36` | provided | Verified | Boilerplate generator (getters, setters, loggers) |

---

## 2. CycloneDX SBOM Verification

During the Maven build, the CycloneDX plugin automatically generates the software bill of materials:
- **Location**: `target/classes/META-INF/sbom/application.cdx.json`
- **Component Count**: Exactly 120 validated components in `hyrrapp-search-service`.
- **Enforcer Policy**: Passed all Apache Maven Enforcer dependency governance rules:
  - Java version: 21 LTS verified.
  - Maven version: 3.8.0+ verified.
  - Ban duplicate POM dependency versions: 0 duplicates.
  - Ban prohibited dependencies: 0 banned libraries detected.

---

## 3. Classpath Collision & Compatibility Analysis

1. **HttpClient 5 vs HttpClient 4**: OpenSearch Java 2.x uses `httpclient5` (`org.apache.hc.client5.http`). This does not collide with legacy Apache HttpClient 4 (`org.apache.http`), ensuring complete isolation if legacy transitive dependencies enter the classpath.
2. **Jackson Databind**: Reuses Spring Boot's centrally managed Jackson 2 (`jackson-databind`, `jackson-datatype-jsr310`). No version shadowing occurs.
3. **Jakarta JSON vs Javax JSON**: Standardized on Jakarta JSON API 2.1.3 (`jakarta.json.spi.JsonProvider`), ensuring 100% compatibility with Java 21 modular and classpath configurations.

