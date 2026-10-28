# HirrApp Jobs Platform — Production Operations Runbook

**Document ID:** `RB-JOBS-OPS-001`  
**Target Subsystem:** Jobs Subsystem (Modules 01–38)  
**System Architecture:** Modular Monolith (Spring Boot 4.x / Java 21)  
**Primary Database:** PostgreSQL 16+  
**Cache & Rate Limiting:** Redis 7+ (with memory fallback)  
**Status:** Verified Operational Procedure & Architectural Baseline  

---

## 1. System Overview & Architecture

HirrApp is deployed as a **modular monolith** packaged into a single executable fat JAR (`hyrrapp.jar`). All domain modules—including Jobs Lifecycle, Dynamic Forms Engine, Subscriptions & Metering, Recruiter Workspaces, Candidate Pipelines, and Platform Governance—run in-process within the Spring Boot application container.

```
                    +---------------------------------------+
                    |          HTTPS Ingress / ALB          |
                    +-------------------+-------------------+
                                        |
                         (Port 8080 / HTTP traffic)
                                        |
                    +-------------------v-------------------+
                    |         HirrApp Pod / Container       |
                    |           (Temurin JRE 21)            |
                    |                                       |
                    |  +---------------------------------+  |
                    |  |   Spring Security & JWT Filter  |  |
                    |  +----------------+----------------+  |
                    |                   |                   |
                    |  +----------------v----------------+  |
                    |  |   Jobs Modular Monolith Layer   |  |
                    |  |  (Management, Quotas, Forms,    |  |
                    |  |   Lifecycle, Search, Workflow)  |  |
                    |  +--------+---------------+--------+  |
                    +-----------|---------------|-----------+
                                |               |
           (Spring Data JPA)    |               |  (Lettuce / Fallback)
                                |               |
           +--------------------v--+         +--v-----------------+
           |   PostgreSQL 16+     |         |   Redis Cluster    |
           |   (Dedicated Port)   |         |   (Cache/Counters) |
           +-----------------------+         +--------------------+
```

---

## 2. Application Startup and Shutdown Procedures

### 2.1 Prerequisites
1. **Java Runtime:** Eclipse Temurin or OpenJDK 21.0.12+ LTS 64-bit.
2. **PostgreSQL Database:** Running, schema migrations applied (`V01` through `V87`), network connectivity verified.
3. **Environment Variables:** Production profile active (`SPRING_PROFILES_ACTIVE=prod`), all mandatory secrets supplied (see Section 3).
4. **Ports:** Port `8080` (or configured `${PORT}`) open and unbound.

### 2.2 Standard Startup Command
```bash
# Production launch with memory limits and garbage collection tuning
java -Xms1024m -Xmx2048m \
     -XX:+UseG1GC \
     -XX:+ExitOnOutOfMemoryError \
     -Dspring.profiles.active=prod \
     -jar target/hyrrapp.jar
```

### 2.3 Container / Kubernetes Startup
When executing via Kubernetes:
```bash
kubectl apply -k deploy/k8s/
kubectl rollout status deployment/careertrack-backend -n hyrrapp-prod --timeout=180s
```

### 2.4 Health Probe Verification
Immediately after launch, verify both liveness and readiness probes:
```bash
# 1. Liveness Probe (process is responsive)
curl -s -f http://localhost:8080/actuator/health/liveness | jq .
# Expected: {"status":"UP"}

# 2. Readiness Probe (database connection validated)
curl -s -f http://localhost:8080/actuator/health/readiness | jq .
# Expected: {"status":"UP","components":{"db":{"status":"UP"},"readinessState":{"status":"UP"}}}
```

### 2.5 Graceful Shutdown
HirrApp is configured with `server.shutdown: graceful` (30-second timeout):
1. **SIGTERM (Default K8s termination):**
   - Ingress halts routing new HTTP traffic to the pod.
   - Spring Boot finishes processing inflight HTTP requests (up to 30s).
   - In-flight `@Async` and `@Scheduled` tasks finish execution.
   - Database connection pools (`HikariPool`) and Redis Lettuce pools drain cleanly.
2. **SIGKILL:** Used strictly after the 30-second grace period expires.

---

## 3. Configuration & Secret Management

