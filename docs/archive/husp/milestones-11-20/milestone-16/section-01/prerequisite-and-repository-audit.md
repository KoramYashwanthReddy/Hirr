# Module 16 — Prerequisite and Repository Audit

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 16 — Index Reconciliation, Replay, and Recovery  
**Phase:** 3 — Data Ingestion and Index Synchronization  
**Status:** Certified / Complete  

---

## 1. Architectural Baseline & Repository Inspection

Prior to implementing Module 16, a systematic inspection of the repository was conducted across existing services, domain schemas, and historical modules:

1. **Authoritative Source of Truth:**
   - PostgreSQL remains the immutable source of truth for all transactional business entities (`jobs`, `candidates`, `companies`, `documents`).
   - Ingestion pipelines (Modules 13, 14, 15) stream updates asynchronously via Kafka into the derived OpenSearch indices.
   - Any transient failure, network disruption, worker crash, or timing anomaly during ingestion could leave OpenSearch missing, stale, or containing orphaned documents.

2. **Ingestion Foundations (Modules 13, 14, 15):**
   - Module 13 established `search_outbox_events` and transactional change capture.
   - Module 14 established Kafka topic topology (`husp.events.jobs`, `husp.events.candidates`, `husp.events.companies`, `husp.events.documents`, and dead-letter topics).
   - Module 15 established `SearchIngestionWorker`, consumer listeners, and `search_inbox_events` for idempotent event processing.

3. **Extraction & Canonical Mappings (Module 12):**
   - Module 12 introduced `HistoricalDataExtractor<T>` implementations (`JobHistoricalDataExtractor`, `CandidateHistoricalDataExtractor`, `CompanyHistoricalDataExtractor`, `DocumentHistoricalDataExtractor`).
   - These provide keyset pagination (`extractBatch`), primary key resolution (`extractId`), domain eligibility checking (`isEligible`), and document mapping (`mapToDocument`).
   - Module 16 reuses these exact extractors to avoid code duplication and guarantee source-to-index semantic consistency.

4. **Persistence Layer Prerequisite:**
   - Durable checkpointing requires database tracking for reconciliation runs.
   - The table `search_reconciliation_checkpoints` was established in `services/hyrrapp-search-service/src/main/resources/schema.sql`.

---

## 2. Dependency and Technology Audit

- **Java Version:** 21 (LTS)
- **Framework:** Spring Boot 3.4.x / 4.1.x
- **Search Engine Client:** OpenSearch Java Client (`org.opensearch.client:opensearch-java`)
- **Messaging:** Spring Kafka / Apache Kafka Client
- **Persistence:** Spring Data JPA, Hibernate, PostgreSQL, HikariCP
- **Metrics & Observability:** Micrometer Prometheus Registry
- **Testing:** JUnit 5, Mockito, AssertJ

---

## 3. Prerequisite Verification Matrix

| Component | Prerequisite | Verification Status | Notes |
| :--- | :--- | :--- | :--- |
| **PostgreSQL Schema** | `search_reconciliation_checkpoints` | **VERIFIED** | DDL added with composite key `(run_id, domain)` |
| **Domain Extractors** | `HistoricalDataExtractor` beans | **VERIFIED** | Extractor beans for all 4 index families available |
| **OpenSearch Client** | `ObjectProvider<OpenSearchClient>` | **VERIFIED** | Gracefully handles online and simulation mode |
| **Inbox Event Ledger** | `SearchInboxEventRepository` | **VERIFIED** | Replay service connects to existing inbox ledger |
| **Ingestion Worker** | `SearchIngestionWorker` | **VERIFIED** | Replay service dispatches synthetic records to worker |
| **Test Suite Baseline**| 327 passing tests | **VERIFIED** | Zero regressions across common, jobs, search services |

