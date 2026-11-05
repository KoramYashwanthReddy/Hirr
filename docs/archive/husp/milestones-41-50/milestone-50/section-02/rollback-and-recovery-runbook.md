# Hirr Unified Search Platform (HUSP) — Module 50: Rollback and Recovery Runbook

## 1. Rollback Trigger Matrix

An emergency rollback must be initiated immediately if any of the following operational conditions are met post-deployment:

| Trigger Indicator | Metric / Observation | Immediate Action |
|---|---|---|
| **Process Crash / OOM** | Container exits repeatedly with non-zero exit code | Roll back container image to previous known-good SHA |
| **Unhealthy Readiness** | `/actuator/health/readiness` remains `DOWN` > 60s | Halt traffic; revert deployment |
| **Elevated Error Rate** | HTTP 5xx responses exceed 1.0% over a 2-minute window | Roll back deployment |
| **Security Boundary Violation** | Tenant parameter tampering or cross-role leak detected | Immediate rollback; invalidate cached tokens |
| **Search Degraded** | Query p95 latency exceeds 500ms or OpenSearch circuit breaker trips OPEN | Revert deployment or engage local projection fallback |

---

## 2. Step-by-Step Rollback Execution

### Step 1: Identify Previous Verified Artifact
Identify the prior verified deployment tag or Git commit SHA:
```bash
# Inspect release deployment log or git commit history
PREVIOUS_SHA=$(git rev-parse HEAD~1 --short)
echo "Reverting to previous stable image: hyrrapp-search-service:${PREVIOUS_SHA}"
```

### Step 2: Restore Previous Container Version
```bash
# 1. Update container definition to point to PREVIOUS_SHA
# 2. Recreate container instance
docker-compose -f docker-compose.microservices.yml up -d --no-deps hyrrapp-search-service

# 3. Verify previous version startup
docker-compose -f docker-compose.microservices.yml logs -f --tail=50 hyrrapp-search-service
```

### Step 3: Evict Ephemeral Search Caches
To prevent cached data from the failed deployment from serving stale or incompatible payloads to the restored version, purge search caches:
```bash
# Call privileged cache eviction endpoint
curl -s -X POST -H "Authorization: Bearer ${ADMIN_TOKEN}" \
  http://localhost:8088/api/v1/search/admin/governance/cache/clear
```

### Step 4: Verify Post-Rollback Health & APIs
Execute post-deployment verification sequence:
```bash
# 1. Check readiness
curl -f http://localhost:8088/actuator/health/readiness || exit 1

# 2. Run public smoke test
curl -f "http://localhost:8088/api/v1/search/jobs?q=engineer&size=1" || exit 1

# 3. Confirm tenant isolation
curl -s -o /dev/null -w "%{http_code}" http://localhost:8088/api/v1/search/candidates?q=sarah
# (Must return 403 Forbidden)
```

---

## 3. Data Store Rollback Safety Guarantees

1. **PostgreSQL**: Because all database schema changes are additive (`CREATE TABLE IF NOT EXISTS`), rolling back the application does NOT require dropping columns or altering database state.
2. **OpenSearch**: Physical indices and aliases remain intact. The previous application version continues querying the stable aliases (`husp-*-search-v1`).
3. **Kafka Event Offsets**: Consumer group `husp-search-ingestion-v1` resumes reading uncommitted events from Kafka. Tombstones guarantee no deleted records are resurrected.
4. **Audit Log**: The rollback event, triggering actor, and reason are logged into the search governance audit table.