### 3.1 Mandatory Production Environment Variables
| Variable Name | Description | Default / Example | Security Requirement |
| :--- | :--- | :--- | :--- |
| `SPRING_PROFILES_ACTIVE` | Active Spring profile | `prod` | Strictly `prod` |
| `SPRING_DATASOURCE_URL` | PostgreSQL JDBC connection string | `jdbc:postgresql://<db-host>:5432/hyrrapp_prod` | TLS required (`sslmode=require`) |
| `SPRING_DATASOURCE_USERNAME` | Application DB user | `hyrrapp_app` | Least-privilege role |
| `SPRING_DATASOURCE_PASSWORD` | Application DB password | *(Secret)* | Minimum 32 chars, Vault/K8s Secret |
| `JWT_SECRET` | 256-bit HMAC signing key | *(Secret)* | Min 64 chars hex/base64; never committed |
| `HYRRAPP_INTERNAL_SERVICE_KEY` | Inter-service auth token | *(Secret)* | Min 32 chars; never committed |
| `SPRING_REDIS_HOST` | Redis endpoint | `redis.prod.internal` | Internal private VPC |
| `SPRING_REDIS_PORT` | Redis port | `6379` | Internal VPC port |
| `SPRING_REDIS_PASSWORD` | Redis auth token | *(Secret)* | Secure token or IAM auth |
| `HYRRAPP_REDIS_ENABLED` | Toggle Redis connection | `true` | `false` activates memory fallback |
| `HYRRAPP_FILE_UPLOAD_DIR` | Local/mounted uploads directory | `/var/data/hyrrapp/uploads` | Persistent volume mount |

### 3.2 Secret Leak Prevention
- Never pass secrets via CLI arguments (`-Djwt.secret=...`) where visible in `ps aux`.
- Inject secrets exclusively via environment variables from sealed Kubernetes Secrets, AWS Secrets Manager, or HashiCorp Vault.
- Actuator endpoints `/actuator/env`, `/actuator/configprops`, and `/actuator/beans` are strictly restricted (`include: health,info,metrics,prometheus`).

---

## 4. Database Migration Management

### 4.1 Architecture & Strategy
- HirrApp maintains standard versioned SQL migrations in `src/main/resources/db/manual/` (`V01__...` through `V87_1__jobs_audit_history_and_observability.sql`).
- In `prod`, Hibernate schema generation is locked down:
  ```yaml
  spring:
    jpa:
      hibernate:
        ddl-auto: validate
    sql:
      init:
        mode: never
  ```
- **Rule:** Schema mutations MUST be applied before rolling out new application binaries via the dedicated Kubernetes migration Job (`deploy/k8s/10-migration-job.yaml`).

### 4.2 Migration Pre-Flight Protocol
1. Take a fresh pre-migration snapshot/backup (see `RB-JOBS-BK-001`).
2. Verify database connection permissions (`hyrrapp_migrator` user).
3. Validate that migration script names follow strict lexical order: `V<Major>_<Minor>__<description>.sql`.
4. Ensure no uncommitted locks exist on core tables (`job_postings`, `job_posting_quotas`, `job_applications`).

---

## 5. Redis Failure, Cache Invalidation & Recovery

### 5.1 Architecture & Failure Mode
Redis is utilized for:
- Job discovery query caching (`jobs:search:...`)
- Rate limiting request counters (`ratelimit:jobs:...`)
- Star count caching (`jobs:stars:...`)
- Idempotency key deduplication (`idempotency:...`)

**Critical Operational Invariant (Fail-Open):**
HirrApp implements a resilient fallback architecture (`hyrrapp.redis.fallback-to-memory: true`).
- If Redis is unreachable at startup or crashes during execution, the application logs a warning (`REDIS_CONNECTION_FAILURE: Falling back to in-memory ConcurrentHashMap cache`) and continues serving traffic.
- Business transactions (job creation, publishing, application submission, quota reservation) query authoritative PostgreSQL data directly and DO NOT fail.

### 5.2 Redis Outage Recovery Procedure
1. **Diagnosis:** Check actuator Redis health or application logs:
   ```bash
   grep "RedisException" /var/log/hyrrapp/application.log
   ```
2. **Service Restoration:** Restart or failover the Redis primary node.
3. **Cache Invalidation / Warm-up:**
   - Redis cache contains disposable acceleration data. No durable restore is required.
   - Flush stale keys if split-brain occurred:
     ```bash
     redis-cli -h $SPRING_REDIS_HOST -p $SPRING_REDIS_PORT -a $SPRING_REDIS_PASSWORD KEYS "jobs:*" | xargs redis-cli DEL
     ```
   - Normal API traffic automatically re-populates the cache from PostgreSQL.

---

## 6. Authentication & Security Incident Response

### 6.1 Compromised `JWT_SECRET`
If the JWT signing secret is leaked:
1. **Rotate Secret:** Immediately generate a cryptographically secure 256-bit key:
   ```bash
   openssl rand -base64 48
   ```
