# Module 01 Verification & Test Evidence Report

## 1. Execution Summary

**Execution Date:** 2026-10-23  
**Environment:** Windows, OpenJDK 21 LTS (Temurin), Apache Maven 3.9.x Wrapper  
**Execution Objective:** Establish and implement a reliable, evidence-based architecture baseline, service boundaries, and security guardrails for Module 01 of the HirrApp Microservices Maturity Program.

---

## 2. Test Execution & Evidence Table

| Verification Target | Command Executed | Environment | Tests Run | Failures | Errors | Skipped | Exit Code | Result | Evidence / Log File |
|:---|:---|:---|:---:|:---:|:---:|:---:|:---:|:---:|:---|
| **Microservices Reactor** | `./mvnw -f services/pom.xml test` | H2 (InMemory) / JVM | 25 | 0 | 0 | 0 | 0 | **PASS** | `services/*/target/surefire-reports` |
| ↳ *Common Library* | *Submodule: hyrrapp-common* | Unit / JVM | 8 | 0 | 0 | 0 | 0 | **PASS** | `CommonContractsAndCommunicationTest` |
| ↳ *API Gateway Service* | *Submodule: hyrrapp-gateway* | MockMvc / JVM | 6 | 0 | 0 | 0 | 0 | **PASS** | `GatewayServiceIntegrationTest` |
| ↳ *Notification Service* | *Submodule: hyrrapp-notification-service* | Spring Data / H2 | 4 | 0 | 0 | 0 | 0 | **PASS** | `NotificationServiceIntegrationTest` |
| ↳ *Billing Service* | *Submodule: hyrrapp-billing-service* | Spring Data / H2 | 7 | 0 | 0 | 0 | 0 | **PASS** | `BillingServiceIntegrationTest` |
| **Architectural Guardrails** | `./mvnw test -Dtest=ServiceBoundaryGuardrailTest` | File AST / MockMvc | 8 | 0 | 0 | 0 | 0 | **PASS** | `ServiceBoundaryGuardrailTest` |
| **Build Architecture Baseline** | `./mvnw test -Dtest=BuildArchitectureBaselineTest` | Reflection / JVM | 3 | 0 | 0 | 0 | 0 | **PASS** | `BuildArchitectureBaselineTest` |
| **Internal Service Security** | `./mvnw test -Dtest=InternalServiceCommunicationTest` | MockMvc / H2 | 11 | 0 | 0 | 0 | 0 | **PASS** | `InternalServiceCommunicationTest` |
| **Postgres Safety Gate** | `./mvnw test -Dtest=PostgresTestEnvironmentSafetyTest` | Fail-Closed Filter | 7 | 0 | 0 | 0 | 0 | **PASS** | `PostgresTestEnvironmentSafetyTest` |
| **Database Migration Governance** | `./mvnw test -Dtest=DatabaseMigrationGovernanceTest` | Classpath SQL Scanner | 6 | 0 | 0 | 0 | 0 | **PASS** | `DatabaseMigrationGovernanceTest` |
| **Database Ownership & Migration** | `./mvnw test -Dtest=DatabaseOwnershipAndMigrationTest` | Spring Boot / H2 | 10 | 0 | 0 | 0 | 0 | **PASS** | `DatabaseOwnershipAndMigrationTest` |
| **Total Verified Test Suite** | **Comprehensive Module 01 Regression** | **Multi-Suite Matrix** | **70** | **0** | **0** | **0** | **0** | **PASS** | **Zero Regressions Detected** |

---

## 3. Database Environment Verification & Limitations

### 3.1 Local Host Port 5432 Protection
- The developer's local host PostgreSQL instance on `localhost:5432` (`HyrrApp`) is strictly protected.
- `PostgresTestEnvironment.isUnsafeHostDatabase()` strictly blocks connection attempts to host port 5432 during automated tests, preventing accidental mutation of developer data.

### 3.2 Docker & Testcontainers Status
- Docker daemon is not active in the local Windows execution environment.
- Ephemeral PostgreSQL Testcontainers were safely bypassed by the fail-closed safety gate.
- Unit and integration tests cleanly utilized in-memory H2 in PostgreSQL compatibility mode, clearly labeled as **H2**.

### 3.3 CI Remote PostgreSQL Verification
- Dedicated CI workflow `.github/workflows/postgres-integration-tests.yml` executes isolated integration tests against PostgreSQL 16 on container port 5433 (`hyrrapp_ci_isolated_test`), enforcing 43 test methods with 0 skips.

---

## 4. Summary of Code & Architecture Changes

1. **`InternalHmacSigner.java` Implemented in Core Backend**:
   - Location: `src/main/java/com/hyrrapp/common/communication/InternalHmacSigner.java`
   - Purpose: Added enterprise HMAC-SHA256 request signing with 5-minute replay window to monolithic core.
2. **`InternalServiceSecurityFilter.java` Hardened in Core Backend**:
   - Location: `src/main/java/com/hyrrapp/common/communication/InternalServiceSecurityFilter.java`
   - Purpose: Upgraded to verify time-bound HMAC signatures with constant-time byte comparison (`MessageDigest.isEqual`), preventing timing attacks.
3. **`InternalServiceRequestInterceptor.java` Upgraded in Core Backend**:
   - Location: `src/main/java/com/hyrrapp/common/communication/InternalServiceRequestInterceptor.java`
   - Purpose: Computes and attaches cryptographic HMAC signatures (`X-Internal-Signature`, `X-Internal-Timestamp`) to all internal client requests.
4. **`ServiceBoundaryGuardrailTest.java` Implemented**:
   - Location: `src/test/java/com/hyrrapp/common/build/ServiceBoundaryGuardrailTest.java`
   - Purpose: Automated 8-method architectural guardrail suite enforcing gateway statelessness, zero cross-service imports, HMAC replay defense, and single-writer schema invariants.
