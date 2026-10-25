# Module 02 Verification Evidence & Test Record

**Date:** 2026-10-23  
**Environment:** Windows Host, Java 21 LTS (Temurin-21.0.6+7), Apache Maven 3.9.9 via `./mvnw`  
**Execution Lead:** Principal DevOps Engineer & Microservices Migration Specialist  

---

## 1. Summary of Verification Activities

| Verification Area | Method | Status | Notes |
|---|---|---|---|
| **Root Application Build** | `./mvnw test -Dtest="ServiceBoundaryGuardrailTest,BuildArchitectureBaselineTest"` | **PASS** | 11 tests run, 0 failures, 0 errors, 0 skips (51.4s) |
| **Extracted Services Reactor** | `./mvnw -f services/pom.xml clean test package` | **PASS** | 15 tests run, 0 failures, 0 errors, 0 skips (1m 33s) |
| **Independent Gateway Build** | `./mvnw -f services/pom.xml -pl hyrrapp-gateway -am clean test package` | **PASS** | 6 tests run, 0 failures, 0 errors, 0 skips (48.0s) |
| **CycloneDX SBOM Generation (Root)** | `./mvnw cyclonedx:makeBom -DskipTests` | **PASS** | Generated `target/bom.json` (135 components) |
| **CycloneDX SBOM Generation (Reactor)** | `./mvnw -f services/pom.xml cyclonedx:makeBom -DskipTests` | **PASS** | Generated 5 valid SBOMs (common: 52, gateway: 68, notif: 102, billing: 102) |
| **GitHub Actions Workflows Syntax** | Python `yaml.safe_load` on all 5 workflows | **PASS** | All workflows syntax valid |
| **Container Hardening Inspection** | Static Dockerfile & `.dockerignore` verification | **PASS** | Non-root `10001:10001`, healthcheck, minimal JRE |
| **Local Container Image Build** | Docker CLI daemon execution | **BLOCKED** | Docker daemon offline on local Windows development host |
| **PostgreSQL Integration Safety** | In-memory H2 & isolated port 5433 config | **PASS** | Host port 5432 fail-closed protection verified |
| **Working Tree Preservation** | Git status diff before and after | **PASS** | Zero destructive git commands, user files preserved |

---

## 2. Command-by-Command Verification Log

### Test 1: Complete Extracted-Services Reactor Build & Test

- **Command:**
  ```powershell
  ./mvnw -f services/pom.xml clean test package
  ```
- **Exit Code:** `0` (BUILD SUCCESS)
- **Duration:** 1m 33s
- **Module Summary:**
  ```
  [INFO] Reactor Summary for HirrApp Microservices Aggregator 0.0.1-SNAPSHOT:
  [INFO] 
  [INFO] HirrApp Microservices Aggregator ................... SUCCESS [  8.055 s]
  [INFO] HirrApp Common Library ............................. SUCCESS [ 13.022 s]
  [INFO] HirrApp API Gateway Service ........................ SUCCESS [ 19.567 s]
  [INFO] HirrApp Notification and Delivery Service .......... SUCCESS [ 26.582 s]
  [INFO] HirrApp Billing and Subscriptions Service .......... SUCCESS [ 25.423 s]
  [INFO] ------------------------------------------------------------------------
  [INFO] BUILD SUCCESS
  ```
- **Tests Executed:**
  - `hyrrapp-gateway`: 6 tests run, 0 failures, 0 errors, 0 skipped.
  - `hyrrapp-notification-service`: 2 tests run, 0 failures, 0 errors, 0 skipped.
  - `hyrrapp-billing-service`: 7 tests run, 0 failures, 0 errors, 0 skipped.
  - **Total:** 15 tests, 100% pass rate.

---

### Test 2: Targeted Independent Service Build (`hyrrapp-gateway`)

- **Command:**
  ```powershell
  ./mvnw -f services/pom.xml -pl hyrrapp-gateway -am clean test package
  ```
- **Exit Code:** `0` (BUILD SUCCESS)
- **Duration:** 48.0s
- **Module Summary:**
  ```
  [INFO] Reactor Summary for HirrApp Microservices Aggregator 0.0.1-SNAPSHOT:
  [INFO] 
  [INFO] HirrApp Microservices Aggregator ................... SUCCESS [  8.206 s]
  [INFO] HirrApp Common Library ............................. SUCCESS [ 16.813 s]
  [INFO] HirrApp API Gateway Service ........................ SUCCESS [ 22.522 s]
  [INFO] ------------------------------------------------------------------------
  [INFO] BUILD SUCCESS
  ```
