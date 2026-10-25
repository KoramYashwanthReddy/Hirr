# MODULE 50 — ROLLBACK RUNBOOK

## 1. Rollback Trigger Criteria
An immediate release rollback must be initiated under any of the following conditions:
1. **Health Probe Failure**: Liveness or readiness probes report persistent failures > 2 minutes after startup.
2. **Smoke Test Failure**: One or more post-deployment smoke test checks fail.
3. **Elevated Error Rates**: Global HTTP 5xx error rate exceeds 0.5% during canary or rolling update.
4. **Contract Incompatibility**: API response deserialization errors or cross-service event processing failures.
5. **Circuit Breakers Tripped**: Core downstream circuit breakers persistently trip to `OPEN`.

---

## 2. Application Rollback Execution

### Step 1: Re-Route Ingress Traffic
- Switch ingress routing back to the previous stable release version (e.g. `hyrrapp:${PREVIOUS_SHA}`).
- Kubernetes / ECS / Docker Compose:
  ```bash
  # Docker Compose rollback example:
  export APP_IMAGE=hyrrapp:${PREVIOUS_STABLE_SHA}
  docker-compose up -d --no-deps backend
  ```

### Step 2: Graceful Draining
- The retiring instance receives `SIGTERM`.
- Spring Boot graceful shutdown drains active requests within the configured 30-second window (`server.shutdown=graceful`).
- Incoming traffic stops routing to terminating pods.

### Step 3: Verification of Rolled-Back Version
- Run the smoke test runner against the rolled-back target:
  ```bash
  node scripts/smoke-test.mjs --target=http://localhost:8080
  ```
- Confirm all 6 core endpoints return HTTP 200/expected statuses.

---

## 3. Database Compatibility and Schema Safety

### Non-Negotiable Principle: Expand-and-Contract Releases
- **Never Run Automatic Down Migrations**: Rolling back application code must **never** trigger automatic destructive reverse migrations (`DROP COLUMN`, `DROP TABLE`).
- **Forward Compatibility**: Because migrations follow the expand-and-contract pattern:
  - New columns are created with default values or nullable.
  - Previous application versions simply ignore new columns and continue functioning safely.
- **Data Cleanup**: Column removals and structural table drops are only performed in a separate, independently approved migration window (Contract phase) after the application release is confirmed stable.
