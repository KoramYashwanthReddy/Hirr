# MODULE 50 — BUILD AND TEST STRATEGY

## 1. Toolchain & Runtime Baseline
- **Java Platform**: OpenJDK 21 LTS (Eclipse Temurin)
- **Compiler Options**: Target release `21`, parameters enabled (`-parameters`)
- **Build Tool**: Apache Maven 3.9+ via wrapper (`./mvnw` / `.\mvnw.cmd`)
- **Node.js**: Node.js 20 LTS for frontend contract tests, smoke runners, and Playwright browser E2E

---

## 2. Test Execution Hierarchy & Safety Gates

HirrApp segments testing into distinct tiers to optimize feedback speed while preserving absolute database isolation:

### Tier 1: Fast In-Memory Unit & Guardrail Tests (Execution Time: < 30s)
- **Scope**: Domain business logic, pricing engine invariants, resilience state machines, contract envelopes, security filter logic.
- **Database Dependency**: None (POJOs, JUnit 5, AssertJ, Mockito).
- **Execution Command**:
  ```powershell
  .\mvnw.cmd test "-Dtest=EnterpriseContractPricingEngineTest,Module37DistributedResilienceTest,Module38PerformanceAndScalabilityTest,Module39DeploymentReadinessTest,Module49DistributedObservabilityAndResilienceTest,SharedObservabilityAndCorrelationTest,Module04ApiAndEventContractGuardrailTest,EnterpriseApiAndEventContractTest,Module50CicdPipelineAndDeploymentTest"
  ```

### Tier 2: Frontend Contract & Logic Tests (Node.js Test Runner)
- **Scope**: Javascript API layer, contract validation, component states, and role matrices.
- **Execution Command**:
  ```bash
  node --test src/test/javascript/*.test.mjs
  ```

### Tier 3: Isolated Integration Tests (Port 5433 Disposable PostgreSQL)
- **Scope**: JPA persistence, transactional outbox relays, database migrations, and repository queries.
- **Safety Restriction**: Run ONLY when disposable container on port 5433 is available.
- **Execution Command**:
  ```bash
  ./mvnw test -Dtest="PostgresTestEnvironmentSafetyTest,JobApplicationLedgerPostgresIntegrationTest" -Dpostgres.test.required=true
  ```

---

## 3. Failure Propagation & Quality Gates
- **Compilation Failure**: Immediate pipeline termination with exit code 1.
- **Test Failure**: Any failed assertion halts downstream packaging and prevents deployment.
- **Port 5432 Invariant Violation**: Immediate failure via `Module50CicdPipelineAndDeploymentTest`.
- **Artifact Verification**: Verifies `target/hyrrapp.jar` size > 10MB and valid JAR manifest.
