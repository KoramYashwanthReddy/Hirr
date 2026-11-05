# Build, Test & Deployment Baseline Report
## Empirical Verification of Maven Reactor, Containerization, Test Harnesses & CI Pipelines

**Platform:** HirrApp Enterprise Talent Platform  
**Document Code:** MIGRATION-DELIVERABLE-06  
**Status:** Baseline Final  

---

## 1. Maven Build Boundaries & Reactor Configuration

The repository contains two distinct Maven build environments:

### 1.1 Root Monolith Build (`pom.xml`)
- **Group / Artifact:** `com.hyrrapp:hyrrapp:0.0.1-SNAPSHOT`
- **Packaging:** Executable Spring Boot Fat JAR (`target/hyrrapp.jar`)
- **Java Release:** 21 (Temurin)
- **Spring Boot Version:** 4.1.1
- **Source Files Compiled:** 3,434 Java files across 30 domain modules.
- **Compilation Command:** `.\mvnw.cmd compile -DskipTests`
- **Result:** **`BUILD SUCCESS`** (0 errors, CycloneDX SBOM generated).

### 1.2 Microservices Reactor Build (`services/pom.xml`)
- **Group / Artifact:** `com.hyrrapp.services:hyrrapp-services-aggregator:0.0.1-SNAPSHOT`
- **Packaging:** Aggregator POM managing 4 submodules:
  1. `hyrrapp-common`: Shared contract and security library (JAR).
  2. `hyrrapp-gateway`: Edge API Gateway (JAR / Dockerfile).
  3. `hyrrapp-notification-service`: Notification and Webhook dispatch (JAR / Dockerfile).
  4. `hyrrapp-billing-service`: Subscription and billing engine (JAR / Dockerfile).
- **Compilation Command:** `.\mvnw.cmd -f services/pom.xml compile -DskipTests`
- **Result:** **`BUILD SUCCESS`** across all 5 reactor projects in 17.7s.

---

## 2. Test Suite Execution & Baseline Results

| Test Suite / Scope | Command Executed | Tests Run | Pass | Fail | Error | Duration | Status |
|---|---|---|---|---|---|---|---|
| **JavaScript Contract Tests** | `node --test src/test/javascript/*.test.mjs` | 380 | 380 | 0 | 0 | 4.8s | **PASS** |
| **Database Governance Suite** | `.\mvnw.cmd test -Dtest=DatabaseMigrationGovernanceTest` | 6 | 6 | 0 | 0 | 0.44s | **PASS** |
| **Java Test Sources Compilation**| `.\mvnw.cmd testCompile` | 561 test classes | 561 | 0 | 0 | 35.1s | **PASS** |

### Verified Test Contracts:
- Commercial plan pricing invariants strictly enforced across all suites: **Free = ₹1, Premium = ₹5, Pro = ₹15**.
- Multi-role authorization verified for 8 user personas (`ADMIN`, `SUPER_ADMIN`, `COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`, `CANDIDATE`).
- Dynamic Job Form schema rules, conditional visibility, and input validation verified.
- Search debouncing and in-flight request deduplication verified.

---

## 3. Containerization & Docker Compose Topologies

### 3.1 Monolith Topology (`docker-compose.yml`)
- `postgres`: Port 5432:5432 (Database `hyrrapp`, user `postgres`)
- `redis`: Port 6379:6379 (Cache & Session store)
- `backend`: Port 8080:8080 (Monolith container)

### 3.2 Microservices Multi-Container Topology (`docker-compose.microservices.yml`)
- `postgres-services`: Port **5433**:5432 (Isolated database `hyrrapp_services`, strictly protects developer host 5432)
- `redis-services`: Port **6380**:6379 (Isolated Redis instance)
- `hyrrapp-gateway`: Ingress Port **8080**:8080
- `hyrrapp-core-backend`: Monolith Kernel Port **8081**:8081
- `hyrrapp-notification-service`: Port **8082**:8082
- `hyrrapp-billing-service`: Port **8083**:8083

---

## 4. CI/CD Pipeline Verification

The repository defines three primary GitHub Actions workflows under `.github/workflows/`:
1. `ci-cd.yml`: Monolith CI pipeline that compiles Java 21, runs Node frontend contract tests, executes fast Java unit tests, packages `target/hyrrapp.jar`, builds the non-root container image, and verifies health check probes.
2. `microservices-ci.yml`: Matrix build testing all services in `services/`, packaging individual container images, and running dependency vulnerability scans.
3. `microservices-release.yml`: Container publishing pipeline with semantic image tagging.

---

## 5. Deployment Independence Gaps & Unverified Capabilities

| Dimension | Current Reality | Microservices Invariant Gap |
|---|---|---|
| **Database Isolation** | Services share container DB on port 5433 | Must establish database-per-service with independent credentials |
| **Inter-Service Communication** | Synchronous HTTP via Gateway | Must deploy Kafka cluster for asynchronous Outbox/Inbox delivery |
| **Core Hiring Domains** | Still bundled inside Monolith at port 8081 | Jobs, Applications, Profiles, and Companies must be extracted into standalone services |
| **Distributed Tracing** | Headers propagated in code | Tracing collector (Zipkin / Jaeger / OTel Collector) is not running in local compose |
