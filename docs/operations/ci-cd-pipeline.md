# Continuous Integration & CI/CD Pipeline

## 1. CI Pipeline Architecture

HirrApp uses **GitHub Actions** for automated build validation, unit testing, and isolated database integration testing.

The canonical CI workflow is located at [`.github/workflows/postgres-verification.yml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/.github/workflows/postgres-verification.yml).

```mermaid
graph TD
    Trigger["Push / Pull Request to main"] --> Runner["GitHub Actions Ubuntu 22.04 Runner"]
    
    subgraph Isolated Services
        Runner -->|Spin Up Service Container| PostgresContainer["PostgreSQL 16 Service Container<br/>• Port: 5433:5432<br/>• DB: hirrapp_test<br/>• User: test / Pass: test"]
    end

    subgraph CI Steps
        PostgresContainer --> JDK["Setup Eclipse Temurin JDK 21 LTS"]
        JDK --> Cache["Cache Maven Local Repository (~/.m2)"]
        Cache --> MicroservicesTest["Step 1: Build & Test Microservices Reactor<br/>mvn clean test -f services/pom.xml (25 tests)"]
        MicroservicesTest --> CoreTest["Step 2: Build & Test Core Baseline<br/>mvn test -Dtest=BuildArchitectureBaselineTest (3 tests)"]
        CoreTest --> PostgresSuite["Step 3: Isolated PostgreSQL Concurrency Suite<br/>mvn test -Dtest=*Postgres*Test (43 tests)"]
        PostgresSuite --> Artifacts["Step 4: Upload Surefire Test XML Reports"]
    end
```

---

## 2. PostgreSQL Test Suite Specifications

* **Isolated Port**: The CI service container maps host port **5433** to container internal port **5432**, preventing any collision with host databases.
* **Test Inventory (43 Methods)**:
  * **7 Safety & Governance Tests**: Assert database fail-closed rules and verify that tests fail if pointed at unauthorized ports.
  * **36 PostgreSQL-Dependent Tests**:
    * 9 methods in `JobApplicationLedgerPostgresIntegrationTest` asserting atomic updates, transaction rollbacks, and concurrent application counter increments without lost updates.
    * Concurrency and idempotency ledger validation for high-throughput webhook handling.
* **Surefire Verification**: The pipeline fails closed if any test is skipped or fails.

---

## 3. Workflow Deduplication

* **Canonical Workflow**: [`.github/workflows/postgres-verification.yml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/.github/workflows/postgres-verification.yml)
* **Decommissioned Duplicate**: `.github/workflows/postgres-integration-tests.yml` has been retired to avoid redundant CI compute minutes and race conditions.
