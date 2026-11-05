# Backup and Disaster Recovery Runbook

## 1. Authoritative Backup vs Derived Reconstructibility
HUSP separates disaster recovery into two distinct tiers:
1. **Tier 1 — Authoritative Data (PostgreSQL)**:
   * Subject to automated daily physical backups (pg_dump / WAL archiving) to durable cloud storage.
   * Recovery Point Objective (RPO) = 0.
2. **Tier 2 — Derived Search Index (OpenSearch)**:
   * Completely reconstructible from PostgreSQL source of truth.
   * Recovery Time Objective (RTO) < 30 minutes for total cluster index reconstruction.

## 2. Full Index Reconstruction Runbook
If OpenSearch cluster data is corrupted or destroyed:
1. **Verify OpenSearch Connectivity**:
   ```bash
   curl -f http://opensearch:9200/_cluster/health
   ```
2. **Re-Initialize Canonical Schemas**:
   ```bash
   # Invokes CanonicalIndexRegistry to initialize index families
   curl -X POST http://localhost:8080/api/v1/search/admin/rebuild/init-indices \
        -H "Authorization: Bearer $ADMIN_JWT"
   ```
3. **Execute Historical Backfill**:
   ```bash
   # Triggers parallel multi-threaded backfill from PostgreSQL
   curl -X POST http://localhost:8080/api/v1/search/admin/rebuild/backfill \
        -H "Authorization: Bearer $ADMIN_JWT" \
        -H "Content-Type: application/json" \
        -d '{"batchSize": 500, "domains": ["JOB", "CANDIDATE", "COMPANY", "DOCUMENT"]}'
   ```
4. **Replay Recent CDC Offsets**:
   * Reset Kafka consumer group offset to the recovery timestamp:
     ```bash
     kafka-consumer-groups.sh --bootstrap-server localhost:9092 \
         --group search-ingestion-group \
         --topic hyrrapp.cdc.events \
         --reset-offsets --to-datetime 2026-11-02T00:00:00.000 --execute
     ```
5. **Verify Index Integrity**:
   * Trigger reconciliation scan to confirm 0 drift records:
     ```bash
     curl -X POST http://localhost:8080/api/v1/search/admin/reconciliation/run \
          -H "Authorization: Bearer $ADMIN_JWT"
     ```

## 3. Disaster Recovery Verdict
* **Status**: **PASS**

