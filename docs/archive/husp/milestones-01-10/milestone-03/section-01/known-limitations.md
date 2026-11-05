# MODULE 03: KNOWN LIMITATIONS AND OPERATIONAL CONSTRAINTS

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 03 — Search Infrastructure and Environment Configuration  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Intentional Scope Boundaries

In accordance with Section 3 of the Canonical Roadmap Rule, Module 03 establishes **infrastructure, dependencies, configuration architecture, and environment validation**. The following capabilities are explicitly deferred to subsequent roadmap modules:

| Subsystem / Capability | Current Status in Module 03 | Target Roadmap Module |
| :--- | :--- | :--- |
| **Complete OpenSearch Mapping DDL** | Placeholder index schemas; OpenSearchClient verified | Module 05: OpenSearch Index Schema and Mapping Design |
| **Analyzer & Tokenizer Customization** | Standard OpenSearch analyzers configured | Module 06: Text Analysis, Tokenization, and Normalization |
| **Asynchronous Kafka Event Consumers** | Broker configured in Compose; topics defined | Module 17: Asynchronous Search Event Ingestion |
| **Transactional Outbox Engine** | Entity definitions created; CDC pipeline not started | Module 18: Search Projection and Denormalization Pipeline |
| **Relevance & Scoring Engine** | In-memory scoring in local projection engine | Module 21: Search Relevance, Scoring, and Ranking Architecture |
| **Vanilla JS UI Implementation** | Microservices gateway routing configured | Module 41: Unified Search Frontend Architecture and Layout |

---

## 2. Infrastructure Constraints

1. **OpenSearch Container Memory Footprint**:
   - The single-node container `opensearch-services` is capped at `-Xms512m -Xmx512m`.
   - On Windows developer machines using WSL2 / Docker Desktop, ensure at least 4 GB total system RAM is allocated to the Docker VM.
2. **Single-Node Non-HA Invariant**:
   - The development Compose cluster runs with `discovery.type: single-node` and replication factor 1.
   - High-availability multi-node clustering with dedicated master, data, and ingest nodes is reserved for production Kubernetes deployments (Module 55).
3. **Local In-Memory Projection Sizing**:
   - `LocalProjectionSearchEngine` retains up to 10,000 active records in memory during developer testing. For datasets exceeding 100,000 entities, the live OpenSearch cluster (`opensearch.enabled=true`) must be engaged.

