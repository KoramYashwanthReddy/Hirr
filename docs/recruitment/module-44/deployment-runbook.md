# HirrApp Module 44: Production Deployment Runbook

## 1. Pre-Deployment Prerequisites & Readiness Checklist

Before initiating a production release:
1. **Source Code & Git Tag:** Ensure all changes are merged to `main` with an immutable release tag (e.g. `v1.44.0`).
2. **Artifact Verification:** Verify the executable artifact `hyrrapp.jar` is compiled on Java 21 with SBOM generated.
3. **Database Pre-Check:** Confirm PostgreSQL 16 on port 5432 is healthy with sufficient disk space and connection pool capacity.
4. **Configuration Check:** Ensure required production environment variables (`DB_PASSWORD`, `JWT_SECRET`, `INTERNAL_SERVICE_KEY`) are present in secrets management.
5. **Backup Snapshot:** Confirm an automated database WAL snapshot or storage volume backup exists prior to cutover.

---

## 2. Deployment Execution Sequence

### Step 1: Build & Package Artifact
```powershell
# Execute Maven clean package on Java 21 LTS
.\mvnw.cmd clean package -DskipTests

# Verify artifact size and presence
Get-Item target\hyrrapp.jar | Select-Object Name, Length, LastWriteTime
```

### Step 2: Container Image Build (If Docker Deployment)
```bash
# Build multi-stage hardened container image
docker build -t hyrrapp-backend:1.44.0 -f Dockerfile .

# Tag as release candidate
docker tag hyrrapp-backend:1.44.0 hyrrapp-backend:latest
```

### Step 3: Database Migration Execution (Pre-Deployment Phase)
Apply forward-only, additive schema migrations prior to launching new container instances:
```bash
# Apply new migrations (V109_*) using database migration tool
# Note: Migrations are strictly non-destructive (expand phase)
```

### Step 4: Staged Container Startup & Readiness Gate
Start the new application instance with `SPRING_PROFILES_ACTIVE=prod`:
```bash
docker-compose -f docker-compose.yml up -d backend
```

Wait for Spring Boot Actuator readiness probe to report `UP`:
```bash
# Poll readiness probe every 5 seconds (timeout: 60s)
curl -s http://localhost:8080/actuator/health/readiness | grep -q '"status":"UP"'
```
* **Readiness Gate:** Do NOT route ingress traffic from load balancer until readiness returns HTTP 200 with `status: UP`.
* If readiness fails after 60s, halt deployment and initiate rollback per [`rollback-runbook.md`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/docs/recruitment/module-44/rollback-runbook.md).

---

## 3. Post-Deployment Verification & Smoke Tests

Execute immediate smoke verification of critical user journeys:
1. **Public Health Endpoint:**
   ```bash
   curl -i http://localhost:8080/actuator/health
   ```
2. **Recruitment Health Subsystem:**
   ```bash
   curl -i http://localhost:8080/actuator/health/recruitmentSubsystem
   ```
3. **Candidate Application Submission Smoke Test:**
   - Post sample candidate application submission to a verified active test job.
   - Verify HTTP 201 response and outbox event creation.
4. **Recruiter Pipeline Board Retrieval:**
   - Query Kanban board (`GET /api/v1/recruiter/pipeline/{jobId}/board`).
   - Verify p95 latency < 150ms and complete candidate card payload.

---

## 4. Observability & Monitoring Observation Window

Observe operational telemetry for 15 minutes post-deployment:
- Monitor HTTP 5xx error rate: must remain `< 0.2%`.
- Monitor HikariCP pool utilization: must remain `< 60%`.
- Monitor outbox pending backlog: must drain to `< 10` events.
- Check structured operational logs: `grep "[RECRUITMENT-OP]" logs/hyrrapp-backend.log`.

---

## 5. Escalation Contacts & On-Call Roles

- **Deployment Lead:** DevOps / Platform Engineering On-Call
- **Database Specialist:** DBA Team
- **Recruitment Application Architect:** Recruitment Subsystem Lead
- **Escalation Threshold:** Any SEV 1 or SEV 2 alert firing continuously for > 5 minutes triggers immediate rollback.

