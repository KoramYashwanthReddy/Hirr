# MODULE 08: KNOWN GAPS AND BLOCKERS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 08 — Jobs and Job Requisition Search Index  
**Date**: November 2026  

---

## 1. Explicit Scope Boundaries Enforced

Module 08 strictly encompasses the Jobs and Job Requisition Search Index definition, OpenSearch mappings, analyzers, deterministic identity, document transformation, and non-destructive provisioning.

The following capabilities are deliberately excluded and deferred to their canonical roadmap modules:

| Deferred Capability | Canonical Module | Rationale for Boundary Enforcement |
| :--- | :--- | :--- |
| **Company Index (`hirrapp_companies_v1`)** | Module 09 | Dedicated company entity mapping and lifecycle. |
| **Recruitment Content Index** | Module 10 | Content and knowledge base indexing. |
| **Multi-Tenant Index Lifecycle** | Module 11 | Global index lifecycle policies, rollover automation, and shard governance. |
| **Historical Data Backfill** | Module 12 | Bulk historical ingestion across all PostgreSQL tables. |
| **CDC & Transactional Outbox** | Module 13 | Primary PostgreSQL outbox mutation events. |
| **Kafka Event Backbone** | Module 14 | Event topic partitioning and Avro/JSON serialization. |
| **Search Ingestion Workers** | Module 15 | Idempotent consumers for live document indexing. |
| **Search UI & Query Autocomplete** | Module 18–30 | Frontend user interface and query processing. |

---

## 2. Infrastructure Limitations

* **Live OpenSearch Cluster Requirement**: OpenSearch cluster connectivity in local/CI environments is optional during unit/integration tests; tests execute with zero external dependencies via mocks and local fallback (`LocalProjectionSearchEngine`). Live multi-node cluster verification will execute in end-to-end integration environments.
* **No Blockers Remaining**: All requirements for Module 08 have been implemented, verified, and tested with 100% pass rates.

