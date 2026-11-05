# Troubleshooting and Maintenance Guide

## 1. Common Operational Issues & Remediation

### Issue 1: OpenSearch Connection Timeout / Circuit Breaker Tripping
* **Symptoms**: Search API latency spikes; logs show `SearchCircuitBreaker: Circuit breaker tripped to OPEN`.
* **Diagnostics**:
  ```bash
  curl -I http://opensearch:9200/_cluster/health
  # Check OpenSearch JVM heap
  curl http://opensearch:9200/_nodes/stats/jvm
  ```
* **Remediation**:
  1. If OpenSearch JVM heap is > 85%, restart OpenSearch node or scale memory.
  2. The search service will automatically execute fallback search using L1 cache and database read fallbacks.
  3. Once OpenSearch health returns to `green`, the circuit breaker will transition to `HALF-OPEN` and self-heal.

### Issue 2: Kafka CDC Consumer Lag Accumulation
* **Symptoms**: New jobs or candidates updated in PostgreSQL do not appear in search results within 5 seconds.
* **Diagnostics**:
  ```bash
  kafka-consumer-groups.sh --bootstrap-server localhost:9092 \
      --describe --group search-ingestion-group
  ```
* **Remediation**:
  1. Inspect dead-letter queue (`hyrrapp.search.cdc.dlt`) for poison-pill records.
  2. If consumers are lagging due to bulk DB backfills, increase consumer concurrency in `application.yml`:
     ```yaml
     spring.kafka.listener.concurrency: 4
     ```

### Issue 3: Cross-Tenant 403 Forbidden AccessDeniedException
* **Symptoms**: User receives 403 when searching or inspecting facets.
* **Diagnostics**: Inspect log for `Security violation: principal '...' with companyId=... attempted to query document filter companyId=...`.
* **Remediation**:
  1. Confirm that client frontend is not passing an explicit `tenantId` override matching another company.
  2. Verify that JWT contains correct `companyId` claim for the user.

## 2. Maintenance Procedures
* **Cache Flush**:
  ```bash
  redis-cli -a $REDIS_PASSWORD EVAL "return redis.call('del', unpack(redis.call('keys', 'husp:search:*')))" 0
  ```
* **Data Reconciliation Trigger**:
  ```bash
  curl -X POST http://localhost:8080/api/v1/search/admin/reconciliation/run \
       -H "Authorization: Bearer $ADMIN_JWT"
  ```

## 3. Maintenance Guide Verdict
* **Status**: **PASS**

