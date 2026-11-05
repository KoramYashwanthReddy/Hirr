# HirrApp Notification Service — Module 47 Software Supply-Chain Baseline

## 1. Overview & Architecture Discovery
HirrApp Notification & Delivery microservice operates within a Maven multi-module services reactor under `services/pom.xml` (`hyrrapp-services-aggregator`), while also preserving backward-compatibility with the root monolithic `pom.xml`.

The service architecture consists of:
- **Language Baseline:** Java 21 LTS (`21.0.12, Oracle Corporation`).
- **Build Tool:** Apache Maven 3.9.16 via Maven Wrapper (`mvnw.cmd` / `mvnw`).
- **Core Frameworks:**
  - Spring Boot 4.1.1 (Spring Framework 7.0.9, Spring Security 7.1.1, Spring Data JPA 4.1.1).
  - Hibernate 7.4.5.Final.
  - Lettuce 7.5.2.RELEASE / Netty 4.2.17.Final.
  - JJWT (io.jsonwebtoken) 0.12.6.
  - PostgreSQL Driver 42.7.10.
  - CycloneDX Maven Plugin 2.9.1.
  - Maven Enforcer Plugin 3.5.0.
- **Frontend Architecture:**
  - Vanilla HTML5, CSS3, and JavaScript (ES Modules).
  - Packaged via Spring Boot static resource mapping into `/static`.
  - Zero third-party npm runtime dependencies, eliminating npm supply-chain injection vectors.
- **Container Baseline:**
  - Alpine Linux base image: `eclipse-temurin:21-jre-alpine`.
  - Isolated non-root service account (`USER 10001:10001`, `hyrrapp:hyrrapp`).
  - Read-only container root readiness with native healthcheck probing `/actuator/health/liveness`.

---

## 2. Assessment Scope
The supply-chain security audit spans:
1. **Direct & Transitive Java Dependencies:** 141 resolved components catalogued via CycloneDX SBOM.
2. **Build Plugins & Build-Time Dependencies:** Maven Compiler (3.15.0), Maven Surefire (3.5.6), CycloneDX (2.9.1), Maven Enforcer (3.5.0).
3. **Frontend Assets:** `frontend/` directory, static files, service worker (`sw.js`).
4. **Container Image Hardening:** Multi-stage Dockerfile, user permissions, JVM cgroup flags.
5. **CI/CD Automation:** GitHub Actions workflows (`.github/workflows/microservices-ci.yml`, `ci-cd.yml`).

---

## 3. Existing Security Controls & Gaps Identified

### Existing Controls
- Strict least-privilege token usage in CI (`permissions: contents: read`).
- Non-root container execution (`USER 10001:10001`).
- SBOM generation via CycloneDX plugin.
- Container image vulnerability scanning configured via Trivy GitHub Action (`aquasecurity/trivy-action@0.28.0`).

### Gaps Identified & Remediated
- **Gap 1 (Enforcement Missing):** No automated dependency governance enforcer was configured to prevent introduction of banned or vulnerable legacy libraries (e.g. Log4Shell Log4j 2.x, old SnakeYAML 1.x, vulnerable commons-collections).
  - *Remediation:* Configured `maven-enforcer-plugin:3.5.0` in `services/pom.xml` with rules for Java 21, Maven 3.8+, duplicate POM detection, and banned vulnerable dependencies.
- **Gap 2 (Deprecated Serializer):** `GenericJackson2JsonRedisSerializer` in Spring Data Redis 4.1.x had deprecation warnings with potential polymorphic type typing risks.
  - *Remediation:* Replaced with standard `RedisSerializer.json()`.
- **Gap 3 (SBOM Validation Absent in CI):** CycloneDX BOM was generated but its file integrity and schema version were not formally validated in the pipeline.
  - *Remediation:* Added automated validation step in `microservices-ci.yml` verifying `bomFormat == CycloneDX` and `specVersion == 1.6`.
- **Gap 4 (Formal Exception Register Missing):** Suppressions and vulnerability disposition lacked an audit-ready register.
  - *Remediation:* Established `services/dependency-check-suppression.xml`, `.trivyignore`, and vulnerability management documentation.

