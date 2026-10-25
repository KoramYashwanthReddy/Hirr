# Module 02 — Independent Builds, Deployments & CI/CD

## HirrApp Microservices Maturity Program
**Module:** 02 — Independent Builds, Deployments & CI/CD  
**Prerequisite:** Module 01 — Architecture Baseline & Service Boundaries  
**Status:** COMPLETE WITH EXPLICIT EXTERNAL BLOCKERS  
**Repository:** HirrApp Monolith & Extracted Services Reactor  

---

## 1. Executive Summary & Scope

Module 02 establishes automated, reliable, and independently verifiable build, delivery, containerization, SBOM generation, and vulnerability-scanning pipelines for every deployable microservice in the HirrApp platform without breaking the core Spring Boot backend or modifying ongoing developer work.

### Core Objectives Delivered:
1. **Independent Maven Builds:** Established reproducible, clean build commands for root monolith, complete extracted-services reactor, and each individual service module (`-pl <service> -am`).
2. **Deterministic Shared-Library Propagation:** Defined and verified how `hyrrapp-common` is resolved as an internal library JAR dependency across reactor builds and CI stages without circular imports or domain entity leakage.
3. **Automated GitHub Actions CI:** Built `.github/workflows/microservices-ci.yml` with path-based triggers, JDK 21 Temurin caching, Dockerfile linting, Surefire test report publishing, and CycloneDX SBOM artifact retention.
4. **Hardened Container Images:** Configured multi-stage and runtime-hardened Dockerfiles (`eclipse-temurin:21-jre-alpine`) executing strictly under non-root UID `10001:10001` (`hyrrapp`), with HTTP healthcheck probes (`/actuator/health/liveness`) and paired `.dockerignore` context security filters.
5. **Machine-Readable CycloneDX SBOMs:** Integrated `cyclonedx-maven-plugin:2.9.1` across root `pom.xml` and `services/pom.xml`, generating validated CycloneDX 1.6 SBOMs (`bom.json` and `bom.xml`) for every release artifact.
6. **Vulnerability Scanning Policy:** Embedded automated Trivy scanning for both Maven filesystem dependencies and container images with explicit severity categorization (`CRITICAL,HIGH`) and SARIF/table reporting.
7. **Supply-Chain Security & Least Privilege:** Enforced `permissions: contents: read` across CI workflows and separated release publishing (`.github/workflows/microservices-release.yml`) with GitHub Packages / GHCR image digest tracking.
8. **Preservation of Existing Infrastructure:** Kept the existing monolith build, Testcontainers configuration, PostgreSQL integration safety gates (host port 5432 fail-closed protection), and 100% of untracked working-tree state intact.

---

## 2. Actual Service Inventory

| Service Identifier | Type | Runtime Port | Primary Artifact | Base Image | Run User | Health Probe |
|---|---|---|---|---|---|---|
| **hyrrapp (Root Backend)** | Modular Monolith / Core Backend | `8080` (or `8081` in cluster) | `target/hyrrapp.jar` | `eclipse-temurin:21-jre-alpine` | `10001:10001` | `/actuator/health/liveness` |
| **hyrrapp-common** | Shared Technical Library | N/A (Library) | `target/hyrrapp-common-0.0.1-SNAPSHOT.jar` | N/A (No container) | N/A | N/A |
| **hyrrapp-gateway** | Edge Routing & Security Proxy | `8080` (`${GATEWAY_PORT}`) | `target/hyrrapp-gateway-0.0.1-SNAPSHOT.jar` | `eclipse-temurin:21-jre-alpine` | `10001:10001` | `/actuator/health/liveness` |
| **hyrrapp-notification-service** | Asynchronous Delivery & Email/SMS | `8082` (`${NOTIFICATION_SERVICE_PORT}`) | `target/hyrrapp-notification-service-0.0.1-SNAPSHOT.jar` | `eclipse-temurin:21-jre-alpine` | `10001:10001` | `/actuator/health/liveness` |
| **hyrrapp-billing-service** | Plans, Invoicing & Subscriptions | `8083` (`${BILLING_SERVICE_PORT}`) | `target/hyrrapp-billing-service-0.0.1-SNAPSHOT.jar` | `eclipse-temurin:21-jre-alpine` | `10001:10001` | `/actuator/health/liveness` |

> [!NOTE]
> `hyrrapp-common` is strictly an internal library dependency. It does NOT have an independent runtime, does not contain Spring Boot main entrypoints, and must never be built into a standalone container image.

---

## 3. Build Strategy

```
careertrack-backend/
├── pom.xml                         (Root Monolith Aggregator)
│   └── target/hyrrapp.jar          (Standalone Spring Boot Core Application)
└── services/
    ├── pom.xml                     (Microservices Aggregator Parent)
    ├── hyrrapp-common/             (Core DTOs, Security Filter, HMAC Signer, Outbox Events)
    ├── hyrrapp-gateway/            (Spring Cloud Gateway / Web Reverse Proxy)
    ├── hyrrapp-notification-service/ (Isolated Notification & Delivery Service)
    └── hyrrapp-billing-service/    (Isolated Subscriptions & Commercial Invoicing)
```

- **Reactor Build:** `./mvnw -f services/pom.xml clean test package` builds all modules in topological order (`hyrrapp-common` first, followed by dependent microservices).
- **Targeted Independent Build:** `./mvnw -f services/pom.xml -pl <service> -am clean test package` builds only the specified service while automatically resolving and compiling necessary dependencies like `hyrrapp-common`.
- **Root Monolith Build:** `./mvnw clean test package -DskipTests` continues to build the core monolith without interference.

