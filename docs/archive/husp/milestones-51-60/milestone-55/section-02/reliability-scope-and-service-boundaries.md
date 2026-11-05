# Module 55 — Reliability Scope and Service Boundaries

## 1. Executive Summary
Hirr Unified Search Platform (HUSP) is an enterprise search subsystem embedded within the HirrApp architecture. Not all search workflows possess identical operational criticality. This document delineates critical user journeys, failure impacts, recovery requirements, and service reliability boundaries.

---

## 2. Service Boundary Map

```mermaid
flowchart TD
    Client[Web & Mobile Clients] --> Gateway[API Gateway / Ingress]
    Gateway --> UnifiedAPI[POST /api/v1/search - Unified Search Gateway]

    subgraph UserFacingTier [Tier 1: Synchronous User-Facing Search]
        UnifiedAPI --> RecruiterSearch[Candidate & Talent Discovery]
        UnifiedAPI --> JobSearch[Public & Recruiter Job Requisition Search]
        UnifiedAPI --> CompanySearch[Company & Organization Directory]
        UnifiedAPI --> AutocompleteSearch[Typeahead / Search Suggestions]
    end

    subgraph StorageAndCacheTier [Storage & Caching Dependencies]
        RecruiterSearch --> L1Cache[Caffeine L1 In-Memory Cache]
        RecruiterSearch --> L2Cache[Redis L2 Distributed Cache]
        RecruiterSearch --> OpenSearchCluster[(OpenSearch Cluster)]
        JobSearch --> OpenSearchCluster
        JobSearch --> PostgresProjections[(PostgreSQL Projections)]
    end

    subgraph BackgroundIngestionTier [Tier 2: Asynchronous Event Ingestion & Sync]
        KafkaCDC[Kafka Event Backbone] --> IngestionWorker[SearchIngestionWorker]
        IngestionWorker --> OpenSearchCluster
        ReconciliationJob[IndexReconciliationJob] --> PostgresMaster[(PostgreSQL Master DB)]
        ReconciliationJob --> OpenSearchCluster
    end
```

---

## 3. Workflow Criticality Classification

### Tier 1: High-Criticality Synchronous User Workflows
1. **Recruiter Talent Discovery (`candidate` domain)**:
   - **Business Purpose**: Core recruitment capability enabling hiring teams to source and filter candidate profiles.
   - **Critical User Journey**: Candidate search query -> facet filters -> authenticated results view.
   - **Dependencies**: OpenSearch cluster, Redis L2, PostgreSQL (authoritative permissions).
   - **Failure Impact**: High revenue impact, halts hiring pipelines, recruiter dissatisfaction.
   - **Recovery Requirement**: RTO $\le 15\text{ minutes}$, RPO $= 0$.

2. **Job Search & Browsing (`job` domain)**:
   - **Business Purpose**: Public and applicant job discovery across open requisitions.
   - **Critical User Journey**: Keyword search -> location filter -> job card rendering.
   - **Dependencies**: OpenSearch cluster, PostgreSQL fallback projection.
   - **Failure Impact**: Medium-to-High impact, degrades applicant acquisition.
   - **Recovery Requirement**: RTO $\le 30\text{ minutes}$.

3. **Autosuggest & Typeahead (`suggestion` / `autocomplete` domains)**:
   - **Business Purpose**: Interactive query completion.
   - **Dependencies**: Caffeine L1, Redis L2, OpenSearch completion suggester.
   - **Failure Impact**: Low impact; client graceful degradation to basic search input.
   - **Recovery Requirement**: RTO $\le 60\text{ minutes}$.

---

### Tier 2: Asynchronous Background Ingestion Workflows
1. **Change Data Capture (CDC) Event Ingestion**:
   - **Business Purpose**: Synchronizes entity mutations from PostgreSQL to OpenSearch.
   - **Dependencies**: Kafka broker, PostgreSQL outbox, OpenSearch bulk indexer.
   - **Failure Impact**: Medium impact; search results become stale, but synchronous search remains operational.
   - **Recovery Requirement**: Event replay and reconciliation within 2 hours.

2. **Index Reconciliation & Integrity Audit**:
   - **Business Purpose**: Detects drift and synchronizes missing or mutated records.
   - **Dependencies**: PostgreSQL primary, OpenSearch indices.
   - **Failure Impact**: Low immediate user impact; prevents long-term drift.

---

## 4. Distinct Availability Boundaries

> [!IMPORTANT]
> A functioning search API does **not** prove that the search index is fresh or complete.
> User-facing search API availability and background indexing freshness must be measured and governed as separate Service Level Objectives (SLOs).

