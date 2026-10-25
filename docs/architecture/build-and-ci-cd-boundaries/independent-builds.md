# HirrApp Independent Builds Architecture & Guide

## 1. Overview & Principles

In the HirrApp microservices migration, build independence is defined by four core architectural criteria:
1. **Clean Checkout Reproducibility:** A developer or CI runner can check out the repository and build any single microservice without having to run full monolith compilation or unrelated test suites.
2. **Deterministic Internal Library Resolution:** Services share common protocol DTOs and security interceptors via `hyrrapp-common`. The build toolchain must automatically build or resolve dependent libraries without requiring external snapshot publishing to an ad-hoc artifactory.
3. **Classpath Isolation:** No microservice may have another microservice's domain entities, controllers, or repositories on its runtime classpath.
4. **Predictable Artifact Generation:** Each build produces a standalone, self-contained Spring Boot executable JAR in its local `target/` directory with embedded nested dependencies in `BOOT-INF/`.

---

## 2. Service Build Topology

```
careertrack-backend/
├── pom.xml                                     <-- Root Monolith POM
│   └── target/hyrrapp.jar
└── services/
    ├── pom.xml                                 <-- Microservices Aggregator & Parent POM
    ├── hyrrapp-common/                         <-- Shared Technical Library (JAR)
    ├── hyrrapp-gateway/                        <-- API Gateway Service (Executable JAR)
    ├── hyrrapp-notification-service/           <-- Notification Service (Executable JAR)
    └── hyrrapp-billing-service/                <-- Billing Service (Executable JAR)
```

### Dependency Graph

```mermaid
graph TD
    Parent["services/pom.xml (Parent POM)"] --> Common["hyrrapp-common (Library)"]
    Parent --> Gateway["hyrrapp-gateway (Service)"]
    Parent --> Notification["hyrrapp-notification-service (Service)"]
    Parent --> Billing["hyrrapp-billing-service (Service)"]

    Common -.->|compile dependency| Gateway
    Common -.->|compile dependency| Notification
    Common -.->|compile dependency| Billing

    Gateway x-.-x|FORBIDDEN| Notification
    Gateway x-.-x|FORBIDDEN| Billing
    Notification x-.-x|FORBIDDEN| Billing
```

---

## 3. Exact Reproducible Build Commands

### A. Root Application (Monolith)

The root application remains the core platform backend and is built using the root Maven wrapper:

```bash
# Validate Maven configuration
./mvnw validate

# Compile main and test sources
./mvnw test-compile

# Run unit tests and package standalone executable JAR
./mvnw clean test package

# Fast packaging (skipping tests during container builder phase)
./mvnw package -DskipTests

# Generate CycloneDX 1.6 SBOM
./mvnw cyclonedx:makeBom -DskipTests
```
- **Output Artifact:** `target/hyrrapp.jar`
- **SBOM Artifact:** `target/bom.json` and `target/bom.xml`

---

### B. Complete Microservices Reactor

When building or testing all extracted services in topological order:

```bash
# Validate reactor configuration
./mvnw -f services/pom.xml validate

# Clean, compile, test, and package all services and libraries
./mvnw -f services/pom.xml clean test package

# Fast packaging without test execution
./mvnw -f services/pom.xml package -DskipTests

# Generate CycloneDX SBOMs for all modules
./mvnw -f services/pom.xml cyclonedx:makeBom -DskipTests
```
- **Execution Order:**
  1. `hyrrapp-services-aggregator` (Parent POM)
  2. `hyrrapp-common` (Library JAR)
  3. `hyrrapp-gateway` (Executable JAR)
  4. `hyrrapp-notification-service` (Executable JAR)
  5. `hyrrapp-billing-service` (Executable JAR)

---

### C. Individual Service Independent Builds

To build and test a single service independently from a clean checkout, use Maven's `-pl` (project list) and `-am` (also-make) flags. The `-am` flag automatically compiles dependent internal modules (such as `hyrrapp-common`) without building other unrelated microservices.

#### 1. API Gateway Service (`hyrrapp-gateway`)

