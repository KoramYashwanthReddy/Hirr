# HirrApp Module 45: Build, Deployment & Rollback Acceptance Report

## 1. Build Verification & Artifact Generation

HirrApp's build and packaging mechanisms were audited and verified using Maven 3.9+ and OpenJDK 21.

### 1.1 Verified Production Build Units

| Build Unit | Reactor POM | Artifact Generated | Artifact Size | Packaging Format | Software Bill of Materials (SBOM) |
|---|---|---|:---:|:---:|:---:|
| **HirrApp Core Monolith** | `pom.xml` | `target/hyrrapp.jar` | ~95.8 MB | Standalone Executable Fat JAR | CycloneDX v1.6 (`application.cdx.json`) |
| **Monolith Backup Binary** | `pom.xml` | `target/hyrrapp.jar.original` | ~49.8 MB | Standard JAR without dependencies | Embedded in Maven target |
| **Applications Service** | `services/pom.xml` | `hyrrapp-applications-service.jar` | ~48.0 MB | Standalone Executable Fat JAR | Attached per microservice |
| **Jobs Service** | `services/pom.xml` | `hyrrapp-jobs-service.jar` | ~49.0 MB | Standalone Executable Fat JAR | Attached per microservice |
| **HirrApp Common Library** | `services/pom.xml` | `hyrrapp-common.jar` | ~1.2 MB | Reusable Classpath Dependency | Shared library |

### 1.2 Container Definition & Hardening

* **Base Image:** `eclipse-temurin:21-jre-alpine` (minimal CVE surface, hardened Alpine Linux).
* **Process Privilege:** Runs as non-root user `appuser` (`USER 10001:10001`).
* **Memory Limits:** JVM ergonomics configured with `-XX:+UseG1GC -XX:MaxRAMPercentage=75.0`.
* **Graceful Termination:** Spring Boot `server.shutdown=graceful` and `timeout-per-shutdown-phase=30s` guarantees in-flight HTTP requests and outbox transactions complete cleanly on `SIGTERM`.

---

## 2. Deployment Architecture & Independence Reality

* **Monolithic Release Independence:** The core application (`target/hyrrapp.jar`) is **100% independently deployable**. It embeds all recruitment workflows, ATS controllers, dynamic form engines, security filters, and database migration routines.
* **Microservices Deployment Limitation:** Although `hyrrapp-applications-service` and `hyrrapp-jobs-service` can be packaged into executable fat JARs, **they cannot be deployed independently in production**.
  - Both candidate services share the single underlying `HyrrApp` PostgreSQL database tables.
  - Deploying a new version of `hyrrapp-jobs-service` while running an older version of the monolith introduces schema divergence risks unless both artifacts are deployed concurrently in lockstep.
  - Release governance mandates that HirrApp must be deployed as a **Modular Monolith** until autonomous databases are provisioned for candidate services.

---

## 3. Rollback Runbook & Safety Constraints

### 3.1 Binary Artifact Rollback Procedure

In the event of an operational regression in production:
1. Revert container image tag to previous release tag (e.g. `v1.4.0` &rarr; `v1.3.9`).
2. If running standalone JAR, replace `target/hyrrapp.jar` with preserved backup artifact `target/hyrrapp.jar.original` and restart systemd service.
3. Verify readiness probe `/actuator/health/readiness` returns HTTP 200 before shifting ingress traffic.

### 3.2 Non-Destructive Database Rollback Invariant

* **Zero Down-Migrations:** Down-migrations (`DROP TABLE`, `ALTER TABLE ... DROP COLUMN`) are strictly prohibited in production.
* **Expand-Contract Compatibility:** Because migrations V91–V109 follow the non-destructive expand-contract pattern, previous binary versions remain backward-compatible with the expanded schema.
* **Data Safety:** Preserves PostgreSQL port `5432` and production candidate submission records without data loss.

