# Module 16 — Concurrency and Version Safety

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 16 — Index Reconciliation, Replay, and Recovery  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Concurrency Race Conditions

Reconciliation runs while real-time Kafka consumers are continuously processing live updates. This introduces potential race conditions:

1. **Reconciliation Overwrite of Live Update:**
   - Reconciliation reads record ID 101 at timestamp $T_1$ (version 1).
   - Live user updates record ID 101 to version 2; Kafka worker indexes version 2 at timestamp $T_2$.
   - Reconciliation finishes inspecting at $T_3$ and attempts to write version 1.

2. **Mitigation Strategy:**
   - **Optimistic Version Checks:** When reading OpenSearch documents, the index version is extracted from document metadata (`attributes.version`).
   - If the index version is already higher than or equal to the source record version, reconciliation **skips mutation**.
   - Keyset batches are bounded and processed rapidly, minimizing the drift window.

---

## 2. Multi-Node Distributed Safety

- Checkpoints enforce a composite unique constraint on `(run_id, domain)`.
- If multiple cluster pods attempt to execute reconciliation for the same `runId` and `domain`, database constraint violations prevent duplicate overlapping worker threads from corrupting checkpoint state.

