# HUSP Module 47 — Known Gaps and Blockers

## 1. Executive Summary

This deliverable records the known environmental boundaries, scope limits, and deferred features identified during the implementation of Module 47.

---

## 2. Environmental Limitations & Boundaries

1. **Synthetic Fixtures vs. Production User Clickstream**:
   - The ground-truth judgments in `SearchQualityEvaluationDataset` are human-authored synthetic judgments designed for deterministic regression testing.
   - While effective for preventing ranking regressions, verifying exact match priority, and checking filtering invariants, synthetic judgments do not model real user query reformulation, click-through rates (CTR), or dwell-time behavior.
   - Production relevance evaluation will incorporate anonymized implicit feedback metrics in future operational phases.
2. **OpenSearch Hermetic Test Profile**:
   - All regression suites run under `@ActiveProfiles("test")` utilizing MockMvc and in-memory/JPA projection repositories.
   - Live multi-node OpenSearch index cluster benchmarking is evaluated in staging environments where physical shard allocations and distributed term frequency ($TF-IDF$ / $BM25$) statistics are actively updated.

---

## 3. Scope Boundaries & Deferred Capabilities

1. **Failure Handling, Retry Policies, and Fault Isolation (Module 48)**:
   - Module 47 focuses strictly on relevance evaluation, retrieval correctness, ranking metrics, and quality regression testing.
   - Circuit breakers, bulkheads, transient retry policies, and automated degraded mode orchestrations belong strictly to **Module 48 — Search Failure Handling, Retry Policies, and Fault Isolation**.
2. **AI & Machine-Learned Reranking (Later Roadmap Phases)**:
   - Deep learning semantic embeddings and transformer-based query expansions are explicitly out of scope for Module 47 and belong to later roadmap milestones.
3. **No Uncontrolled Ranking Changes**:
   - In accordance with enterprise search governance, no ranking weights or scoring formulas were modified merely to fit synthetic tests.

