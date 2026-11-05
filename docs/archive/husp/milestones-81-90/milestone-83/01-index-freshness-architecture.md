# HUSP Module 83: Search Index Freshness and Data Quality Monitoring

## Document 01 — Index Freshness Architecture & Dual-Store Topology

---

### 1. Executive Summary & Purpose

The Hirr Unified Search Platform (HUSP) employs a dual-store distributed architecture:
1. **PostgreSQL (Authoritative Source of Truth)**: System of Record for all transactional entities, profiles, job requisitions, company records, applications, and tenant boundaries. Governed by ACID guarantees and canonical entity lifecycles.
2. **OpenSearch (Derived Read-Optimized Projection)**: Denormalized distributed search and retrieval cluster providing vector matching, multi-criteria filtering, lexical scoring, facets, and ranking pipelines.

Because OpenSearch is strictly a derived projection updated asynchronously via event streams and transactional change-data pipelines, temporal divergence between the two stores is unavoidable during network latency, cluster reindexing, high write contention, or transient node failures. 

**Module 83** introduces the **Search Index Freshness & Canonical Data Quality Monitoring Subsystem**, providing real-time parity detection, continuous verification, synchronization latency telemetry, discrepancy classification, and auditable reconciliation workflows.

---

### 2. Core Architectural Principles & Invariants

```mermaid
flowchart TD
    subgraph PostgreSQL [PostgreSQL - Authoritative Store of Record]
        PG_User[UserProfile / Candidates]
        PG_Job[JobPosting / Requisitions]
        PG_Company[Company Profiles]
        PG_Skill[Skill Taxonomy]
        PG_Audit[Audit Trail & Outbox]
    end

    subgraph SyncPipeline [Asynchronous Event Synchronization Pipeline]
        CDC[Outbox / Event Dispatcher]
        Kafka[Event Bus / Topics]
        Consumer[OpenSearch Ingestion Consumer]
        DLQ[Dead-Letter Queue / Failures]
    end

    subgraph OpenSearch [OpenSearch - Derived Search Projection]
        OS_People[index: people_v1]
        OS_Jobs[index: jobs_v1]
        OS_Companies[index: companies_v1]
        OS_Skills[index: skills_v1]
    end

    subgraph FreshnessEngine [Module 83: Search Index Freshness Subsystem]
        ParityScanner[Parity & Parity Gap Evaluator]
        DiscrepancyDetector[Stale / Missing / Orphan / Mismatch Detector]
        DelayMonitor[P50 / P95 / P99 Sync Delay Tracker]
        ReconciliationEngine[Controlled Auditable Reconciliation Workflows]
    end

    PG_User --> CDC
    PG_Job --> CDC
    PG_Company --> CDC
    PG_Skill --> CDC
    CDC --> Kafka
    Kafka --> Consumer
    Consumer --> OS_People
    Consumer --> OS_Jobs
    Consumer --> OS_Companies
    Consumer --> OS_Skills
    Consumer -.->|Failed Events| DLQ

    ParityScanner -.->|Read Authoritative State| PostgreSQL
    ParityScanner -.->|Read Search Projection| OpenSearch
    ParityScanner --> DiscrepancyDetector
    DiscrepancyDetector --> FreshnessEngine
    DLQ --> DelayMonitor
    ReconciliationEngine ==>|Safe Selective Re-indexing| Consumer
```

#### The Four Cardinal Invariants:
1. **Asymmetric Authority Invariant**:
   * PostgreSQL is the immutable single source of truth.
   * OpenSearch is strictly derived. Under NO circumstances shall PostgreSQL records ever be updated, overwritten, or deleted to align with OpenSearch.
2. **Deterministic Parity Invariant**:
   * For every committed, active, and searchable PostgreSQL business record, there exists exactly one corresponding document in OpenSearch having equivalent searchable fields and a version greater than or equal to the source commit version.
3. **Idempotent Reconciliation Invariant**:
   * Re-indexing an existing record, purging an orphan index entry, or reprocessing an event must be idempotent and cause no secondary business side effects.
4. **Tenant Isolation Invariant**:
   * Discrepancy scans and reconciliation workflows must respect enterprise tenant partitions (`tenantId`), preventing cross-tenant data leakage or blind bulk operations.

---

### 3. Component Hierarchy

| Component | Responsibility | Primary Class / Path |
| :--- | :--- | :--- |
| **Freshness Engine** | Mathematical parity scoring, high-watermark delta scanning, discrepancy detection, and safe execution | `com.hyrrapp.modules.search.freshness.engine.SearchIndexFreshnessEngine` |
| **Freshness Service** | Business orchestration, state cache, job tracking, and failure queues | `com.hyrrapp.modules.search.freshness.service.SearchIndexFreshnessService` |
| **REST Controller** | Role-based REST endpoints for overview, comparisons, spot checks, and reconciliation | `com.hyrrapp.modules.search.freshness.controller.SearchIndexFreshnessController` |
| **DTO Contract** | Canonical request, response, discrepancy, and telemetry representations | `com.hyrrapp.modules.search.freshness.dto.SearchIndexFreshnessDtos` |
| **SuperAdmin Governance UI** | Platform observability, latency gauges, finding grids, and interactive repair buttons | `frontend/app/superadmin/search-governance/` |
| **Search Client API** | Client-side telemetry retrieval for admin and recruiter consoles | `frontend/app/superadmin/search-governance/search-governance.api.js` |

