# Module 17 — Known Gaps and Blockers

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 17 — Search Data Validation and Source-to-Index Consistency  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Blockers

- **Zero Critical Blockers:** All Module 17 core functionality, schema validations, privacy guards, tenant isolation checks, mapping inspections, and automated test suites are implemented and verified.

---

## 2. In-Scope Implementation Boundaries & Observations

1. **Phase Boundary (Phase 3 vs. Phase 4):**
   - Module 17 concludes **Phase 3 (Data Ingestion and Index Synchronization)**.
   - It establishes the formal verification layer over Modules 12–16.
   - Public query APIs, search request validation, and retrieval controllers are strictly reserved for **Phase 4 (Query Processing and Search Experience)** starting with **Module 18 (Unified Search API and Request Validation)**.
2. **Reverse Index-to-Source Deep Scroll Scans:**
   - Current validation scans forward from PostgreSQL to OpenSearch. This covers 100% of missing documents, stale records, ineligible retained documents, and schema/privacy violations.
   - Reverse orphan scans (identifying OpenSearch documents whose source row was hard-deleted from PostgreSQL without tombstone flags) will be complemented by Point-in-Time (PIT) background scans in later maintenance modules.
3. **Cluster Health Dependency:**
   - In offline test environments without a live OpenSearch cluster, the orchestrator evaluates mappings and envelopes in simulation mode, accurately marking coverage limitations rather than misdiagnosing missing cluster connectivity as data corruption.