- **Tests Executed:** 6 tests run, 0 failures, 0 errors, 0 skipped.
- **Artifact Created:** `services/hyrrapp-gateway/target/hyrrapp-gateway-0.0.1-SNAPSHOT.jar`

---

### Test 3: Root Application Baseline & Guardrail Tests

- **Command:**
  ```powershell
  ./mvnw test -Dtest="ServiceBoundaryGuardrailTest,BuildArchitectureBaselineTest" -B
  ```
- **Exit Code:** `0` (BUILD SUCCESS)
- **Duration:** 51.4s
- **Tests Executed:**
  ```
  [INFO] Running Module 06: Maven Build Architecture and Package Structure Test
  [INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
  [INFO] Running Module 01: Service Boundaries & Architectural Guardrails Test
  [INFO] Running 1. Gateway Statelessness & Persistence Isolation (1 test, 0 failures)
  [INFO] Running 2. Microservice Decoupling & Forbidden Cross-Service Imports (1 test, 0 failures)
  [INFO] Running 3. Cryptographic HMAC-SHA256 Inter-Service Authentication & Replay Defense (4 tests, 0 failures)
  [INFO] Running 4. Bounded Context Structure & Single-Writer Persistence Invariants (2 tests, 0 failures)
  [INFO] Results: Tests run: 11, Failures: 0, Errors: 0, Skipped: 0
  ```

---

### Test 4: CycloneDX 1.6 SBOM Generation & Validation

- **Command (Root):**
  ```powershell
  ./mvnw cyclonedx:makeBom -DskipTests
  ```
- **Output:**
  ```
  [INFO] --- cyclonedx:2.9.1:makeBom (default-cli) @ hyrrapp ---
  [INFO] CycloneDX: Resolving Dependencies
  [INFO] CycloneDX: Creating BOM version 1.6 with 135 component(s)
  [INFO] CycloneDX: Writing and validating BOM (XML): target\bom.xml
  [INFO] CycloneDX: Writing and validating BOM (JSON): target\bom.json
  [INFO] BUILD SUCCESS
  ```
- **Command (Services Reactor):**
  ```powershell
  ./mvnw -f services/pom.xml cyclonedx:makeBom -DskipTests
  ```
- **Output:**
  - `hyrrapp-common`: 52 components validated
  - `hyrrapp-gateway`: 68 components validated
  - `hyrrapp-notification-service`: 102 components validated
  - `hyrrapp-billing-service`: 102 components validated

---

### Test 5: GitHub Actions Workflows Static Validation

- **Command:**
  ```powershell
  python -c "
  import glob, yaml
  for f in glob.glob('.github/workflows/*.yml'):
      with open(f, 'r') as fp:
          yaml.safe_load(fp)
      print(f'{f}: VALID YAML')
  "
  ```
- **Output:**
  ```
  .github/workflows\ci-cd.yml: VALID YAML
  .github/workflows\microservices-ci.yml: VALID YAML
  .github/workflows\microservices-release.yml: VALID YAML
  .github/workflows\postgres-integration-tests.yml: VALID YAML
  .github/workflows\postgres-verification.yml: VALID YAML
  ```

---

## 3. Explicit External Blockers

1. **Local Container Execution (Docker Daemon):**
   - The Windows host environment has no active Docker daemon.
   - Evidence: Docker CLI indicates `error during connect: This error may indicate that the docker daemon is not running`.
   - Resolution: Workflow configuration incorporates automated container build, non-root user verification, and Trivy scanning on GitHub Actions Ubuntu hosted runners.
2. **Container Registry Credentials:**
   - Image publishing to `ghcr.io` requires repository-level token authorization.
   - Resolution: Implemented least-privilege release workflow (`.github/workflows/microservices-release.yml`) equipped with GHCR login and digest capture once repository secrets / write tokens are provided.
3. **Local PostgreSQL Isolation:**
   - Production database on port `5432` is strictly guarded from mutations.
   - Verification uses in-memory H2 databases locally and isolated port `5433` in GitHub Actions CI.
