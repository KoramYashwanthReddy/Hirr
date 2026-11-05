# Module 16 — Known Gaps and Blockers

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 16 — Index Reconciliation, Replay, and Recovery  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Blockers

- **Zero Critical Blockers:** All Module 16 core functionality, schema migrations, orchestration logic, repair policies, event recovery services, and automated tests are implemented and passing without failure.

---

## 2. In-Scope Implementation Boundaries & Future Work

1. **Module 17 Scope Separation (Search Data Validation and Source-to-Index Consistency):**
   - Module 16 implements the core mechanics of discrepancy discovery, bounded repairs, and event replay.
   - Continuous automated integrity checks, scheduled consistency sampling, and automated deep validation routines are explicitly allocated to **Module 17**.
2. **Reverse OpenSearch-to-PostgreSQL Orphan Scans:**
   - Current implementation scans forward from PostgreSQL to OpenSearch, effectively detecting missing documents, stale documents, and ineligible documents.
   - A full reverse-scroll orphan scan (identifying OpenSearch documents where the database record was hard-deleted without soft-delete flags) can be run on demand using OpenSearch point-in-time (PIT) scans in Module 17/18.
3. **External Job Scheduling:**
   - The orchestrator provides programmatic and transactional APIs for reconciliation runs. Cron triggers or Airflow DAG orchestration can invoke these runs via Spring Batch or Scheduled Tasks in subsequent modules.

