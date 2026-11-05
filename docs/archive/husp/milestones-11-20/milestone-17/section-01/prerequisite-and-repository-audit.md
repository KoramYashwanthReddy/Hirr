# Module 17 — Prerequisite and Repository Audit

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 17 — Search Data Validation and Source-to-Index Consistency  
**Phase:** 3 — Data Ingestion and Index Synchronization  
**Status:** Certified / Complete  

---

## 1. Architectural Baseline & Repository Inspection

Prior to implementing Module 17, an audit of the repository was conducted across existing services, domain schemas, canonical mappings, and preceding modules (Modules 01–16):

1. **Authoritative Source of Truth:**
   - PostgreSQL is the sole transactional authority for business state across all domains (`jobs`, `candidates`, `companies`, `documents`).
   - OpenSearch is a secondary, derived index populated via asynchronous Kafka events (Modules 13–15) and historical backfill (Module 12).
   - Module 16 implemented index reconciliation, replay, and recovery.
   - Module 17 establishes **independent search data validation and consistency verification**, providing proof that indexed documents match canonical schemas, field allowlists, tenant isolation rules, and PostgreSQL source data.

2. **Reuse of Canonical Components:**
   - Reused `SearchDocumentEnvelope` and `SearchEntityRegistry` (Module 06) for canonical field definitions, required invariants, and metadata.
   - Reused `HistoricalDataExtractor` implementations (`JobHistoricalDataExtractor`, `CandidateHistoricalDataExtractor`, `CompanyHistoricalDataExtractor`, `DocumentHistoricalDataExtractor`) from Module 12 to generate expected canonical document envelopes without code duplication.
   - Reused `CanonicalIndexRegistry` and `IndexFamily` (Module 11) for canonical index names, write aliases (`hirrapp_jobs_write`, `hirrapp_candidates_write`, `hirrapp_companies_write`, `hirrapp_documents_write`), and tenancy scoping rules.

3. **Distinction from Module 16 (Reconciliation):**
   - **Module 16** is focused on detecting drift and **repairing** OpenSearch state (`INDEX_MISSING`, `DELETE_INELIGIBLE`).
   - **Module 17** is strictly an **independent validator** that evaluates correctness, enforces privacy/security/tenant boundaries, and generates structured audit reports. It **never mutates** search indices or database state.

4. **Persistence Layer Prerequisite:**
   - Added `search_validation_checkpoints` to `services/hyrrapp-search-service/src/main/resources/schema.sql` to support bounded, restartable validation runs.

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
| **PostgreSQL Schema** | `search_validation_checkpoints` | **VERIFIED** | DDL added with composite key `(run_id, domain)` |
| **Domain Extractors** | `HistoricalDataExtractor` beans | **VERIFIED** | Extractor beans for all 4 index families available |
| **OpenSearch Client** | `ObjectProvider<OpenSearchClient>` | **VERIFIED** | Gracefully handles online and simulation mode |
| **Canonical Registry** | `CanonicalIndexRegistry` | **VERIFIED** | Authoritative aliases and tenancy strategy mapped |
| **Entity Metadata** | `SearchEntityRegistry` | **VERIFIED** | Approved searchable, filterable, and sortable fields |
| **Test Suite Baseline**| 337 passing tests | **VERIFIED** | Zero regressions across common, jobs, search services |

