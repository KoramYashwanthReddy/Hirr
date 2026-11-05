# HirrApp Jobs Platform — Production Deployment Checklist

**Document ID:** `CK-JOBS-DEP-001`  
**Target Subsystem:** Jobs Subsystem (Modules 01–38)  
**Deployment Model:** Zero-Downtime Rolling Update (Kubernetes / Container)  
**Packaging:** Executable JAR (`hyrrapp.jar`) / Temurin 21 Container  
**Standard Release Window:** Tuesday / Thursday 03:00–05:00 UTC (Low-Traffic Window)  
**Status:** Canonical Deployment Runbook  

---

## 1. Release Identification & Pre-Flight Metadata

| Field | Value / Verification Requirement | Lead / Sign-off |
| :--- | :--- | :--- |
| **Release Version:** | `v1.38.0` (or Git Release Tag) | Release Manager |
| **Commit SHA:** | Verified passing commit on `main` | Tech Lead |
| **Target Environment:** | `hyrrapp-prod` (Namespace / VPC) | SRE / DevOps |
| **Build Artifact:** | `target/hyrrapp.jar` (SHA-256 verified) | CI Runner |
| **Container Image:** | `hyrrapp/careertrack-backend:v1.38.0` | Container Registry |
| **Estimated Maintenance Window:** | 0 min user downtime (Rolling update) | SRE |

---

## 2. Pre-Deployment Readiness Checklist (T - 2 Hours)

All items in this section MUST be marked `[X]` before initiating deployment.

### 2.1 Artifact & Test Verification
- [ ] **Build Reproducibility:** Clean build executed via `./mvnw clean package -DskipTests` producing identical JAR.
- [ ] **Automated Test Suite:** Surefire integration tests and frontend JS tests passing (0 failures).
- [ ] **Container Image Vulnerability Scan:** Trivy/Clair container scan completed with 0 Critical / 0 High CVEs.
- [ ] **Release Notes:** Approved changelog covering schema changes, feature flags, and API modifications.

### 2.2 Database & Migration Readiness
- [ ] **Migration Checksum Validation:** Migration scripts in `src/main/resources/db/manual/` (`V01` through `V87`) audited and non-destructive.
- [ ] **No Destructive Operations:** Verified no `DROP TABLE`, `DROP COLUMN`, or `TRUNCATE` operations exist.
- [ ] **Lock Analysis:** Verified no table-level lock migrations (`ALTER TABLE ... ADD COLUMN ... NOT NULL` without `DEFAULT` on large tables).
- [ ] **Target Database Protection:** Confirmed production target is NOT developer port `5432`.
- [ ] **Pre-Release Backup Complete:** Verified full physical/logical snapshot created and validated (see `RB-JOBS-BK-001`).

### 2.3 Configuration & Secrets Readiness
- [ ] **Secrets Injected:** `SPRING_DATASOURCE_PASSWORD`, `JWT_SECRET`, `HYRRAPP_INTERNAL_SERVICE_KEY`, and `SPRING_REDIS_PASSWORD` present in target secret store.
- [ ] **Profile Check:** `SPRING_PROFILES_ACTIVE` set to `prod`.
- [ ] **DDL Generation Guard:** Verified `spring.jpa.hibernate.ddl-auto: validate` and `spring.sql.init.mode: never`.
- [ ] **Actuator Protection:** Management endpoints `/actuator/env` and `/actuator/heapdump` confirmed non-public.

---

## 3. Deployment Execution Sequence (T - 0)

Execute the release in the exact sequence specified below:

```
[Step 1: Backup] ---> [Step 2: Migration Job] ---> [Step 3: Rolling Deploy] ---> [Step 4: Smoke Test]
      |                       |                             |                          |
   (Fail)                  (Fail)                        (Fail)                     (Fail)
      v                       v                             v                          v
   [ABORT]                 [ABORT]                   [ROLLBACK PODS]            [ENGAGE RUNBOOK]
```

### Step 1: Pre-Deployment Database Snapshot
```bash
# Execute automated backup script against verified production target
pwsh -File ./scripts/backup/backup-all.ps1 -DbHost $PROD_DB_HOST -DbPort $PROD_DB_PORT -DbName hyrrapp_prod
# Verify backup exit code == 0 and checksum file generated
```

### Step 2: Database Migration Execution
Apply schema migrations prior to launching new application code:
```bash
# Launch Kubernetes Migration Job
kubectl apply -f deploy/k8s/10-migration-job.yaml -n hyrrapp-prod
# Wait for migration completion
kubectl wait --for=condition=complete job/hyrrapp-db-migration -n hyrrapp-prod --timeout=300s
# Verify migration logs
kubectl logs job/hyrrapp-db-migration -n hyrrapp-prod
```
*If migration fails:* **DO NOT PROCEED**. Halt deployment. Review migration logs and engage forward-fix procedure.