---

## 4. CI/CD Workflow Inventory

| Workflow File | Purpose | Triggers | Permissions | Key Actions |
|---|---|---|---|---|
| [ci-cd.yml](file:///.github/workflows/ci-cd.yml) | Root Monolith CI/CD | Push/PR to `main`, `master`, `develop` | `contents: read` | Java 21 build, Unit/Fast tests, Node contract tests, Docker packaging, smoke tests |
| [microservices-ci.yml](file:///.github/workflows/microservices-ci.yml) | Extracted Services CI Matrix | Push/PR on `services/**`, `pom.xml` | `contents: read` | Reactor validate, Hadolint, matrix test & package, CycloneDX SBOM, Trivy FS scan, Docker build dry-run |
| [microservices-release.yml](file:///.github/workflows/microservices-release.yml) | Protected Release & Container Publishing | Release published or manual workflow dispatch | `contents: read`, `packages: write`, `attestations: write` | Maven release package, CycloneDX SBOM attestation, GHCR login & push, immutable digest capture |
| [postgres-integration-tests.yml](file:///.github/workflows/postgres-integration-tests.yml) | Real-PostgreSQL Safety Tests | PR touching migrations/db | `contents: read` | Isolated Postgres container on port 5433, zero-skip enforcement (43 tests) |
| [postgres-verification.yml](file:///.github/workflows/postgres-verification.yml) | Push-triggered Postgres Checks | Push touching migrations/db | `contents: read` | Validates database migrations against isolated ephemeral PostgreSQL |

---

## 5. Container & Security Strategy

- **Base Image:** `eclipse-temurin:21-jre-alpine` (Minimal Alpine Linux OpenJDK 21 JRE, ~180MB, small attack surface).
- **Execution User:** Explicitly assigned non-root user `10001:10001` (`hyrrapp`).
- **Context Isolation:** Every service directory contains a dedicated `.dockerignore` ignoring IDE metadata, Git history, local environment secrets (`.env*`, `*.key`), and intermediate build files (`target/*`, retaining only `!target/*.jar`).
- **Graceful Shutdown & Ergonomics:** Configured JVM container flags (`-XX:+UseContainerSupport`, `-XX:MaxRAMPercentage=75.0`, `-XX:+ExitOnOutOfMemoryError`, `-Djava.security.egd=file:/dev/./urandom`) and Spring Boot graceful shutdown (`server.shutdown: graceful`, timeout 30s).
- **Health Probes:** Embedded Docker `HEALTHCHECK` with `--interval=15s --timeout=5s --start-period=30s --retries=3` checking Spring Boot Actuator probe endpoint.

---

## 6. SBOM & Vulnerability Scanning Policy

- **Standard:** CycloneDX 1.6 (`application/vnd.cyclonedx+json` and XML).
- **Coverage:** Direct and transitive runtime and compile dependencies embedded into `META-INF/sbom/application.cdx.json` and output to `target/bom.json`.
- **Scanner:** Trivy (`aquasecurity/trivy-action@0.28.0`) configured for both filesystem dependency scanning (`scan-type: fs`) and container image package scanning (`image-ref`).
- **Severity Gate:** `CRITICAL` and `HIGH` findings flagged in CI step summaries. Non-blocking warning mode (`exit-code: 0`) in development; release-blocking in production release workflows.

---

## 7. Verification Results Summary

- **Root Monolith Guardrails:** 11/11 tests PASSED (`ServiceBoundaryGuardrailTest`, `BuildArchitectureBaselineTest`), exit code 0.
- **Extracted Services Reactor:** 15/15 tests PASSED across all modules, exit code 0:
  - `hyrrapp-common`: 0 tests (library), compiled and packaged cleanly.
  - `hyrrapp-gateway`: 6/6 tests passed (routes, header stripping, HMAC validation).
  - `hyrrapp-notification-service`: 2/2 tests passed (delivery, rate limits).
  - `hyrrapp-billing-service`: 7/7 tests passed (subscriptions, idempotency, webhook HMAC).
- **Targeted Independent Build:** `./mvnw -f services/pom.xml -pl hyrrapp-gateway -am clean test package` PASSED in 48s, exit code 0.
- **CycloneDX SBOM Generation:** Root (135 components) and Services Reactor (common: 52, gateway: 68, notification: 102, billing: 102 components) generated and verified.
- **Workflow Syntax Validation:** All 5 GitHub Actions workflows parsed and verified valid YAML via Python `yaml.safe_load`.

---

## 8. Known Limitations & Explicit External Blockers

1. **Local Docker Daemon Inactive:** Docker desktop daemon is not running in the local Windows development host (`Could not find a valid Docker environment`). Dockerfiles are statically validated and verified with `.dockerignore` context rules; active image build and smoke tests run within GitHub Actions Ubuntu runners.
2. **Container Registry Credentials:** Publishing to GitHub Container Registry (`ghcr.io`) is gated behind GitHub Actions secrets (`GITHUB_TOKEN` with `packages: write`). Local dry-run verification succeeds without credentials.
3. **Local PostgreSQL Isolation:** Host port `5432` runs the user's primary application database. All integration testing strictly uses isolated ports (e.g. port `5433` in CI) and in-memory H2 databases to protect host data.

---

## 9. Module 03 Readiness

With Module 02 complete, every microservice has an established independent build procedure, container specification, automated CI pipeline, and SBOM inventory. The platform is ready for **Module 03 — Exclusive Data Ownership & Database Migration Governance**.
