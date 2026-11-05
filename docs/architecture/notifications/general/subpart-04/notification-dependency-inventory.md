# HirrApp Notification Service — Dependency Inventory & Ownership

## 1. Inventory Scope & Summary
This inventory covers all 141 resolved runtime, compile-time, and test dependencies of `hyrrapp-notification-service` as catalogued by CycloneDX SBOM (Schema v1.6).

- **Total Resolved Components:** 141 components.
- **Direct Application Dependencies:** 20 direct dependencies declared in `services/hyrrapp-notification-service/pom.xml`.
- **Packaging:** Executable Spring Boot JAR.
- **Frontend Dependencies:** 0 third-party runtime packages (pure vanilla ES6 modules).

---

## 2. Core Dependency Classification & Ownership

| Group ID | Artifact ID | Resolved Version | Scope | Function / Purpose | Ownership / Lead |
| :--- | :--- | :--- | :--- | :--- | :--- |
| `com.hyrrapp.services` | `hyrrapp-common` | `0.0.1-SNAPSHOT` | Compile | Shared communication, audit, tracing, security | Core Platform Team |
| `org.springframework.boot` | `spring-boot-starter-webmvc` | `4.1.1` | Compile | REST API runtime, Tomcat, Jackson JSON mapping | Notification Team |
| `org.springframework.boot` | `spring-boot-starter-data-jpa` | `4.1.1` | Compile | PostgreSQL persistence, HikariCP, Hibernate ORM | Database Reliability |
| `org.hibernate.orm` | `hibernate-core` | `7.4.5.Final` | Compile | JPA Entity mapping, query execution | Database Reliability |
| `org.postgresql` | `postgresql` | `42.7.10` | Runtime | PostgreSQL JDBC driver | Database Reliability |
| `org.springframework.boot` | `spring-boot-starter-security` | `4.1.1` | Compile | Authentication filters, authorization, RBAC | Security Engineering |
| `org.springframework.security`| `spring-security-core` | `7.1.1` | Compile | Core security abstractions | Security Engineering |
| `io.jsonwebtoken` | `jjwt-api` / `impl` / `jackson` | `0.12.6` | Compile/Runtime| JWT token signing, parsing, and claim validation | Security Engineering |
| `org.springframework.boot` | `spring-boot-starter-data-redis` | `4.1.1` | Compile | Redis connectivity, caching, rate limiting | Infrastructure Team |
| `io.lettuce` | `lettuce-core` | `7.5.2.RELEASE` | Compile | Reactive / pooled Redis driver | Infrastructure Team |
| `io.netty` | `netty-common` / `transport` / `handler` | `4.2.17.Final` | Compile | Network transport engine for Lettuce | Infrastructure Team |
| `org.apache.commons` | `commons-pool2` | `2.13.1` | Compile | Connection pool management for Redis | Infrastructure Team |
| `org.springframework.boot` | `spring-boot-starter-mail` | `4.1.1` | Compile | SMTP client, mime message generation | Notification Team |
| `jakarta.mail` | `jakarta.mail-api` | `2.1.5` | Compile | Mail API abstractions | Notification Team |
| `org.eclipse.angus` | `angus-mail` | `2.0.5` | Runtime | JavaMail reference implementation | Notification Team |
| `org.springframework.boot` | `spring-boot-starter-actuator` | `4.1.1` | Compile | Health probes, metrics, Prometheus exporter | SRE / Observability |
| `io.micrometer` | `micrometer-registry-prometheus` | `1.17.1` | Compile | Prometheus metrics formatting | SRE / Observability |
| `org.springframework.boot` | `spring-boot-starter-validation` | `4.1.1` | Compile | Jakarta Bean Validation, constraint checks | Core Platform Team |
| `org.hibernate.validator` | `hibernate-validator` | `9.0.1.Final` | Compile | JSR-380 validation engine | Core Platform Team |
| `org.projectlombok` | `lombok` | `1.18.36` | Provided | Compile-time code generation (getters/setters) | Developer Experience|
| `com.h2database` | `h2` | `2.4.240` | Runtime/Test | In-memory database for fast unit testing | QA / Test Engineering|
| `org.springframework.boot` | `spring-boot-starter-test` | `4.1.1` | Test | JUnit 6, Mockito, AssertJ, Spring TestContext | QA / Test Engineering|

---

## 3. Build & Governance Plugins

| Plugin Group | Plugin Name | Resolved Version | Phase / Goal | Governance Function |
| :--- | :--- | :--- | :--- | :--- |
| `org.apache.maven.plugins` | `maven-compiler-plugin` | `3.15.0` | Compile | Java 21 compilation with Lombok annotation processing |
| `org.apache.maven.plugins` | `maven-surefire-plugin` | `3.5.6` | Test | Unit and integration test execution |
| `org.apache.maven.plugins` | `maven-enforcer-plugin` | `3.5.0` | Validate | Enforces Java 21, Maven 3.8+, duplicate POM bans, and bans vulnerable libraries |
| `org.cyclonedx` | `cyclonedx-maven-plugin` | `2.9.1` | Package / makeBom | Generates CycloneDX 1.6 Software Bill of Materials |

---

## 4. Inventory Regeneration Procedure
To regenerate and verify the complete dependency tree:
```bash
./mvnw dependency:tree -f services/hyrrapp-notification-service/pom.xml
```
To regenerate the full machine-readable CycloneDX SBOM:
```bash
./mvnw cyclonedx:makeBom -f services/hyrrapp-notification-service/pom.xml
```
Output location:
`services/hyrrapp-notification-service/target/bom.json`
`services/hyrrapp-notification-service/target/classes/META-INF/sbom/application.cdx.json`