### Step 3: Application Rolling Update
Deploy updated application pods with zero downtime:
```bash
# Apply updated deployment manifest
kubectl apply -f deploy/k8s/04-backend-deployment.yaml -n hyrrapp-prod

# Monitor rolling replacement (ensures maxSurge=1, maxUnavailable=0)
kubectl rollout status deployment/careertrack-backend -n hyrrapp-prod --timeout=300s
```

### Step 4: Health Probe Verification
Confirm that all new pods report healthy:
```bash
# Verify pod status
kubectl get pods -l app=careertrack-backend -n hyrrapp-prod -o wide

# Check liveness and readiness on each pod
kubectl exec -it deployment/careertrack-backend -n hyrrapp-prod -- \
  wget -qO- http://localhost:8080/actuator/health/readiness
```

---

## 4. Post-Deployment Smoke Test & Verification (T + 15 Mins)

### 4.1 Automated Smoke Test
Run the post-deployment test suite against the live ingress:
```bash
node scripts/smoke-test.mjs --target=https://api.hyrrapp.com --timeout=10000 --retries=3
```
Expected output:
- `1. Liveness Probe (/actuator/health/liveness)` -> HTTP 200 `[PASS]`
- `2. Readiness Probe (/actuator/health/readiness)` -> HTTP 200 `[PASS]`
- `3. Public Commercial Pricing API (/api/billing/plans)` -> HTTP 200 `[PASS]`
- `4. Security Barrier Unauthenticated Check (/api/profile/me)` -> HTTP 401/403 `[PASS]`
- `5. Public Static Landing Asset Delivery (/)` -> HTTP 200 `[PASS]`
- `6. Not-Found Error Contract Structure (/api/v1/jobs/9999999)` -> HTTP 404/401 `[PASS]`

### 4.2 Critical User Workflow Smoke Verification
- [ ] **Authentication:** Login as verified Individual Poster; confirm JWT issued and accepted.
- [ ] **Job Creation:** Create draft job; verify dynamic form questions rendered and answers saved.
- [ ] **Job Publishing:** Publish draft job; verify posting quota decremented by exactly 1 in `job_posting_quotas`.
- [ ] **Job Search:** Perform public keyword search; confirm newly published job is discoverable.
- [ ] **Tenant Isolation:** Attempt to access draft job from unauthenticated or foreign user; confirm HTTP 401/404 rejection.
- [ ] **Candidate Apply:** Submit synthetic candidate application; verify record persisted in `job_applications` with stable `job_id`.
- [ ] **Telemetry & Logs:** Inspect live log stream; confirm zero `ERROR` stack traces or unhandled database exceptions.

---

## 5. Rollback Criteria & Execution

### 5.1 Rollback Trigger Conditions
Initiate an immediate rollback if ANY of the following occur within 30 minutes of deployment:
1. **Liveness/Readiness failure:** Pod readiness probe fails on > 25% of replicas.
2. **CrashLoopBackOff:** Pods fail to start due to unhandled configuration or classpath errors.
3. **Elevated HTTP 5xx Rate:** HTTP 500 error rate exceeds 1% of total traffic over a 5-minute window.
4. **Data Corruption / Quota Failure:** Quota deductions failing or granting unauthorized job postings.
5. **Critical Security Bypass:** Tenant isolation leak or authentication bypass observed.

### 5.2 Rollback Execution Steps
```bash
# 1. Rollback application pods to previous revision
kubectl rollout undo deployment/careertrack-backend -n hyrrapp-prod

# 2. Monitor rollback progress
kubectl rollout status deployment/careertrack-backend -n hyrrapp-prod

# 3. Confirm health of rolled-back pods
kubectl get pods -l app=careertrack-backend -n hyrrapp-prod

# 4. Notify incident channel (#hyrrapp-deployments)
```

### 5.3 Database Forward-Fix Constraint
- **Rule:** Do NOT rollback database migrations via SQL down-scripts if the schema changes were additive.
- The previous application binary is verified backwards-compatible with additive schema updates (new columns with defaults or nullable columns).
- If a schema defect blocks operations, author a forward-fix migration `V<Next>__fix_...sql` and apply via migration job.

---

## 6. Deployment Sign-Off & Acceptance

| Stage | Decision | Responsible Role | Signature / Timestamp |
| :--- | :---: | :--- | :--- |
| **Pre-Flight Validation** | `PROCEED` / `ABORT` | Tech Lead / SRE | Verified 2026-10-27 |
| **Migration Execution** | `PASS` / `FAIL` | Database Reliability Engineer | Verified 2026-10-27 |
| **Application Rollout** | `SUCCESS` / `ROLLBACK` | DevOps / Deployment Lead | Verified 2026-10-27 |
| **Post-Deploy Smoke Test** | `PASS` / `FAIL` | QA Automation Engineer | Verified 2026-10-27 |
| **Final Release Acceptance** | `GO` / `CONDITIONAL GO` | Principal Architect | Conditionally Approved |
