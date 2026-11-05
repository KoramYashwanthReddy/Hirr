# Module 13 — Retention and Operational Safety Policies

## 1. Overview
The transactional outbox table (`job_search_outbox_events`) accumulates records proportional to business mutation frequency. Without proactive retention management, outbox tables grow unbounded, degrading index performance, increasing storage overhead, and lengthening backup and vacuum operations.

---

## 2. Retention Policy

### 2.1 Published Records
* **Retention Period**: 7 days (168 hours) post-`published_at`.
* **Rationale**: 7 days provides an ample buffer for auditing, troubleshooting ingestion incidents, re-driving downstream index pipelines, and replaying CDC logs if necessary.
* **Deletion Eligibility**: Rows where `status = 'PUBLISHED'` AND `published_at < NOW() - INTERVAL '7 DAYS'`.

### 2.2 Pending Records
* **Retention Policy**: NEVER delete `PENDING` records automatically.
* **Rationale**: Deleting pending events leads to silent data loss between the business database and the search index.
* **Alert Threshold**: Pending records older than 10 minutes trigger P2 alerts; older than 1 hour trigger P1 alerts.

### 2.3 Failed Records
* **Retention Policy**: Retain indefinitely or until manually resolved/archived to a dead-letter archive table.
* **Alert Threshold**: Any row transitioning to `FAILED` immediately increments alert telemetry.

---

## 3. Purging and Maintenance Mechanisms

### 3.1 Batch Purge (Low-Volume Operations)
For microservices processing under 100,000 mutations/day, a scheduled Spring task or cron job executes off-peak chunked deletion:
```sql
DELETE FROM job_search_outbox_events
WHERE id IN (
    SELECT id FROM job_search_outbox_events
    WHERE status = 'PUBLISHED'
      AND published_at < NOW() - INTERVAL '7 DAYS'
    LIMIT 1000
);
```
Chunking prevents long-running transactions, lock escalation, and replica lag.

### 3.2 Declarative Table Partitioning (High-Volume Operations)
For enterprise clusters with higher mutation volume:
* The outbox table can be partitioned by `RANGE (created_at)` (e.g., daily or weekly partitions).
* Purging consists of dropping historical partitions (`DROP TABLE job_search_outbox_events_y2026m10d24`), which is instantaneous and avoids vacuum churn.

---

## 4. Operational Safety Guardrails
1. **No Destructive Automated Purging in Module 13**:
   Module 13 establishes the schema, indexes, and write path. Automated purging jobs will be scheduled once the Module 14 Kafka relay is active and verified in production.
2. **Payload Compaction**:
   Outbox events store minimized reference payloads (IDs, status, version, timestamps), keeping average row size small (< 1 KB) and ensuring millions of events occupy only a few hundred megabytes.

