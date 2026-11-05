# Module 12: Known Gaps and Scope Boundaries

## 1. Intentional Architectural Boundaries
In accordance with the 60-module HUSP roadmap, Module 12 focuses strictly on initial historical data backfill. The following items are explicitly outside Module 12 scope:

1. **Transactional Outbox / CDC (Module 13)**:
   - Module 12 handles one-off and scheduled historical backfills from PostgreSQL read-model projection tables. Real-time capture of transactional domain mutations via transactional outbox is deferred to Module 13.
2. **Kafka Asynchronous Ingestion (Modules 14-15)**:
   - Event-driven Kafka topics, producer reliability, consumer groups, and dead-letter queues are deferred to Modules 14 and 15.
3. **Search Query REST Endpoints (Module 18+)**:
   - Query routing, faceted search controllers, highlight extraction, and search UI components belong to subsequent search query modules.
4. **Tenant Query Authorization (Module 37)**:
   - Query-time JWT tenant filtering and row-level security checks are part of the retrieval pipeline in Module 37.
5. **Zero-Downtime Index Cutover / Reindexing (Module 51)**:
   - Full alias switching during online schema migrations is handled in Phase 8 (Module 51).

## 2. Blockers and Open Risks
* **No Blockers**: All core capabilities for keyset extraction, eligibility screening, canonical mapping, bulk indexing, checkpoint persistence, and resumption are operational and verified.
* **Native PostgreSQL Invariant**: Container test harnesses must never bind host port 5432, as native PostgreSQL operates on PID 8088.