```bash
# Test and package hyrrapp-gateway only
./mvnw -f services/pom.xml -pl hyrrapp-gateway -am clean test package

# Fast packaging
./mvnw -f services/pom.xml -pl hyrrapp-gateway -am package -DskipTests

# Generate SBOM for gateway
./mvnw -f services/pom.xml -pl hyrrapp-gateway cyclonedx:makeBom -DskipTests
```
- **Resolved Modules:** `hyrrapp-common`, `hyrrapp-gateway` (excludes notification & billing)
- **Output Artifact:** `services/hyrrapp-gateway/target/hyrrapp-gateway-0.0.1-SNAPSHOT.jar`
- **Output SBOM:** `services/hyrrapp-gateway/target/bom.json` (68 components)
- **Verified Tests:** 6 unit & architecture tests pass

#### 2. Notification Service (`hyrrapp-notification-service`)

```bash
# Test and package hyrrapp-notification-service only
./mvnw -f services/pom.xml -pl hyrrapp-notification-service -am clean test package

# Fast packaging
./mvnw -f services/pom.xml -pl hyrrapp-notification-service -am package -DskipTests

# Generate SBOM for notification service
./mvnw -f services/pom.xml -pl hyrrapp-notification-service cyclonedx:makeBom -DskipTests
```
- **Resolved Modules:** `hyrrapp-common`, `hyrrapp-notification-service`
- **Output Artifact:** `services/hyrrapp-notification-service/target/hyrrapp-notification-service-0.0.1-SNAPSHOT.jar`
- **Output SBOM:** `services/hyrrapp-notification-service/target/bom.json` (102 components)
- **Verified Tests:** 2 delivery & rate-limiting tests pass

#### 3. Billing & Subscriptions Service (`hyrrapp-billing-service`)

```bash
# Test and package hyrrapp-billing-service only
./mvnw -f services/pom.xml -pl hyrrapp-billing-service -am clean test package

# Fast packaging
./mvnw -f services/pom.xml -pl hyrrapp-billing-service -am package -DskipTests

# Generate SBOM for billing service
./mvnw -f services/pom.xml -pl hyrrapp-billing-service cyclonedx:makeBom -DskipTests
```
- **Resolved Modules:** `hyrrapp-common`, `hyrrapp-billing-service`
- **Output Artifact:** `services/hyrrapp-billing-service/target/hyrrapp-billing-service-0.0.1-SNAPSHOT.jar`
- **Output SBOM:** `services/hyrrapp-billing-service/target/bom.json` (102 components)
- **Verified Tests:** 7 subscription, idempotency & HMAC tests pass

#### 4. Shared Technical Library (`hyrrapp-common`)

```bash
# Compile, test, and package shared library
./mvnw -f services/pom.xml -pl hyrrapp-common clean test package

# Generate SBOM for shared library
./mvnw -f services/pom.xml -pl hyrrapp-common cyclonedx:makeBom -DskipTests
```
- **Output Artifact:** `services/hyrrapp-common/target/hyrrapp-common-0.0.1-SNAPSHOT.jar`
- **Output SBOM:** `services/hyrrapp-common/target/bom.json` (52 components)

---

## 4. Shared-Library Resolution & Governance Rules

1. **No Circular Dependencies:** `hyrrapp-common` must never depend on any microservice or root monolith module.
2. **No Domain Entities in Common:** `hyrrapp-common` contains solely technical capabilities:
   - Cryptographic HMAC-SHA256 request signing and verification (`InternalHmacSigner`)
   - HTTP interceptors & security filters (`InternalServiceRequestInterceptor`, `InternalServiceSecurityFilter`)
   - Standard API payload wrappers and error response models (`ApiResponse`, `ApiError`)
   - Inter-service communication DTOs (`InternalVerificationRequest`, `InternalVerificationResult`)
   - Tenant context holders and propagation headers (`TenantContext`, `SecurityConstants`)
3. **Single-Writer Database Integrity:** Each service manages its own JPA repositories and datasource. No entity models or Spring Data repositories are permitted in `hyrrapp-common`.
4. **Automated CI Propagation:** In `.github/workflows/microservices-ci.yml`, path filters ensure that any modification to `services/hyrrapp-common/**` triggers the entire test matrix across all dependent services (`gateway`, `notification`, `billing`).
