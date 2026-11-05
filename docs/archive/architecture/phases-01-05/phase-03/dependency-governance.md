# Module 03 — Dependency Governance

> **Module:** 03 — Independent Service Build System, Maven Multi-Module Structure & Deployable Artifact Separation  
> **Date:** 2026-10-30  
> **Status:** VERIFIED (Dependency Architecture Formalized & Enforced)  
> **Prerequisites:** Module 01 (Architecture Audit), Module 02 (Service Boundaries)

---

## 1. Governance Objectives

Dependency governance in HirrApp ensures reproducible builds, prevents dependency convergence conflicts, enforces enterprise application security, and eliminates unintentional coupling across microservices.

The dependency architecture is grounded in three pillars:
1. **Centralized Platform BOM:** All Spring Framework, Hibernate, Jackson, and database driver versions are managed strictly through `spring-boot-starter-parent:4.1.1`.
2. **Aggregator Dependency Management:** Internal libraries (`hyrrapp-common`) and third-party utility standards (JJWT, Lombok) are managed via `<dependencyManagement>` in `services/pom.xml`.
3. **Decoupled Service Scope:** Service modules declare only domain-relevant starters without hardcoding third-party versions.

---

## 2. Version Governance Matrix

### 2.1 Core Platform Coordinates

| Coordinate | Version | Managing POM | Enforcement Mechanism |
|---|---|---|---|
| Java | 21 (LTS) | Root & Services Aggregator | `<java.version>21</java.version>`, `<release>21</release>` |
| Spring Boot Parent | 4.1.1 | Root & Services Aggregator | `<parent>` declaration |
| Spring Framework | 6.2.x (via Boot 4.1.1) | Spring Boot Starter Parent | Inherited BOM |
| Maven Compiler Plugin | 3.15.0 | Services Aggregator | `<pluginManagement>` |
| Maven Surefire Plugin | 3.5.6 | Services Aggregator | `<pluginManagement>` with `<forkCount>0</forkCount>` |
| CycloneDX Plugin | 2.9.1 | Root & Services Aggregator | Standardized SBOM 1.6 generation |
| Maven Wrapper | 3.9.16 | Repository-wide | `.mvn/wrapper/maven-wrapper.properties` |

### 2.2 Application Dependency Governance

| Dependency | Group / Artifact ID | Governed Version | Scope | Managing Location |
|---|---|---|---|---|
| HirrApp Common | `com.hyrrapp.services:hyrrapp-common` | `0.0.1-SNAPSHOT` | `compile` | `services/pom.xml` `<dependencyManagement>` |
| Lombok | `org.projectlombok:lombok` | `1.18.36` | `provided` | `services/pom.xml` property `<lombok.version>` |
| JJWT API | `io.jsonwebtoken:jjwt-api` | `0.12.6` | `compile` | `services/pom.xml` `<dependencyManagement>` |
| JJWT Implementation | `io.jsonwebtoken:jjwt-impl` | `0.12.6` | `runtime` | `services/pom.xml` `<dependencyManagement>` |
| JJWT Jackson | `io.jsonwebtoken:jjwt-jackson` | `0.12.6` | `runtime` | `services/pom.xml` `<dependencyManagement>` |
| PostgreSQL Driver | `org.postgresql:postgresql` | Managed by Boot | `runtime` | Spring Boot Starter Parent BOM |
| H2 In-Memory DB | `com.h2database:h2` | Managed by Boot | `runtime` / `test` | Spring Boot Starter Parent BOM |
| Testcontainers PG | `org.testcontainers:postgresql` | `1.20.4` | `test` | Root `pom.xml` (monolith testing) |

---

## 3. Dependency Sanitation Audit: Removal of Redundant Explicit Versions

During the Module 03 repository audit, an explicit `<version>4.1.1</version>` declaration was discovered on `spring-boot-health` across 16 POM files:
- Root `pom.xml`
- All 15 child modules in `services/` (`hyrrapp-common`, `hyrrapp-gateway`, `hyrrapp-notification-service`, etc.)

### Analysis & Resolution
Because both root and service POMs inherit from `spring-boot-starter-parent:4.1.1`, the `spring-boot-health` dependency is already managed at version `4.1.1` by the Spring Boot BOM. Having hardcoded `<version>` tags in child declarations creates a significant maintenance hazard: any future parent upgrade would fail to update `spring-boot-health`, leading to version mismatch and runtime classloader conflicts.

