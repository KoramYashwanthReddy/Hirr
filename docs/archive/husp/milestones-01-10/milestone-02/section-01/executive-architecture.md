# Hirr Unified Search Platform (HUSP) — Module 02: Executive Architecture

## 1. Document Metadata
* **Platform Name**: Hirr Unified Search Platform (HUSP)
* **Application Baseline**: HirrApp Enterprise Recruitment Platform
* **Roadmap Module**: Module 02: Enterprise Search Architecture and Service Boundaries
* **Status**: Complete & Verified Architecture Baseline
* **Target Path**: `docs/husp/module-02/MODULE_02_EXECUTIVE_ARCHITECTURE.md`

---

## 2. Mission & Architectural Purpose

HirrApp is an enterprise recruitment platform connecting candidates, recruiters, hiring managers, company administrators, and interviewers. The **Hirr Unified Search Platform (HUSP)** establishes an enterprise-grade search subsystem designed to provide fast, relevant, role-governed, and multi-tenant search experiences across jobs, talent, companies, and recruitment records.

HUSP operates under the following core architectural mandates:

1. **Enterprise Non-Authoritative Read Projections**: Search indexes in OpenSearch are strictly derived, read-optimized representations of canonical entities owned by HirrApp's transactional systems (PostgreSQL). Search never mutates or acts as the authoritative master of business records.
2. **Strict Server-Side Tenant Isolation**: Multi-tenancy and data-visibility rules are enforced at the server layer during query generation. Frontend presentation logic is explicitly treated as untrusted and insufficient for authorization.
3. **Decoupled Asynchronous Synchronization**: Entity mutations in authoritative domain services propagate to search projections via a Transactional Outbox pattern and Apache Kafka event streams, ensuring near real-time consistency (SLA <= 2.0s) without coupling OLTP transaction latency to search index updates.
4. **Resilient Dual-Engine Design**: The search platform pairs a distributed OpenSearch cluster with an in-memory/relational local fallback projection engine, ensuring operational resilience, zero-dependency local developer execution, and graceful degradation during cluster maintenance.
5. **Preservation of Frontend Baseline**: The search interface integrates seamlessly into HirrApp's established HTML5, CSS3, and pure Vanilla JavaScript frontend without introducing external UI frameworks.

---

## 3. High-Level Architecture Principles

The target HUSP architecture is governed by seven core architectural principles:

```
+----------------------------------------------------------------------------------------------------+
|                                    HUSP ARCHITECTURAL PRINCIPLES                                    |
+----------------------------------------------------------------------------------------------------+
|  1. NON-AUTHORITATIVE    | Search storage (OpenSearch) is a derived index, not a database.          |
|  2. EVENT-DRIVEN         | All index mutations arrive asynchronously via Kafka and Outbox events.  |
|  3. SECURITY BY DEFAULT  | Permissions & tenant boundaries are enforced before/during retrieval.   |
|  4. PROJECTION ISOLATION | Candidate PII and private evaluations are excluded from search indexes.  |
|  5. FAIL-OPEN / FALLBACK | Search cluster unavailability gracefully falls back to local projections.|
|  6. BOUNDED COMPUTATION  | Strict pagination (max 100), clause limits, and query timeouts.         |
|  7. STANDARDS-BASED UI   | Modular Vanilla JS client SDK without third-party frontend frameworks.   |
+----------------------------------------------------------------------------------------------------+
```

---

## 4. Architectural Style & Topology Selection

Based on the Module 01 repository audit, HirrApp operates as a core monolith accompanied by an established microservices aggregator reactor (`services/pom.xml`) containing 15 autonomous microservice submodules.

HUSP adopts a **Decoupled Search Microservice Topology** centered around the existing **`hyrrapp-search-service`** (Port 8088):

* **Ingress & Edge Routing**: Incoming client requests enter through `hyrrapp-gateway` (Port 8080), which performs SSL termination, CORS enforcement, W3C trace header injection, and client header sanitization before routing `/api/v1/search/**` to `hyrrapp-search-service`.
* **Search Execution Kernel**: `hyrrapp-search-service` acts as an autonomous Spring Boot service housing the search query builders, relevance engines, facet aggregators, and projection event consumers.
* **Storage Separation**:
  - **PostgreSQL 16**: Retains 100% of canonical recruitment records, outbox tables, and user search history.
  - **OpenSearch 2.x**: Houses distributed inverted indexes for jobs, companies, and public talent cards.
  - **Redis 7**: Provides transient query caching and rate limiting.
  - **Apache Kafka 7.6**: Transports domain change events from PostgreSQL to search indexers.

---

## 5. Scope & Boundary Summary

| Domain | Authoritative Master | HUSP Search Role | Sync Mechanism |
|---|---|---|---|
| **Jobs & Requisitions** | `modules.jobs` / PostgreSQL | Public & internal faceted job discovery | Outbox -> Kafka -> OpenSearch |
| **Candidate Profiles** | `modules.candidate` / PostgreSQL | Recruiter talent discovery (Strictly masked) | Outbox -> Kafka -> OpenSearch |
| **Company Profiles** | `modules.company` / PostgreSQL | Public verified employer discovery | Outbox -> Kafka -> OpenSearch |
| **Applications & Pipelines** | `modules.application` / PostgreSQL | Recruiter pipeline keyword search | Monolith JPA / Filtered OpenSearch |
| **User Search History** | `modules.search` / PostgreSQL | User-specific recent search terms & clear | Direct PostgreSQL JDBC / JPA |

---

## 6. Implementation Readiness & Roadmap Context

Module 02 establishes the definitive architecture, component boundaries, data contracts, and threat models for the entire platform. No functional code from Modules 03 through 60 has been implemented prematurely. With the architecture codified and approved in Module 02, the platform is prepared to transition to **Module 03: Search Infrastructure and Environment Configuration**.

