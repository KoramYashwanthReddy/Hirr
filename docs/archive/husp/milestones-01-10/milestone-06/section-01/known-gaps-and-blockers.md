# MODULE 06: KNOWN GAPS, DEFERRED DOMAINS, AND BLOCKERS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 06 — Canonical Search Document Model and Entity Registry  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Intentional Scope Boundaries & Deferred Domains

In accordance with the canonical 60-module roadmap, Module 06 defines the canonical document model and registry. The following capabilities are explicitly assigned to subsequent roadmap modules:

| Subsystem / Domain | Current Status | Designated Module |
| :--- | :--- | :--- |
| **People & Candidate Search Index** | Document model designed; OpenSearch mapping pending | Module 07: People and Candidate Search Index |
| **Jobs & Job Requisition Search Index**| Document model designed; OpenSearch mapping pending | Module 08: Job and Job Requisition Search Index |
| **Companies & Employers Search Index** | Document model designed; OpenSearch mapping pending | Module 09: Company and Organization Search Index |
| **Recruitment Content Search Index** | Pre-registered in registry (`active: false`); mapping pending | Module 10: Recruitment Content and Document Search Index |
| **OpenSearch Index Template DDL** | Schema mapped in memory; index creation pending | Module 11: Unified Search Index Schema and Mapping Design |
| **Transactional Outbox / CDC** | Inbox event table active; Debezium CDC pipeline pending | Module 18: Search Projection and Denormalization Pipeline |

---

## 2. Environmental Gaps & Non-Blocking Status

1. **Docker Engine**: Docker CLI remains uninstalled on the local host machine. This is non-blocking because all document model, serialization, registry, and mapper tests run in zero-dependency JVM mode without container overhead.
2. **Authoritative Databases**: Microservice databases run in isolated PostgreSQL / in-memory H2 mode. Derived search representations do not modify or require write access to foreign business databases.

