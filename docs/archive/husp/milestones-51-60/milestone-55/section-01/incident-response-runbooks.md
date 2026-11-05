# Module 55 — Search Incident Response Operational Runbooks

## 1. Runbook Architecture and Safety Directives

> [!CAUTION]
> **Safety Invariants**:
> - Never execute destructive SQL statements (`DROP TABLE`, `TRUNCATE`) or cluster delete commands (`DELETE /_all`) without explicit written change authorization.
> - PostgreSQL is the single authoritative source of truth. OpenSearch is derived and can be rebuilt safely via Module 51 reindexing or Module 52 recovery runbooks.
> - Tenant isolation overrides operational speed: if cross-tenant leakage is suspected, isolate the query endpoint immediately.

---

## 2. Runbook Catalog (15 Common Failure Scenarios)

### Runbook 01: Search API Unavailable (HTTP 500 / 503)
* **Symptoms**: Public and recruiter search requests return 503 Service Unavailable or 500 Internal Error.
* **Severity**: SEV-1 (if all domains down) or SEV-2.
* **Immediate Mitigation**:
  1. Check pod status: `kubectl get pods -l app=hyrrapp-search-service`.
  2. Inspect `/actuator/health` to identify which component is down.
  3. If OpenSearch is down, verify whether circuit breaker is tripped; enable local projection fallback if needed.

---

### Runbook 02: OpenSearch Cluster Unavailable (Red / Unreachable)
* **Symptoms**: Search logs report `ConnectException` or `CircuitBreakerOpenException` to OpenSearch host.
* **Severity**: SEV-1.
* **Immediate Mitigation**:
  1. Inspect cluster state: `curl -s -X GET "http://localhost:9200/_cluster/health?pretty"`.
  2. Check for unassigned shards: `curl -s -X GET "http://localhost:9200/_cat/shards?v&h=index,shard,prirep,state,unassigned.reason"`.
  3. Check disk storage: ensure nodes have $> 15\%$ free disk space to avoid flood-stage watermarks.
  4. If indices are corrupted, execute point-in-time snapshot recovery using `SearchDisasterRecoveryService`.

---

### Runbook 03: Search Latency Suddenly Increases (p95 > 500ms)
* **Symptoms**: Latency alert fires; UI search spinners persist.
* **Severity**: SEV-2.
* **Immediate Mitigation**:
  1. Inspect slow log in OpenSearch: `curl -s -X GET "http://localhost:9200/_nodes/hot_threads"`.
  2. Verify Redis cache hit rate via `/api/v1/search/admin/observability/summary`. If cache hit rate dropped below 50%, verify Redis memory.
  3. Check application pod CPU and memory utilization.

---

### Runbook 04: Search Error Rate Spikes (> 5%)
* **Symptoms**: `SearchHighErrorRate` alert triggers; error counters spike.
* **Severity**: SEV-2.
* **Immediate Mitigation**:
  1. Inspect error classification in `SearchOperationMetrics.getLocalCountersSnapshot()`.
  2. Identify if errors are `dependency_unavailable`, `timeout`, or `circuit_open`.
  3. If transient network blip, verify if retry executor is dampening errors.

---

### Runbook 05: PostgreSQL Authoritative Database Unavailable
* **Symptoms**: HikariCP connection timeout; Spring Data repository queries fail.
* **Severity**: SEV-1.
* **Immediate Mitigation**:
  1. Check database master status and replica failover.
  2. Inspect connection pool saturation: verify active connections.
  3. Verify network security groups and database credentials.

---

### Runbook 06: Redis Cache Unavailable
* **Symptoms**: Logs report `RedisConnectionException`; cache health indicator reports DOWN.
* **Severity**: SEV-3.
* **Immediate Mitigation**:
  1. Verify that `DualTierSearchCacheManager` automatically degraded to Caffeine L1 cache without crashing requests.
  2. Restart Redis container / cluster instance.
  3. Upon Redis recovery, trigger cache rewarming via `/api/v1/search/admin/cache/warm`.

---

