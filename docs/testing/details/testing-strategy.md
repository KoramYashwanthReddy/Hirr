# Enterprise Testing Strategy & Verification Standards

## 1. Quality Engineering Principles

HirrApp enforces a multi-tier testing pyramid to guarantee zero regressions, ACID consistency, and rock-solid service contracts:

```
                  / \
                 /   \       Post-Deployment Smoke Tests (Node.js / PowerShell)
                / E2E \      --------------------------------------------------
               /-------\     Isolated PostgreSQL Concurrency Suite (43 Tests)
              / Integr. \    --------------------------------------------------
             /-----------\   Microservices Reactor Suite (25 Tests)
            /  Contracts  \  --------------------------------------------------
           /---------------\ Core Baseline & Domain Unit Tests (3,200+ Classes)
          /_________________\
```

---

## 2. Test Suites & Execution Reference

### 2.1 Microservices Reactor Suite
* **Target**: `services/pom.xml`
* **Command**:
  ```powershell
  .\mvnw.cmd clean test -f services/pom.xml
  ```
* **Coverage**:
  * `hyrrapp-common`: HMAC-SHA256 signature calculation, 5-minute skew rejection, constant-time verification (8 tests).
  * `hyrrapp-gateway`: Catch-all `/api/**` routing, loopback prevention, direct `/internal/**` blocks (HTTP 403), hop-by-hop header stripping (6 tests).
  * `hyrrapp-notification-service`: Notification dispatch, email templates, tenant isolation queries (4 tests).
  * `hyrrapp-billing-service`: Commercial plan pricing invariants (Free: ₹1, Premium: ₹5, Pro: ₹15), subscription checkout, payment idempotency deduplication, cryptographic webhook verification (7 tests).
* **Current Status**: **25/25 Tests Passing (0 Failures, 0 Errors, 0 Skipped)**.

### 2.2 Core Backend Baseline Suite
* **Target**: `pom.xml`
* **Command**:
  ```powershell
  .\mvnw.cmd test -Dtest=BuildArchitectureBaselineTest
  ```
* **Coverage**: Verifies Java 21 LTS runtime, single authoritative `@SpringBootApplication` entry point, and directory structure across all 15 bounded contexts.
* **Current Status**: **3/3 Tests Passing**.

### 2.3 Isolated PostgreSQL Concurrency Suite
* **Target**: PostgreSQL 16 on port 5433 (CI Container)
* **Command**:
  ```powershell
  .\mvnw.cmd test -Dtest=*Postgres*Test
  ```
* **Coverage**: 43 test methods verifying fail-closed host port guards, transaction rollbacks, and concurrent application counter updates without lost updates (`JobApplicationLedgerPostgresIntegrationTest`).
* **Environment Gate**: Requires Linux GitHub Actions runner with PostgreSQL 16 service container. Fails closed if run against unauthorized ports.

---

## 3. Automated Scripts Reference

The `scripts/` directory provides operational validation tools:
* [`scripts/smoke-test.ps1`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/scripts/smoke-test.ps1): PowerShell wrapper for post-deployment health check probing.
* [`scripts/smoke-test.mjs`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/scripts/smoke-test.mjs): Asynchronous HTTP smoke runner validating edge routes and status codes.
* [`scripts/verify-baseline.ps1`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/scripts/verify-baseline.ps1): End-to-end environment and compilation validation script.