2. **Deploy Updated Secret:** Update Kubernetes secret `careertrack-backend-secret` and perform a rolling restart:
   ```bash
   kubectl rollout restart deployment/careertrack-backend -n hyrrapp-prod
   ```
3. **Impact:** All active client sessions are immediately invalidated; users must re-authenticate.
4. **Audit Log Inspection:** Inspect `job_audit_logs` and HTTP access logs for unauthorized actions originating from unexpected IP addresses during the exposure window.

### 6.2 IDOR or Tenant Isolation Breach Alert
If unauthorized access to cross-tenant or individual job drafts is reported:
1. Query audit trail for target job ID:
   ```sql
   SELECT * FROM job_audit_logs 
   WHERE entity_id = '<JOB_ID>' 
   ORDER BY created_at DESC;
   ```
2. Verify caller principal versus `user_id` / `company_id`.
3. If defect in query filtering is suspected, engage Forward-Fix procedure (Section 9).

---

## 7. Failed Scheduled Tasks & Event Outbox Recovery

### 7.1 Background Automation Architecture
HirrApp utilizes scheduled tasks (`@Scheduled`) and transactional outbox tables (`outbox_events`) to handle:
- Expired job automatic transition (`ACTIVE` → `CLOSED`)
- Job alert email dispatching
- Audit event batch flushes

### 7.2 Outbox Processing Failure & Stuck Events
If outbox events remain in `PROCESSING` state due to node crash:
1. Identify stuck events:
   ```sql
   SELECT id, event_type, payload, status, retry_count, updated_at 
   FROM outbox_events 
   WHERE status = 'PROCESSING' AND updated_at < NOW() - INTERVAL '15 minutes';
   ```
2. Reset stuck events to `PENDING` to trigger automated retry:
   ```sql
   UPDATE outbox_events 
   SET status = 'PENDING', retry_count = retry_count + 1, updated_at = NOW() 
   WHERE status = 'PROCESSING' AND updated_at < NOW() - INTERVAL '15 minutes';
   ```
3. Check dead-letter / failed events:
   ```sql
   SELECT * FROM outbox_events WHERE status = 'FAILED' ORDER BY updated_at DESC LIMIT 50;
   ```

---

## 8. Incident Severity Classification & Escalation

| Severity | Definition | Target MTTR | Escalation Path |
| :--- | :--- | :--- | :--- |
| **P1 — Critical** | Complete service outage, database down, auth failure blocking all users, data corruption. | < 30 mins | On-Call Lead, SRE, DBRE, Head of Eng |
| **P2 — High** | Core jobs workflow broken (job publishing, apply flow, quota checks), degradation without fallback. | < 2 hours | Core Backend Engineer, SRE |
| **P3 — Medium** | Non-core feature failure (job search cache degraded, notifications delayed, UI styling glitch). | < 8 hours | Domain Engineer |
| **P4 — Low** | Minor cosmetic defect, non-blocking log warning, documentation issue. | Next release | Backlog / Scrum Team |

---

## 9. Rollback and Forward-Fix Strategy

### 9.1 Application Rollback
If a defect is identified immediately post-deployment:
```bash
# 1. Rollback deployment to previous revision
kubectl rollout undo deployment/careertrack-backend -n hyrrapp-prod

# 2. Monitor rollback progress
kubectl rollout status deployment/careertrack-backend -n hyrrapp-prod

# 3. Verify health probes
curl -f http://localhost:8080/actuator/health/readiness
```

### 9.2 Database Forward-Fix Invariant
**CRITICAL RULE:** Database schema migrations are **forward-only**.
- Never execute `DROP TABLE` or destructive column drops as a quick rollback.
- If a migration introduced a backwards-incompatible column constraint, deploy a **Forward-Fix migration** (`V<Next>__fix_...sql`) that relaxes the constraint without destroying data.

---

## 10. Post-Deployment Verification (Smoke Checklist)

Upon any production release or recovery event, run the automated smoke suite:
```bash
node scripts/smoke-test.mjs --target=http://localhost:8080 --timeout=5000
```
Or execute manual API checks:
1. `GET /actuator/health/liveness` -> HTTP 200 `UP`
2. `GET /actuator/health/readiness` -> HTTP 200 `UP`
3. `GET /api/jobs/search?page=0&size=10` -> HTTP 200 `OK`
4. `GET /api/v1/jobs/manage/mine` (without token) -> HTTP 401 `Unauthorized`
5. `GET /` -> HTTP 200 `OK` (HTML index asset delivered)
