# MODULE 50 — DEPLOYMENT RUNBOOK

## 1. Supported Environments
HirrApp defines four environment tiers:
1. **Local Development**: Developer workstations using embedded H2 or isolated Docker containers (`docker-compose.yml`).
2. **CI / Automation Environment**: GitHub Actions ephemeral runners using disposable PostgreSQL containers on port 5433 and in-memory mock harnesses.
3. **Staging / Pre-Production**: Replica cluster validating full end-to-end user journeys, smoke tests, and synthetic billing workflows.
4. **Production**: Enterprise-grade hardened cluster with strict release approval gates.

---

## 2. Release Promotion & Deployment Procedure

### Step 1: Pre-Deployment Validation (CI Gate)
- Verification that all fast unit, contract, and architecture tests passed.
- Verification that CycloneDX SBOM was generated and attached to the build.
- Verification that the container image runs as non-root user `10001:10001`.

### Step 2: Database Migration Execution (Expand Phase)
- Execute backward-compatible schema changes (additive columns, new tables, nullable constraints).
- **Rule**: Schema migrations must NEVER drop columns or tables during active deployment.
- Safety: Verified against isolated test database beforehand.

### Step 3: Rolling Deployment / Canary Rollout
- Deploy new container instances (`target/hyrrapp.jar` or `hyrrapp:${COMMIT_SHA}`).
- Wait for readiness probe:
  - Probe: `GET http://localhost:8080/actuator/health/readiness`
  - Ensure status is `UP` before routing live ingress traffic.

### Step 4: Automated Post-Deployment Smoke Verification
- Immediately execute smoke test suite:
  ```bash
  node scripts/smoke-test.mjs --target=http://localhost:8080 --timeout=10000 --retries=3
  ```
- Or on Windows:
  ```powershell
  .\scripts\smoke-test.ps1 -Target "http://localhost:8080"
  ```
- Verifies:
  1. Liveness probe (`/actuator/health/liveness`)
  2. Readiness probe (`/actuator/health/readiness`)
  3. Commercial billing plans (`/api/billing/plans`)
  4. Security barrier unauthenticated rejection (`/api/profile/me`)
  5. Public landing page delivery (`/`)
  6. Structured not-found error contract (`/api/v1/jobs/9999999`)

### Step 5: Traffic Cutover & Monitoring
- Monitor error rates and latency in Micrometer/Prometheus for 15 minutes.
- If error rate exceeds 0.5% or smoke tests fail, initiate immediate rollback.