**Corrective Action Taken:**
The redundant `<version>4.1.1</version>` lines were safely removed from all 16 POMs. Both build trees were re-verified via clean packaging, confirming that Maven resolves the identical `4.1.1` version from the BOM while restoring single-source-of-truth version management.

---

## 4. Architectural Rules for Microservice Dependencies

| Rule ID | Name | Rule Specification | Verification Gate |
|---|---|---|---|
| **DG-01** | **No Cross-Service Dependencies** | A microservice POM must never include another microservice POM as a dependency. Module dependencies must only target `hyrrapp-common`. | Build architecture guardrail tests |
| **DG-02** | **Zero Persistence in Common** | `hyrrapp-common` must never contain `spring-boot-starter-data-jpa`, Hibernate dependencies, `@Entity` classes, or `@Repository` interfaces. | Module 06 invariant tests |
| **DG-03** | **No Broker Drivers in Common** | Messaging broker implementations (Redis, Kafka, RabbitMQ) must remain inside the consuming service (e.g., `hyrrapp-gateway`, `hyrrapp-messaging-service`). | POM inspection |
| **DG-04** | **Runtime Database Drivers** | JDBC drivers (`postgresql`, `h2`) must always be declared with `<scope>runtime</scope>`, preventing direct driver class imports into service business logic. | CI dependency checks |
| **DG-05** | **Test Isolation** | Test libraries (`spring-boot-starter-test`, `spring-security-test`, `testcontainers`) must be strictly scoped to `<scope>test</scope>`. | Maven assembly packaging audit |
| **DG-06** | **Consistent JWT Stack** | Services requiring JWT authentication must declare only `jjwt-api` in `compile` scope; `jjwt-impl` and `jjwt-jackson` must remain in `runtime` scope. | POM inspection |
| **DG-07** | **Provided Annotation Processors** | Code generation tools (`lombok`) must use `<scope>provided</scope>` and be declared in the compiler plugin's `<annotationProcessorPaths>`. | Compiler configuration |

---

## 5. Plugin Management Configuration

Plugin management is centralized in `services/pom.xml` to ensure identical build behavior across all microservices:

```xml
<pluginManagement>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-compiler-plugin</artifactId>
            <version>3.15.0</version>
            <configuration>
                <release>21</release>
                <annotationProcessorPaths>
                    <path>
                        <groupId>org.projectlombok</groupId>
                        <artifactId>lombok</artifactId>
                        <version>${lombok.version}</version>
                    </path>
                </annotationProcessorPaths>
            </configuration>
        </plugin>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-surefire-plugin</artifactId>
            <version>3.5.6</version>
            <configuration>
                <forkCount>0</forkCount>
            </configuration>
        </plugin>
        <plugin>
            <groupId>org.cyclonedx</groupId>
            <artifactId>cyclonedx-maven-plugin</artifactId>
            <version>2.9.1</version>
            <configuration>
                <projectType>application</projectType>
                <schemaVersion>1.6</schemaVersion>
                <includeBomSerialNumber>true</includeBomSerialNumber>
                <outputFormat>all</outputFormat>
                <outputName>bom</outputName>
            </configuration>
        </plugin>
    </plugins>
</pluginManagement>
```

### In-Process Test Execution (`forkCount=0`)
Surefire is configured with `<forkCount>0</forkCount>` in both root and services builds. This executes tests within the active JVM, avoiding Windows-specific child JVM process spawning overhead and firewall/security agent interference during automated test execution.

---

## 6. Software Bill of Materials (SBOM) & Security Scanning

In compliance with enterprise supply-chain security standards (NIST SP 800-218 and Executive Order 14028):
1. **CycloneDX 1.6 SBOM Generation:** Every service build executes `cyclonedx:makeAggregateBom` (or `makeBom`), producing standard JSON and XML SBOMs:
   - Path: `services/<service>/target/bom.json`
   - Path: `services/<service>/target/classes/META-INF/sbom/application.cdx.json`
   - Embedded directly in the final JAR artifact for runtime provenance verification.
2. **Automated Vulnerability Scanning:** The CI pipeline (`microservices-ci.yml`) executes Aqua Security Trivy scans on the dependency graph of each service, rejecting builds with unmitigated `CRITICAL` or `HIGH` vulnerabilities.
