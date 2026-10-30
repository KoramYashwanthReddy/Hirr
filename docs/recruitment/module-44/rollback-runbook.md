# HirrApp Module 44: Production Rollback Runbook

## 1. Rollback Trigger Criteria

An immediate rollback of a deployed release to the previous known-good version must be initiated under any of the following conditions:
1. **Readiness Probe Failure:** Application readiness probe `/actuator/health/readiness` fails to report `UP` within 60 seconds of container launch.
2. **Elevated Error Budget Burn (SEV 1):** HTTP 5xx error rate exceeds 2.0% for > 3 minutes post-cutover.
3. **Core Recruitment Outage:** Candidate application submissions or recruiter stage transitions fail completely.
4. **Database Pool Saturation:** HikariCP pending connection borrowers stall > 30s with zero self-recovery.
5. **Data Corruption or Invariant Breach:** Illegal state transitions or tenant isolation leakage detected in audit logs.

---

## 2. Artifact Identification & Previous Known-Good Version

- **Previous Known-Good Container Image:** `hyrrapp-backend:1.43.0` (or prior release tag stored in image registry).
- **Previous Known-Good Executable JAR:** Maintained on deployment host as `hyrrapp.jar.bak` or `target/hyrrapp.jar.original`.
- **Configuration Compatibility:** The previous version operates seamlessly with the current environment configuration. No secret or environment variable removals are required.

---

## 3. Step-by-Step Rollback Execution Procedure

### Step 1: Re-Route Ingress Traffic (If Blue-Green / Load Balancer)
Immediately shift ingress traffic away from the degraded target instances back to the previous stable target group.

### Step 2: Roll Back Container Deployment
```bash
# Redeploy previous known-good container image
docker stop hyrrapp-backend
docker rm hyrrapp-backend

# Start previous container version (e.g. 1.43.0)
docker run -d \
  --name hyrrapp-backend \
  --network hyrrapp-net \
  -p 8080:8080 \
  --env-file /etc/hyrrapp/prod.env \
  hyrrapp-backend:1.43.0
```

### Step 3: Standalone Host / Systemd Rollback (If Non-Containerized)
```powershell
# Stop degraded instance
Stop-Process -Name java -Force

# Restore previous verified artifact
Copy-Item target\hyrrapp.jar.original target\hyrrapp.jar -Force

# Restart backend process with production profile
java -jar target\hyrrapp.jar --spring.profiles.active=prod
```

### Step 4: Strict Database Rollback Safeguard
> [!CAUTION]
> **DO NOT REVERSE DATABASE MIGRATIONS.**
> Reverting application code from version $N+1$ to $N$ does NOT require down-migrations. Because all migrations follow the non-destructive expand-contract pattern, version $N$ application code is completely compatible with the expanded database schema.
> Running `DROP TABLE` or destructive rollbacks risks permanent data loss of applications submitted during the release window.

---

## 4. Post-Rollback Health & Workflow Verification

Verify system recovery within 2 minutes:
1. **Check Readiness:**
   ```bash
   curl -i http://localhost:8080/actuator/health/readiness
   # Expected: HTTP 200 {"status":"UP"}
   ```
2. **Check Recruitment Subsystem:**
   ```bash
   curl -i http://localhost:8080/actuator/health/recruitmentSubsystem
   # Expected: {"status":"UP", "details":{"healthStatus":"HEALTHY"}}
   ```
3. **Execute Smoke Query:**
   - Query candidate applications list (`GET /api/v1/applications/my-applications`).
   - Query recruiter pipeline board.
4. **Verify Outbox Drain:**
   - Confirm outbox background poller resumes event dispatching: `hyrrapp.recruitment.outbox.backlog < 10`.

---

## 5. Secondary Recovery: Escalation on Failed Rollback

If rollback itself fails to restore service:
1. Isolate the node from load balancer routing immediately to prevent cascading errors.
2. Check PostgreSQL connection status: verify database did not exhaust global connection limit (`max_connections`).
3. Restore from the pre-deployment database snapshot only if data corruption occurred and DBA authorization is granted.
4. Escalate to the Executive Incident Management Team.