### Runbook 07: Kafka Consumer Lag Increases (> 1,000 messages)
* **Symptoms**: Lag alert fires on consumer group `husp-search-ingestion-v1`.
* **Severity**: SEV-3.
* **Immediate Mitigation**:
  1. Check consumer thread state in `SearchIngestionWorker`.
  2. Check Dead Letter Topic (`hyrrapp.search.ingestion.dlt`) for poisoned messages.
  3. If unblocked, scale consumer instances up to partition limit (3 pods).

---

### Runbook 08: Search Indexing Stops
* **Symptoms**: Ingestion worker running but 0 documents indexed despite CDC events being produced.
* **Severity**: SEV-2.
* **Immediate Mitigation**:
  1. Verify consumer group offset commitment.
  2. Check OpenSearch write block status: `GET /_settings?include_defaults=true`.
  3. Reset consumer group offset if offset was committed past unindexed batches.

---

### Runbook 09: Search Index Becomes Stale (> 30s drift)
* **Symptoms**: Newly created jobs or updated candidate resumes do not appear in search results.
* **Severity**: SEV-3.
* **Immediate Mitigation**:
  1. Verify transactional outbox polling in `hyrrapp-jobs-service` and `hyrrapp-profile-service`.
  2. Verify Kafka CDC pipeline throughput.
  3. Trigger targeted reconciliation for stale company: `POST /api/v1/search/admin/reconciliation/run`.

---

### Runbook 10: Search Results Inconsistent with Source Database
* **Symptoms**: Discrepancies reported between PostgreSQL entities and search cards.
* **Severity**: SEV-3.
* **Immediate Mitigation**:
  1. Execute `SearchDataValidationOrchestrator` audit run.
  2. Trigger auto-repair on discrepancies detected.

---

### Runbook 11: Cross-Tenant or Unauthorized Search Results Detected
* **Symptoms**: Company A recruiter views candidate notes or private requisitions belonging to Company B.
* **Severity**: **SEV-1 (CRITICAL SECURITY INCIDENT)**.
* **Immediate Mitigation**:
  1. **Immediate Quarantine**: Invalidate offending auth tokens; isolate affected search endpoint if widespread.
  2. Audit `SearchSecurityFilter` and `TenantIsolationValidator` logs.
  3. Re-verify that `SearchPrincipal.getCompanyId()` is strictly enforced on all filter clauses.

---

### Runbook 12: Deleted Records Reappear in Search
* **Symptoms**: Candidate requested GDPR deletion, but candidate profile appears in search queries.
* **Severity**: **SEV-1 (CRITICAL PRIVACY BREACH)**.
* **Immediate Mitigation**:
  1. Query `SearchTombstoneRepository` to verify if tombstone exists.
  2. Force immediate hard deletion across OpenSearch indices using `SearchDataDeletionService.purgeUser(...)`.
  3. Flush Redis L2 cache keys for affected domain.

---

### Runbook 13: Failed Index Migration / Zero-Downtime Reindexing Abort
* **Symptoms**: Migration orchestrator aborted; aliases pointing to empty or half-indexed index.
* **Severity**: SEV-2.
* **Immediate Mitigation**:
  1. Verify alias pointers: `GET /_alias/hyrrapp_jobs_v1`.
  2. Roll back alias pointer to previous stable index version (e.g. `hyrrapp_jobs_v1_backup`).
  3. Inspect migration log for bulk write rejections.

---

### Runbook 14: Application Instance Failure (Pod Crash / OOM)
* **Symptoms**: Pod in `CrashLoopBackOff`; memory usage exceeded container limit.
* **Severity**: SEV-2 (if single pod); SEV-1 (if multiple pods).
* **Immediate Mitigation**:
  1. Inspect pod exit code: `Exit Code 137` indicates container OOM killer.
  2. Review JVM heap limits: ensure `-Xmx` is set to $75\%$ of container memory.
  3. Check thread dumps for connection leaks.

---

### Runbook 15: Search Disaster Recovery Operation Fails
* **Symptoms**: Automated snapshot restoration failed; `SearchDisasterRecoveryService` returns FAILED status.
* **Severity**: SEV-1.
* **Immediate Mitigation**:
  1. Inspect `SearchRecoveryPreflightReport` to identify failure cause (e.g. repository storage permission error).
  2. Verify S3/NFS snapshot repository connectivity.
  3. Fall back to clean index recreation and database full-table reindexing.

